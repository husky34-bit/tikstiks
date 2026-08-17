package com.tikstick.app.core.pack

import android.content.Context
import android.graphics.BitmapFactory
import com.tikstick.app.core.media.VideoProcessor
import com.tikstick.app.core.tiktok.TikTokFavoritesImporter.TikTokFavoriteItem
import com.tikstick.app.core.tiktok.TikTokStickerExtractor.CommentSticker
import com.tikstick.app.core.tiktok.TikTokCacheScanner.ScannedSticker
import com.tikstick.app.core.tiktok.TikTokCacheScanner.StickerMediaType
import com.tikstick.app.data.repository.StickerPackRepository
import com.tikstick.app.domain.model.StickerPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * Automatically manages TikTok-sourced sticker packs.
 *
 * Rules:
 * - Pack name pattern: "Mis TikTok Stickers", "Mis TikTok Stickers 2", etc.
 * - Each pack holds max 30 stickers; overflow goes to the next numbered pack.
 * - Tracks imported item IDs to avoid duplicates across app sessions.
 * - Animated items always go to animated packs; static items to static packs.
 */
object AutoPackBuilder {

    private const val BASE_PACK_NAME = "Mis TikTok Stickers"
    private const val PREFS_NAME = "auto_pack_builder_prefs"
    private const val KEY_IMPORTED_IDS = "imported_tiktok_ids"
    private const val MAX_STICKERS = 30

    private val downloader = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36"

    // ── Imported IDs tracking ─────────────────────────────────────────────────

    fun getImportedIds(context: Context): Set<String> {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_IMPORTED_IDS, emptySet()) ?: emptySet()
    }

    private fun markAsImported(context: Context, id: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_IMPORTED_IDS, mutableSetOf())?.toMutableSet() ?: mutableSetOf()
        current.add(id)
        prefs.edit().putStringSet(KEY_IMPORTED_IDS, current).apply()
    }

    fun isAlreadyImported(context: Context, id: String): Boolean {
        return id in getImportedIds(context)
    }

    fun clearImportedIds(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().remove(KEY_IMPORTED_IDS).apply()
    }

    // ── Pack resolution ───────────────────────────────────────────────────────

    /**
     * Returns an existing TikTok pack with capacity, or creates a new one.
     * Animated and static items are kept in separate packs.
     */
    suspend fun getOrCreateTargetPack(
        context: Context,
        repository: StickerPackRepository,
        isAnimated: Boolean
    ): StickerPack = withContext(Dispatchers.IO) {
        val allPacks = repository.getAllPacksFlow()
        // Collect synchronously — we use a suspend call instead
        val packList = repository.getAllPacksList()

        val prefix = if (isAnimated) "$BASE_PACK_NAME (Animados)" else BASE_PACK_NAME

        // Find any existing pack with the right animation type and available capacity
        val existing = packList
            .filter { it.name.startsWith(prefix) && it.isAnimated == isAnimated }
            .sortedByDescending { it.createdAt }
            .firstOrNull { it.stickers.size < MAX_STICKERS }

        if (existing != null) {
            return@withContext existing
        }

        // Count existing packs with this prefix to determine the next number
        val existingCount = packList.count { it.name.startsWith(prefix) && it.isAnimated == isAnimated }
        val newName = if (existingCount == 0) prefix else "$prefix ${existingCount + 1}"

        repository.createPack(
            name = newName,
            publisher = "TikStick — de TikTok",
            isAnimated = isAnimated
        )
    }

    // ── Single item processing ────────────────────────────────────────────────

    sealed class ItemResult {
        data class Success(val packId: String) : ItemResult()
        data class AlreadyImported(val id: String) : ItemResult()
        data class Failed(val id: String, val reason: String) : ItemResult()
    }

    /**
     * Downloads, converts, validates and adds a single [TikTokFavoriteItem] to
     * the appropriate auto-managed pack.
     *
     * @param cookieHeader Cookie header string for the download request.
     * @param onProgress Progress callback (0.0 to 1.0).
     */
    suspend fun processItem(
        context: Context,
        repository: StickerPackRepository,
        item: TikTokFavoriteItem,
        cookieHeader: String? = null,
        onProgress: (Float) -> Unit = {}
    ): ItemResult = withContext(Dispatchers.IO) {
        if (isAlreadyImported(context, item.id)) {
            return@withContext ItemResult.AlreadyImported(item.id)
        }

        try {
            val videoUrl = item.videoUrl
            val outputFile = File(context.cacheDir, "tiktok_sticker_${item.id}_${System.currentTimeMillis()}.webp")

            var converted = false

            // Scenario A: Direct MP4 or video stream URL
            if (!videoUrl.isNullOrBlank() && (videoUrl.contains(".mp4") || videoUrl.contains("video") || videoUrl.contains("mixkit") || videoUrl.contains("playAddr") || videoUrl.contains("downloadAddr"))) {
                onProgress(0.10f)
                val downloadedFile = downloadFile(videoUrl, context, cookieHeader) { p ->
                    onProgress(0.10f + p * 0.50f)
                }
                if (downloadedFile != null && downloadedFile.exists()) {
                    onProgress(0.60f)
                    val success = VideoProcessor.convertVideoToAnimatedWebp(
                        context = context,
                        videoUri = android.net.Uri.fromFile(downloadedFile),
                        outputFile = outputFile,
                        startMs = 0L,
                        endMs = minOf(item.durationMs, 3000L),
                        fps = 12,
                        onProgress = { p -> onProgress(0.60f + p * 0.30f) }
                    )
                    downloadedFile.delete()
                    converted = success && outputFile.exists()
                }
            }

            // Scenario B: TikTok web page URL (e.g. https://www.tiktok.com/@user/video/123)
            if (!converted && !videoUrl.isNullOrBlank() && videoUrl.contains("tiktok.com")) {
                onProgress(0.15f)
                val downloadRes = com.tikstick.app.core.tiktok.VideoDownloader.downloadVideo(context, videoUrl) { p ->
                    onProgress(0.15f + p * 0.45f)
                }
                val downloadedFile = downloadRes.getOrNull()
                if (downloadedFile != null && downloadedFile.exists()) {
                    onProgress(0.60f)
                    val success = VideoProcessor.convertVideoToAnimatedWebp(
                        context = context,
                        videoUri = android.net.Uri.fromFile(downloadedFile),
                        outputFile = outputFile,
                        startMs = 0L,
                        endMs = minOf(item.durationMs, 3000L),
                        fps = 12,
                        onProgress = { p -> onProgress(0.60f + p * 0.30f) }
                    )
                    downloadedFile.delete()
                    converted = success && outputFile.exists()
                }
            }

            // Scenario C: Thumbnail / Image fallback
            if (!converted && item.thumbnailUrl.isNotBlank()) {
                onProgress(0.30f)
                val imageFile = downloadFile(item.thumbnailUrl, context, cookieHeader) { p ->
                    onProgress(0.30f + p * 0.30f)
                }
                if (imageFile != null && imageFile.exists()) {
                    val bitmap = android.graphics.BitmapFactory.decodeFile(imageFile.absolutePath)
                    imageFile.delete()
                    if (bitmap != null) {
                        onProgress(0.70f)
                        val stickerBitmap = com.tikstick.app.core.media.ImageProcessor.create512x512StickerBitmap(bitmap)
                        if (item.isAnimated) {
                            com.tikstick.app.core.media.AnimatedWebpEncoder.createAnimatedWebpFromStaticBitmap(stickerBitmap, outputFile)
                        } else {
                            com.tikstick.app.core.media.ImageProcessor.saveBitmapAsWebP(stickerBitmap, outputFile)
                        }
                        stickerBitmap.recycle()
                        bitmap.recycle()
                        converted = outputFile.exists() && outputFile.length() > 0
                    }
                }
            }

            if (!converted || !outputFile.exists()) {
                return@withContext ItemResult.Failed(item.id, "No se pudo procesar el sticker")
            }

            // Step 3: Add to target pack
            onProgress(0.90f)
            val pack = getOrCreateTargetPack(context, repository, item.isAnimated)
            repository.addExistingStickerFile(
                packIdentifier = pack.identifier,
                sourceFile = outputFile,
                emojis = listOf("🎬", "✨"),
                isAnimated = item.isAnimated
            )
            outputFile.delete()

            markAsImported(context, item.id)
            onProgress(1.0f)
            ItemResult.Success(pack.identifier)
        } catch (e: Exception) {
            android.util.Log.e("AutoPackBuilder", "processItem error for ${item.id}: ${e.message}", e)
            ItemResult.Failed(item.id, e.message ?: "Unknown error")
        }
    }

    // ── Download helper ───────────────────────────────────────────────────────

    private suspend fun downloadFile(
        url: String,
        context: Context,
        cookieHeader: String?,
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        try {
            val cacheDir = File(context.cacheDir, "tiktok_downloads").apply { mkdirs() }
            val outputFile = File(cacheDir, "dl_${System.currentTimeMillis()}.mp4")

            val requestBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", "https://www.tiktok.com/")
            if (!cookieHeader.isNullOrBlank()) {
                requestBuilder.header("Cookie", cookieHeader)
            }

            val response = downloader.newCall(requestBuilder.build()).execute()
            if (!response.isSuccessful) return@withContext null

            val body = response.body ?: return@withContext null
            val totalBytes = body.contentLength()

            FileOutputStream(outputFile).use { out ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(8192)
                    var downloaded = 0L
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        out.write(buffer, 0, bytesRead)
                        downloaded += bytesRead
                        if (totalBytes > 0) onProgress(downloaded.toFloat() / totalBytes)
                    }
                }
            }
            outputFile
        } catch (e: Exception) {
            android.util.Log.e("AutoPackBuilder", "Download error: ${e.message}")
            null
        }
    }
    // ── Comment Sticker processing ─────────────────────────────────────────────

    /**
     * Downloads a TikTok comment sticker (GIF/animated image) and converts it
     * to a WhatsApp-compatible animated WebP sticker.
     */
    suspend fun processCommentSticker(
        context: Context,
        repository: StickerPackRepository,
        sticker: CommentSticker,
        onProgress: (Float) -> Unit = {}
    ): ItemResult = withContext(Dispatchers.IO) {
        val stickerId = "cs_${sticker.id}"

        if (isAlreadyImported(context, stickerId)) {
            return@withContext ItemResult.AlreadyImported(stickerId)
        }

        try {
            val outputFile = File(context.cacheDir, "comment_sticker_${stickerId}_${System.currentTimeMillis()}.webp")
            var converted = false

            // Download the sticker image/GIF
            val urlToDownload = sticker.animateUrl.ifBlank { sticker.staticUrl }
            if (urlToDownload.isBlank()) {
                return@withContext ItemResult.Failed(stickerId, "No URL available")
            }

            onProgress(0.10f)
            val downloadedFile = downloadFile(urlToDownload, context, null) { p ->
                onProgress(0.10f + p * 0.40f)
            }

            if (downloadedFile != null && downloadedFile.exists()) {
                onProgress(0.50f)

                // Check if it's a GIF or video — convert appropriately
                val fileName = downloadedFile.name.lowercase()
                val isGif = fileName.endsWith(".gif") || urlToDownload.contains(".gif", ignoreCase = true)
                val isVideo = fileName.endsWith(".mp4") || urlToDownload.contains(".mp4", ignoreCase = true)

                if (isVideo) {
                    // Convert video to animated WebP
                    val success = VideoProcessor.convertVideoToAnimatedWebp(
                        context = context,
                        videoUri = android.net.Uri.fromFile(downloadedFile),
                        outputFile = outputFile,
                        startMs = 0L,
                        endMs = 3000L,
                        fps = 12,
                        onProgress = { p -> onProgress(0.50f + p * 0.40f) }
                    )
                    converted = success && outputFile.exists()
                } else {
                    // It's a GIF or static image — decode as bitmap and convert
                    val bitmap = android.graphics.BitmapFactory.decodeFile(downloadedFile.absolutePath)
                    if (bitmap != null) {
                        val stickerBitmap = com.tikstick.app.core.media.ImageProcessor.create512x512StickerBitmap(bitmap)
                        com.tikstick.app.core.media.AnimatedWebpEncoder.createAnimatedWebpFromStaticBitmap(stickerBitmap, outputFile)
                        stickerBitmap.recycle()
                        bitmap.recycle()
                        converted = outputFile.exists() && outputFile.length() > 0
                    }
                }

                downloadedFile.delete()
                onProgress(0.90f)
            }

            if (!converted || !outputFile.exists()) {
                return@withContext ItemResult.Failed(stickerId, "Could not convert sticker")
            }

            // Add to pack
            val pack = getOrCreateTargetPack(context, repository, isAnimated = true)
            repository.addExistingStickerFile(
                packIdentifier = pack.identifier,
                sourceFile = outputFile,
                emojis = listOf("⭐", "🎬"),
                isAnimated = true
            )
            outputFile.delete()

            markAsImported(context, stickerId)
            onProgress(1.0f)
            ItemResult.Success(pack.identifier)
        } catch (e: Exception) {
            android.util.Log.e("AutoPackBuilder", "processCommentSticker error: ${e.message}", e)
            ItemResult.Failed(stickerId, e.message ?: "Unknown error")
        }
    }

    // ── Scanned Local Sticker processing (Opción 3) ──────────────────────────

    /**
     * Procesa un sticker escaneado localmente (MediaStore, Caché, SAF) y lo
     * convierte a formato oficial de WhatsApp (estático o animado).
     */
    suspend fun processScannedSticker(
        context: Context,
        repository: StickerPackRepository,
        sticker: ScannedSticker,
        onProgress: (Float) -> Unit = {}
    ): ItemResult = withContext(Dispatchers.IO) {
        val stickerId = "scanned_${sticker.id}"

        if (isAlreadyImported(context, stickerId)) {
            return@withContext ItemResult.AlreadyImported(stickerId)
        }

        try {
            val outputFile = File(context.cacheDir, "scanned_sticker_${stickerId}_${System.currentTimeMillis()}.webp")
            var converted = false

            onProgress(0.20f)

            if (sticker.mediaType == StickerMediaType.VIDEO_CLIP) {
                // Video corto -> convertir a WebP animado
                val success = VideoProcessor.convertVideoToAnimatedWebp(
                    context = context,
                    videoUri = sticker.uri,
                    outputFile = outputFile,
                    startMs = 0L,
                    endMs = 3000L,
                    fps = 12,
                    onProgress = { p -> onProgress(0.20f + p * 0.60f) }
                )
                converted = success && outputFile.exists()
            } else if (sticker.isAnimated) {
                // GIF o WebP animado
                val inputStream = if (sticker.file != null && sticker.file.exists()) {
                    FileInputStream(sticker.file)
                } else {
                    context.contentResolver.openInputStream(sticker.uri)
                }

                if (inputStream != null) {
                    val bitmap = BitmapFactory.decodeStream(inputStream)
                    inputStream.close()
                    if (bitmap != null) {
                        onProgress(0.60f)
                        val stickerBitmap = com.tikstick.app.core.media.ImageProcessor.create512x512StickerBitmap(bitmap)
                        com.tikstick.app.core.media.AnimatedWebpEncoder.createAnimatedWebpFromStaticBitmap(stickerBitmap, outputFile)
                        stickerBitmap.recycle()
                        bitmap.recycle()
                        converted = outputFile.exists() && outputFile.length() > 0
                    }
                }
            } else {
                // Imagen estática (PNG / JPEG) -> WebP estático 512x512 transparente < 100KB
                val success = com.tikstick.app.core.media.ImageProcessor.processImageToStickerWebP(
                    context = context,
                    imageUri = sticker.uri,
                    outputFile = outputFile
                )
                converted = success && outputFile.exists()
            }

            onProgress(0.85f)

            if (!converted || !outputFile.exists() || outputFile.length() == 0L) {
                return@withContext ItemResult.Failed(stickerId, "Error al convertir el sticker local")
            }

            // Agregar al paquete correspondiente (animado o estático)
            val pack = getOrCreateTargetPack(context, repository, isAnimated = sticker.isAnimated)
            repository.addExistingStickerFile(
                packIdentifier = pack.identifier,
                sourceFile = outputFile,
                emojis = listOf("⭐", "🔥"),
                isAnimated = sticker.isAnimated
            )
            outputFile.delete()

            markAsImported(context, stickerId)
            onProgress(1.0f)
            ItemResult.Success(pack.identifier)
        } catch (e: Exception) {
            android.util.Log.e("AutoPackBuilder", "processScannedSticker error: ${e.message}", e)
            ItemResult.Failed(stickerId, e.message ?: "Unknown error")
        }
    }
}

