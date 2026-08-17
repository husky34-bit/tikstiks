package com.tikstick.app.core.tiktok

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

/**
 * Escáner de almacenamiento local y caché de TikTok (Opción 3).
 *
 * Busca stickers en:
 * 1. MediaStore (Imágenes, GIFs, WebPs de carpetas TikTok / Descargas / Stickers)
 * 2. Directorios accesibles del almacenamiento (Pictures/TikTok, Download/TikTok, Movies/TikTok)
 * 3. Inspección por Magic Bytes de archivos en caché de TikTok (detecta GIFs, WebPs y PNGs sin extensión)
 * 4. DocumentFile (Storage Access Framework) para acceso a carpetas específicas
 */
object TikTokCacheScanner {

    private const val TAG = "TikTokCacheScanner"

    enum class StickerMediaType {
        ANIMATED_GIF,
        ANIMATED_WEBP,
        STATIC_IMAGE,
        VIDEO_CLIP,
        UNKNOWN
    }

    data class ScannedSticker(
        val id: String,
        val title: String,
        val uri: Uri,
        val file: File? = null,
        val mediaType: StickerMediaType,
        val isAnimated: Boolean,
        val width: Int = 512,
        val height: Int = 512,
        val sizeBytes: Long = 0L
    )

    // ── 1. Escaneo Principal Unificado ────────────────────────────────────────

    suspend fun scanAllLocalStickers(context: Context): List<ScannedSticker> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<ScannedSticker>()
            val seenSignatures = mutableSetOf<String>()

            // A. Escaneo de MediaStore (Pictures/TikTok, Download, GIFs, etc.)
            try {
                val mediaStoreStickers = scanMediaStore(context)
                for (s in mediaStoreStickers) {
                    val sig = "${s.width}_${s.height}_${s.sizeBytes}"
                    if (seenSignatures.add(sig)) {
                        results.add(s)
                    }
                }
                Log.d(TAG, "MediaStore encontró ${mediaStoreStickers.size} stickers")
            } catch (e: Exception) {
                Log.w(TAG, "Error en scanMediaStore: ${e.message}")
            }

            // B. Escaneo de carpetas públicas y almacenamiento externo
            try {
                val dirStickers = scanAccessibleDirectories(context)
                for (s in dirStickers) {
                    val sig = "${s.width}_${s.height}_${s.sizeBytes}"
                    if (seenSignatures.add(sig)) {
                        results.add(s)
                    }
                }
                Log.d(TAG, "Directorios públicos encontraron ${dirStickers.size} stickers")
            } catch (e: Exception) {
                Log.w(TAG, "Error en scanAccessibleDirectories: ${e.message}")
            }

            // C. Escaneo de caché de aplicaciones (si es accesible)
            try {
                val cacheStickers = scanAppCaches(context)
                for (s in cacheStickers) {
                    val sig = "${s.width}_${s.height}_${s.sizeBytes}"
                    if (seenSignatures.add(sig)) {
                        results.add(s)
                    }
                }
                Log.d(TAG, "Caché de apps encontró ${cacheStickers.size} stickers")
            } catch (e: Exception) {
                Log.w(TAG, "Error en scanAppCaches: ${e.message}")
            }

            Log.d(TAG, "Escaneo local completado con éxito: ${results.size} stickers totales encontrados")
            results
        }

    // ── 2. Escaneo de MediaStore ──────────────────────────────────────────────

    private fun scanMediaStore(context: Context): List<ScannedSticker> {
        val list = mutableListOf<ScannedSticker>()
        val resolver = context.contentResolver

        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.DATA
        )

        // FILTRO ESTRICTO: Solo archivos ubicados en carpetas de TikTok o stickers
        val selection = "(${MediaStore.MediaColumns.DATA} LIKE '%/TikTok/%' " +
                "OR ${MediaStore.MediaColumns.DATA} LIKE '%/Pictures/TikTok/%' " +
                "OR ${MediaStore.MediaColumns.DATA} LIKE '%/Download/TikTok/%' " +
                "OR ${MediaStore.MediaColumns.DATA} LIKE '%/DCIM/TikTok/%' " +
                "OR ${MediaStore.MediaColumns.DATA} LIKE '%com.zhiliaoapp.musically%' " +
                "OR ${MediaStore.MediaColumns.DATA} LIKE '%com.ss.android.ugc.trill%' " +
                "OR ${MediaStore.MediaColumns.DATA} LIKE '%/Stickers/%') " +
                "AND ${MediaStore.MediaColumns.MIME_TYPE} IN ('image/gif', 'image/webp', 'image/png', 'image/jpeg', 'video/mp4')"

        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC LIMIT 200"

        val queryUris = listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        )

        for (queryUri in queryUris) {
            var cursor: Cursor? = null
            try {
                cursor = resolver.query(queryUri, projection, selection, null, sortOrder)
                if (cursor != null && cursor.moveToFirst()) {
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                    val widthCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
                    val heightCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
                    val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)

                    do {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: "Sticker"
                        val mime = cursor.getString(mimeCol) ?: ""
                        val size = cursor.getLong(sizeCol)
                        val w = cursor.getInt(widthCol)
                        val h = cursor.getInt(heightCol)
                        val path = if (dataCol >= 0) cursor.getString(dataCol) else null

                        val contentUri = Uri.withAppendedPath(queryUri, id.toString())

                        // Filtro de tamaño razonable para stickers (evitar fotos de 4000x3000 que no son stickers)
                        val isLikelySticker = (w in 64..1200 && h in 64..1200) ||
                                (path != null && (path.contains("TikTok", ignoreCase = true) || path.contains("sticker", ignoreCase = true))) ||
                                mime.contains("gif", ignoreCase = true) ||
                                (mime.contains("video", ignoreCase = true) && size < 5 * 1024 * 1024)

                        if (isLikelySticker) {
                            val mediaType = when {
                                mime.contains("gif", ignoreCase = true) -> StickerMediaType.ANIMATED_GIF
                                mime.contains("webp", ignoreCase = true) -> StickerMediaType.ANIMATED_WEBP
                                mime.contains("video", ignoreCase = true) || mime.contains("mp4", ignoreCase = true) -> StickerMediaType.VIDEO_CLIP
                                else -> StickerMediaType.STATIC_IMAGE
                            }

                            val isAnimated = mediaType != StickerMediaType.STATIC_IMAGE

                            list.add(
                                ScannedSticker(
                                    id = "ms_$id",
                                    title = name.substringBeforeLast("."),
                                    uri = contentUri,
                                    file = path?.let { File(it) },
                                    mediaType = mediaType,
                                    isAnimated = isAnimated,
                                    width = if (w > 0) w else 512,
                                    height = if (h > 0) h else 512,
                                    sizeBytes = size
                                )
                            )
                        }
                    } while (cursor.moveToNext())
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error consultando MediaStore: ${e.message}")
            } finally {
                cursor?.close()
            }
        }
        return list
    }

    // ── 3. Escaneo de Carpetas de Almacenamiento ───────────────────────────────

    private fun scanAccessibleDirectories(context: Context): List<ScannedSticker> {
        val list = mutableListOf<ScannedSticker>()
        val externalStorage = Environment.getExternalStorageDirectory() ?: return list

        val targetDirs = listOf(
            File(externalStorage, "Pictures/TikTok"),
            File(externalStorage, "Download/TikTok"),
            File(externalStorage, "Movies/TikTok"),
            File(externalStorage, "DCIM/TikTok"),
            File(externalStorage, "Pictures/Stickers"),
            File(externalStorage, "Download"),
            File(context.getExternalFilesDir(null), "stickers")
        )

        for (dir in targetDirs) {
            if (!dir.exists() || !dir.isDirectory) continue

            dir.walkTopDown().maxDepth(3).forEach { file ->
                if (file.isFile && file.length() in 1024..(10 * 1024 * 1024)) {
                    val mediaType = detectMediaType(file)
                    if (mediaType != StickerMediaType.UNKNOWN) {
                        val isAnim = mediaType != StickerMediaType.STATIC_IMAGE
                        list.add(
                            ScannedSticker(
                                id = "file_" + Math.abs(file.absolutePath.hashCode()),
                                title = file.nameWithoutExtension,
                                uri = Uri.fromFile(file),
                                file = file,
                                mediaType = mediaType,
                                isAnimated = isAnim,
                                width = 512,
                                height = 512,
                                sizeBytes = file.length()
                            )
                        )
                    }
                }
            }
        }
        return list
    }

    // ── 4. Escaneo de Caché Local de TikTok ───────────────────────────────────

    private fun scanAppCaches(context: Context): List<ScannedSticker> {
        val list = mutableListOf<ScannedSticker>()
        val externalStorage = Environment.getExternalStorageDirectory() ?: return list

        val cachePaths = listOf(
            File(externalStorage, "Android/data/com.zhiliaoapp.musically/cache"),
            File(externalStorage, "Android/data/com.zhiliaoapp.musically/files"),
            File(externalStorage, "Android/data/com.ss.android.ugc.trill/cache"),
            File(externalStorage, "Android/data/com.ss.android.ugc.trill/files"),
            File(context.cacheDir, "tiktok_downloads")
        )

        for (cacheDir in cachePaths) {
            if (!cacheDir.exists() || !cacheDir.canRead()) continue

            cacheDir.walkTopDown().maxDepth(4).forEach { file ->
                if (file.isFile && file.length() in 2048..(4 * 1024 * 1024)) {
                    // Muchos archivos de caché no tienen extensión -> detectamos por Magic Bytes
                    val mediaType = detectMediaTypeByMagicBytes(file)
                    if (mediaType != StickerMediaType.UNKNOWN) {
                        list.add(
                            ScannedSticker(
                                id = "cache_" + Math.abs(file.absolutePath.hashCode()),
                                title = "TikTok Sticker ${list.size + 1}",
                                uri = Uri.fromFile(file),
                                file = file,
                                mediaType = mediaType,
                                isAnimated = mediaType != StickerMediaType.STATIC_IMAGE,
                                width = 512,
                                height = 512,
                                sizeBytes = file.length()
                            )
                        )
                    }
                }
            }
        }
        return list
    }

    // ── 5. Escaneo por Storage Access Framework (SAF / DocumentTree) ───────────

    suspend fun scanDocumentTree(context: Context, treeUri: Uri): List<ScannedSticker> =
        withContext(Dispatchers.IO) {
            val list = mutableListOf<ScannedSticker>()
            val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext list

            fun scanFolder(doc: DocumentFile) {
                if (!doc.isDirectory) return
                doc.listFiles().forEach { child ->
                    if (child.isDirectory) {
                        scanFolder(child)
                    } else if (child.isFile) {
                        val name = child.name ?: ""
                        val mime = child.type ?: ""
                        val size = child.length()

                        val isSticker = mime.startsWith("image/") ||
                                mime.startsWith("video/") ||
                                name.endsWith(".webp", ignoreCase = true) ||
                                name.endsWith(".gif", ignoreCase = true) ||
                                name.endsWith(".png", ignoreCase = true) ||
                                name.endsWith(".mp4", ignoreCase = true)

                        if (isSticker && size in 1024..(8 * 1024 * 1024)) {
                            val mediaType = when {
                                name.endsWith(".gif", true) || mime.contains("gif") -> StickerMediaType.ANIMATED_GIF
                                name.endsWith(".webp", true) || mime.contains("webp") -> StickerMediaType.ANIMATED_WEBP
                                name.endsWith(".mp4", true) || mime.contains("video") -> StickerMediaType.VIDEO_CLIP
                                else -> StickerMediaType.STATIC_IMAGE
                            }

                            list.add(
                                ScannedSticker(
                                    id = "saf_" + Math.abs(child.uri.toString().hashCode()),
                                    title = name.substringBeforeLast(".").ifBlank { "TikTok Sticker" },
                                    uri = child.uri,
                                    file = null,
                                    mediaType = mediaType,
                                    isAnimated = mediaType != StickerMediaType.STATIC_IMAGE,
                                    width = 512,
                                    height = 512,
                                    sizeBytes = size
                                )
                            )
                        }
                    }
                }
            }

            scanFolder(rootDoc)
            list
        }

    // ── 6. Detección Inteligente de Formato por Magic Bytes ────────────────────

    private fun detectMediaType(file: File): StickerMediaType {
        val name = file.name.lowercase()
        return when {
            name.endsWith(".gif") -> StickerMediaType.ANIMATED_GIF
            name.endsWith(".webp") -> StickerMediaType.ANIMATED_WEBP
            name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") -> StickerMediaType.STATIC_IMAGE
            name.endsWith(".mp4") -> StickerMediaType.VIDEO_CLIP
            else -> detectMediaTypeByMagicBytes(file)
        }
    }

    fun detectMediaTypeByMagicBytes(file: File): StickerMediaType {
        try {
            FileInputStream(file).use { input ->
                val header = ByteArray(16)
                val read = input.read(header)
                if (read < 12) return StickerMediaType.UNKNOWN

                // GIF: 'GIF87a' o 'GIF89a'
                if (header[0] == 'G'.code.toByte() && header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() && header[3] == '8'.code.toByte()
                ) {
                    return StickerMediaType.ANIMATED_GIF
                }

                // WebP: 'RIFF' .... 'WEBP'
                if (header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
                    header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte() &&
                    header[10] == 'B'.code.toByte() && header[11] == 'P'.code.toByte()
                ) {
                    return StickerMediaType.ANIMATED_WEBP
                }

                // PNG: 89 50 4E 47
                if (header[0] == 0x89.toByte() && header[1] == 0x50.toByte() &&
                    header[2] == 0x4E.toByte() && header[3] == 0x47.toByte()
                ) {
                    return StickerMediaType.STATIC_IMAGE
                }

                // JPEG: FF D8 FF
                if (header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()) {
                    return StickerMediaType.STATIC_IMAGE
                }

                // MP4 / QuickTime: 'ftyp'
                if (header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
                    header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte()
                ) {
                    return StickerMediaType.VIDEO_CLIP
                }
            }
        } catch (e: Exception) {
            // Archivo inaccesible o bloqueado
        }
        return StickerMediaType.UNKNOWN
    }
}
