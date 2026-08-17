package com.tikstick.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.tikstick.app.core.media.AnimatedWebpEncoder
import com.tikstick.app.core.media.ImageProcessor
import com.tikstick.app.core.whatsapp.StickerPackValidator
import com.tikstick.app.data.local.TikStickDatabase
import com.tikstick.app.domain.model.Sticker
import com.tikstick.app.domain.model.StickerPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class StickerPackRepository(private val context: Context) {

    private val database = TikStickDatabase.getInstance(context)

    fun getAllPacksFlow(): Flow<List<StickerPack>> {
        return database.getAllPacksFlow()
    }

    fun getPackFlow(identifier: String): Flow<StickerPack?> {
        return database.getPackFlow(identifier)
    }

    suspend fun getAllPacksList(): List<StickerPack> = withContext(Dispatchers.IO) {
        database.getAllPacks()
    }

    suspend fun getPack(identifier: String): StickerPack? = withContext(Dispatchers.IO) {
        database.getPack(identifier)
    }

    fun getPackDirectory(packIdentifier: String): File {
        val dir = File(context.filesDir, "stickers/$packIdentifier")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    suspend fun updatePackIsAnimated(packIdentifier: String, isAnimated: Boolean) = withContext(Dispatchers.IO) {
        database.updatePackIsAnimated(packIdentifier, isAnimated)
    }

    /**
     * Ensures all sticker files inside the pack conform strictly to WhatsApp requirements.
     * If the pack is animated, converts any static image stickers into valid animated WebP loops.
     * If the pack has mixed stickers, harmonizes them to prevent WhatsApp export errors.
     */
    suspend fun repairPackConsistency(packIdentifier: String): Boolean = withContext(Dispatchers.IO) {
        val pack = database.getPack(packIdentifier) ?: return@withContext false
        val packDir = getPackDirectory(packIdentifier)
        val stickers = database.getStickersByPack(packIdentifier)
        if (stickers.isEmpty()) return@withContext true

        val hasAnyAnimated = stickers.any { sticker ->
            val file = File(packDir, sticker.imageFileName)
            StickerPackValidator.isAnimatedWebpFile(file)
        }

        val targetIsAnimated = pack.isAnimated || hasAnyAnimated
        if (pack.isAnimated != targetIsAnimated) {
            database.updatePackIsAnimated(packIdentifier, targetIsAnimated)
        }

        if (targetIsAnimated) {
            for (sticker in stickers) {
                val file = File(packDir, sticker.imageFileName)
                if (file.exists() && !StickerPackValidator.isAnimatedWebpFile(file)) {
                    val tempFile = File(packDir, "temp_conv_${sticker.imageFileName}")
                    val success = AnimatedWebpEncoder.createAnimatedWebpFromStaticWebpFile(file, tempFile)
                    if (success && tempFile.exists() && tempFile.length() > 0) {
                        tempFile.copyTo(file, overwrite = true)
                        tempFile.delete()
                    }
                }
            }
        }

        true
    }

    suspend fun createPack(
        name: String,
        publisher: String = "TikStick Creator",
        isAnimated: Boolean = false
    ): StickerPack = withContext(Dispatchers.IO) {
        val id = "pack_" + UUID.randomUUID().toString().take(8)
        val trayFileName = "tray_icon.png"
        val packDir = getPackDirectory(id)

        // Generate default tray icon
        val defaultTrayBitmap = ImageProcessor.createSampleStickerBitmap("TS", "✨", Color.parseColor("#FF0055"))
        val trayFile = File(packDir, trayFileName)
        ImageProcessor.createTrayIcon(defaultTrayBitmap, trayFile)
        defaultTrayBitmap.recycle()

        val pack = StickerPack(
            identifier = id,
            name = name,
            publisher = publisher,
            trayImageFileName = trayFileName,
            publisherEmail = "contact@tikstick.app",
            publisherWebsite = "https://tikstick.app",
            privacyPolicyWebsite = "https://tikstick.app/privacy",
            licenseAgreementWebsite = "https://tikstick.app/license",
            isAnimated = isAnimated,
            createdAt = System.currentTimeMillis(),
            stickers = emptyList()
        )
        database.insertPack(pack)
        pack
    }

    suspend fun addStickerToPack(
        packIdentifier: String,
        bitmap: Bitmap,
        emojis: List<String> = listOf("🔥")
    ): Sticker = withContext(Dispatchers.IO) {
        val packDir = getPackDirectory(packIdentifier)
        val stickerFileName = "sticker_" + System.currentTimeMillis() + ".webp"
        val stickerFile = File(packDir, stickerFileName)

        val targetPack = database.getPack(packIdentifier)
        val isAnimatedPack = targetPack?.isAnimated == true

        if (isAnimatedPack) {
            AnimatedWebpEncoder.createAnimatedWebpFromStaticBitmap(bitmap, stickerFile)
        } else {
            ImageProcessor.saveBitmapAsWebP(bitmap, stickerFile)
        }

        // If tray icon can be updated to 1st sticker
        val currentStickers = database.getStickersByPack(packIdentifier)
        if (currentStickers.isEmpty()) {
            val trayFile = File(packDir, "tray_icon.png")
            ImageProcessor.createTrayIcon(bitmap, trayFile)
        }

        val sticker = Sticker(
            packIdentifier = packIdentifier,
            imageFileName = stickerFileName,
            emojis = if (emojis.isNotEmpty()) emojis else listOf("🔥"),
            sizeInBytes = stickerFile.length(),
            orderIndex = currentStickers.size
        )
        val insertedId = database.insertSticker(sticker)
        sticker.copy(id = insertedId)
    }

    suspend fun addExistingStickerFile(
        packIdentifier: String,
        sourceFile: File,
        emojis: List<String> = listOf("🎬"),
        isAnimated: Boolean = false
    ): Sticker = withContext(Dispatchers.IO) {
        val packDir = getPackDirectory(packIdentifier)
        val stickerFileName = "sticker_" + System.currentTimeMillis() + "_" + sourceFile.name
        val destFile = File(packDir, stickerFileName)

        val targetPack = database.getPack(packIdentifier)
        val packAlreadyAnimated = targetPack?.isAnimated == true
        val incomingIsAnimated = isAnimated || StickerPackValidator.isAnimatedWebpFile(sourceFile) ||
                sourceFile.name.contains("anim", ignoreCase = true)

        if (packAlreadyAnimated && !incomingIsAnimated) {
            // Convert static incoming image to animated WebP for animated pack
            AnimatedWebpEncoder.createAnimatedWebpFromStaticWebpFile(sourceFile, destFile)
        } else {
            sourceFile.copyTo(destFile, overwrite = true)
        }

        // If pack is marked as static or has no stickers and animated sticker is added, sync isAnimated flag and repair pack
        if (incomingIsAnimated) {
            database.updatePackIsAnimated(packIdentifier, true)
            repairPackConsistency(packIdentifier)
        }

        val currentStickers = database.getStickersByPack(packIdentifier)
        val sticker = Sticker(
            packIdentifier = packIdentifier,
            imageFileName = stickerFileName,
            emojis = if (emojis.isNotEmpty()) emojis else listOf("🎬"),
            sizeInBytes = destFile.length(),
            orderIndex = currentStickers.size
        )
        val insertedId = database.insertSticker(sticker)
        sticker.copy(id = insertedId)
    }

    suspend fun deleteSticker(stickerId: Long, packIdentifier: String, fileName: String) = withContext(Dispatchers.IO) {
        database.deleteSticker(stickerId)
        val packDir = getPackDirectory(packIdentifier)
        val file = File(packDir, fileName)
        if (file.exists()) {
            file.delete()
        }
    }

    suspend fun deletePack(packIdentifier: String) = withContext(Dispatchers.IO) {
        database.deletePack(packIdentifier)
        val packDir = getPackDirectory(packIdentifier)
        if (packDir.exists()) {
            packDir.deleteRecursively()
        }
    }

    suspend fun generateSamplePackIfEmpty() = withContext(Dispatchers.IO) {
        val existing = database.getAllPacks()
        if (existing.isNotEmpty()) return@withContext

        val pack = createPack(
            name = "TikStick Pack Oficial",
            publisher = "TikStick",
            isAnimated = false
        )

        val samples = listOf(
            Triple("¡Épico!", "🔥", Color.parseColor("#E91E63")),
            Triple("Top Viral", "🚀", Color.parseColor("#00E676")),
            Triple("¡Qué flow!", "✨", Color.parseColor("#651FFF")),
            Triple("Increíble", "😎", Color.parseColor("#FF9100"))
        )

        for ((text, emoji, color) in samples) {
            val bmp = ImageProcessor.createSampleStickerBitmap(text, emoji, color)
            addStickerToPack(pack.identifier, bmp, listOf(emoji))
            bmp.recycle()
        }
    }
}
