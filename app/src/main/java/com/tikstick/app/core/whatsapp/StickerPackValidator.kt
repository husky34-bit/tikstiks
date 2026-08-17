package com.tikstick.app.core.whatsapp

import android.graphics.BitmapFactory
import com.tikstick.app.domain.model.Sticker
import com.tikstick.app.domain.model.StickerPack
import com.tikstick.app.domain.model.StickerValidationResult
import java.io.File

object StickerPackValidator {

    const val STICKER_SIZE_PX = 512
    const val TRAY_ICON_SIZE_PX = 96

    const val MAX_STATIC_STICKER_SIZE_BYTES = 100 * 1024L // 100 KB
    const val MAX_ANIMATED_STICKER_SIZE_BYTES = 500 * 1024L // 500 KB
    const val MAX_TRAY_ICON_SIZE_BYTES = 50 * 1024L // 50 KB

    const val MIN_STICKERS_PER_PACK = 3
    const val MAX_STICKERS_PER_PACK = 30

    fun isAnimatedWebpFile(file: File): Boolean {
        if (!file.exists() || file.length() < 20) return false
        return try {
            val bytes = ByteArray(minOf(file.length().toInt(), 2048))
            file.inputStream().use { input ->
                input.read(bytes)
            }
            isAnimatedWebpBytes(bytes)
        } catch (e: Throwable) {
            false
        }
    }

    fun isAnimatedWebpBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 20) return false
        val isRiff = bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte()
        val isWebp = bytes[8] == 'W'.code.toByte() &&
                bytes[9] == 'E'.code.toByte() &&
                bytes[10] == 'B'.code.toByte() &&
                bytes[11] == 'P'.code.toByte()

        if (!isRiff || !isWebp) return false

        var offset = 12
        while (offset + 8 <= bytes.size) {
            val fourCc = String(bytes, offset, 4, Charsets.US_ASCII)
            if (fourCc == "ANIM" || fourCc == "ANMF") {
                return true
            }
            if (fourCc == "VP8X" && offset + 12 <= bytes.size) {
                val flags = bytes[offset + 8].toInt()
                val isAnimationBitSet = (flags and 0x02) != 0
                if (isAnimationBitSet) return true
            }
            val b0 = bytes[offset + 4].toInt() and 0xFF
            val b1 = bytes[offset + 5].toInt() and 0xFF
            val b2 = bytes[offset + 6].toInt() and 0xFF
            val b3 = bytes[offset + 7].toInt() and 0xFF
            val chunkSize = b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
            val paddedLength = 8 + chunkSize + (chunkSize % 2)
            if (paddedLength <= 8) break
            offset += paddedLength
        }
        return false
    }

    fun validatePack(pack: StickerPack, packDir: File): StickerValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (pack.identifier.isBlank()) {
            errors.add("El identificador del pack no puede estar vacío.")
        }
        if (pack.name.isBlank()) {
            errors.add("El nombre del pack no puede estar vacío.")
        }
        if (pack.publisher.isBlank()) {
            errors.add("El creador del pack no puede estar vacío.")
        }

        val stickerCount = pack.stickers.size
        if (stickerCount < MIN_STICKERS_PER_PACK) {
            errors.add("El pack debe tener al menos $MIN_STICKERS_PER_PACK stickers (tiene $stickerCount).")
        } else if (stickerCount > MAX_STICKERS_PER_PACK) {
            errors.add("El pack no puede tener más de $MAX_STICKERS_PER_PACK stickers (tiene $stickerCount).")
        }

        // Validate tray icon
        val trayFile = File(packDir, pack.trayImageFileName)
        if (!trayFile.exists() || trayFile.length() == 0L) {
            errors.add("El ícono de bandeja '${pack.trayImageFileName}' no existe.")
        } else {
            if (trayFile.length() > MAX_TRAY_ICON_SIZE_BYTES) {
                errors.add("El ícono de bandeja supera los 50 KB (${trayFile.length() / 1024} KB).")
            }
            try {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(trayFile.absolutePath, options)
                if (options.outWidth > 0 && options.outHeight > 0) {
                    if (options.outWidth != TRAY_ICON_SIZE_PX || options.outHeight != TRAY_ICON_SIZE_PX) {
                        warnings.add("El ícono de bandeja debería ser de ${TRAY_ICON_SIZE_PX}x${TRAY_ICON_SIZE_PX} px (actual: ${options.outWidth}x${options.outHeight}).")
                    }
                }
            } catch (e: Throwable) {
                // Ignore decoding errors in mock / headless environments
            }
        }

        // Validate each sticker
        for ((index, sticker) in pack.stickers.withIndex()) {
            val stickerFile = File(packDir, sticker.imageFileName)
            if (!stickerFile.exists() || stickerFile.length() == 0L) {
                errors.add("El sticker #${index + 1} (${sticker.imageFileName}) no existe en disco.")
                continue
            }

            val isStickerAnimated = isAnimatedWebpFile(stickerFile)

            if (pack.isAnimated) {
                if (stickerFile.length() > MAX_ANIMATED_STICKER_SIZE_BYTES) {
                    errors.add("El sticker #${index + 1} supera el límite de 500 KB (${stickerFile.length() / 1024} KB).")
                }
                if (!isStickerAnimated) {
                    errors.add("El sticker #${index + 1} es una imagen estática. WhatsApp requiere que todos los stickers de un pack animado sean animados.")
                }
            } else {
                if (stickerFile.length() > MAX_STATIC_STICKER_SIZE_BYTES) {
                    errors.add("El sticker #${index + 1} supera el límite de 100 KB (${stickerFile.length() / 1024} KB).")
                }
                if (isStickerAnimated) {
                    errors.add("El sticker #${index + 1} es animado. WhatsApp requiere que todos los stickers de un pack estático sean fotos.")
                }
            }

            try {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(stickerFile.absolutePath, options)
                if (options.outWidth > 0 && options.outHeight > 0) {
                    if (options.outWidth != STICKER_SIZE_PX || options.outHeight != STICKER_SIZE_PX) {
                        errors.add("El sticker #${index + 1} debe medir exactamente ${STICKER_SIZE_PX}x${STICKER_SIZE_PX} px (actual: ${options.outWidth}x${options.outHeight}).")
                    }
                }
            } catch (e: Throwable) {
                // Ignore decoding errors in mock / headless environments
            }
        }

        return StickerValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            warnings = warnings
        )
    }

    fun validateStickerFile(file: File, isAnimated: Boolean): StickerValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (!file.exists()) {
            return StickerValidationResult(false, listOf("El archivo no existe."))
        }

        val maxBytes = if (isAnimated) MAX_ANIMATED_STICKER_SIZE_BYTES else MAX_STATIC_STICKER_SIZE_BYTES
        val maxKb = if (isAnimated) 500 else 100
        if (file.length() > maxBytes) {
            errors.add("El archivo pesa ${file.length() / 1024} KB, supera el límite de ${maxKb} KB.")
        }

        val fileIsAnimated = isAnimatedWebpFile(file)
        if (isAnimated && !fileIsAnimated) {
            errors.add("El archivo debe ser un WebP animado.")
        } else if (!isAnimated && fileIsAnimated) {
            errors.add("El archivo es un WebP animado pero se esperaba una imagen estática.")
        }

        try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, options)
            if (options.outWidth > 0 && options.outHeight > 0) {
                if (options.outWidth != STICKER_SIZE_PX || options.outHeight != STICKER_SIZE_PX) {
                    errors.add("El tamaño debe ser exactamente ${STICKER_SIZE_PX}x${STICKER_SIZE_PX} px (actual: ${options.outWidth}x${options.outHeight}).")
                }
            }
        } catch (e: Throwable) {
            // Ignore in headless / test environment
        }

        return StickerValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            warnings = warnings
        )
    }
}
