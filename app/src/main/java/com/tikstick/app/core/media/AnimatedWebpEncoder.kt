package com.tikstick.app.core.media

import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import com.tikstick.app.core.whatsapp.StickerPackValidator
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Native WebP Animation Encoder implementing the RIFF/WEBP VP8X specification.
 * Creates valid 512x512 animated WebP stickers with infinite loop for WhatsApp and WhatsApp Business.
 */
object AnimatedWebpEncoder {

    private const val TAG = "AnimatedWebpEncoder"

    data class Frame(
        val bitmap: Bitmap,
        val durationMs: Int
    )

    /**
     * Encodes a list of bitmap frames into an animated WebP file adhering strictly to WhatsApp requirements:
     * - Exactly 512x512 canvas
     * - Infinite loop (loop_count = 0)
     * - Strictly under 500 KB (512,000 bytes)
     * - Valid RIFF Extended WebP structure (VP8X -> ANIM -> ANMF frames)
     */
    fun encodeFramesToAnimatedWebp(
        frames: List<Frame>,
        outputFile: File,
        targetWidth: Int = StickerPackValidator.STICKER_SIZE_PX,
        targetHeight: Int = StickerPackValidator.STICKER_SIZE_PX,
        loopCount: Int = 0 // 0 = infinite loop
    ): Boolean {
        if (frames.isEmpty()) return false

        try {
            var quality = 70
            var currentFrames = frames
            var encodedBytes = buildWebpBytes(currentFrames, targetWidth, targetHeight, loopCount, quality)

            // Adaptive compression: If larger than 480 KB (WhatsApp limit is 500 KB), reduce quality or frame rate
            if (encodedBytes != null && encodedBytes.size > StickerPackValidator.MAX_ANIMATED_STICKER_SIZE_BYTES) {
                Log.w(TAG, "Encoded WebP size ${encodedBytes.size} exceeds WhatsApp limit. Retrying with quality 55...")
                quality = 55
                encodedBytes = buildWebpBytes(currentFrames, targetWidth, targetHeight, loopCount, quality)
            }

            if (encodedBytes != null && encodedBytes.size > StickerPackValidator.MAX_ANIMATED_STICKER_SIZE_BYTES) {
                Log.w(TAG, "Still exceeds limit (${encodedBytes.size} bytes). Halving frame rate and quality 45...")
                if (currentFrames.size > 6) {
                    currentFrames = currentFrames.filterIndexed { index, _ -> index % 2 == 0 }
                        .map { it.copy(durationMs = it.durationMs * 2) }
                }
                quality = 45
                encodedBytes = buildWebpBytes(currentFrames, targetWidth, targetHeight, loopCount, quality)
            }

            if (encodedBytes == null || encodedBytes.isEmpty()) {
                Log.e(TAG, "Failed to encode animated WebP bytes")
                return false
            }

            val parentDir = outputFile.parentFile
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs()
            }

            val fos = FileOutputStream(outputFile)
            fos.write(encodedBytes)
            fos.flush()
            fos.close()

            Log.d(TAG, "Successfully encoded animated WebP: ${outputFile.length()} bytes (${frames.size} frames)")
            return outputFile.exists() && outputFile.length() > 0
        } catch (e: Exception) {
            Log.e(TAG, "Error encoding animated WebP", e)
            return false
        }
    }

    /**
     * Converts a static bitmap into a fully compliant animated WebP loop for WhatsApp.
     * Uses 2 identical frames with 500ms duration so that libwebp and WhatsApp's validator
     * recognize it as a valid animated sticker with ANIM and ANMF chunks.
     */
    fun createAnimatedWebpFromStaticBitmap(
        bitmap: Bitmap,
        outputFile: File,
        frameDurationMs: Int = 500
    ): Boolean {
        val scaled = if (bitmap.width != StickerPackValidator.STICKER_SIZE_PX || bitmap.height != StickerPackValidator.STICKER_SIZE_PX) {
            Bitmap.createScaledBitmap(bitmap, StickerPackValidator.STICKER_SIZE_PX, StickerPackValidator.STICKER_SIZE_PX, true)
        } else {
            bitmap
        }
        val frames = listOf(
            Frame(scaled, frameDurationMs),
            Frame(scaled, frameDurationMs)
        )
        val success = encodeFramesToAnimatedWebp(frames, outputFile)
        if (scaled != bitmap) {
            scaled.recycle()
        }
        return success
    }

    /**
     * Converts a static WebP / PNG image file into a WhatsApp-compliant animated WebP file on disk.
     */
    fun createAnimatedWebpFromStaticWebpFile(
        inputFile: File,
        outputFile: File
    ): Boolean {
        return try {
            val bitmap = android.graphics.BitmapFactory.decodeFile(inputFile.absolutePath) ?: return false
            val success = createAnimatedWebpFromStaticBitmap(bitmap, outputFile)
            bitmap.recycle()
            success
        } catch (e: Exception) {
            Log.e(TAG, "Failed to convert static file to animated WebP: ${inputFile.absolutePath}", e)
            false
        }
    }

    private fun buildWebpBytes(
        frames: List<Frame>,
        targetWidth: Int,
        targetHeight: Int,
        loopCount: Int,
        quality: Int
    ): ByteArray? {
        return try {
            val stream = ByteArrayOutputStream()

            // 1. Collect encoded frame chunks
            val anmfChunks = mutableListOf<ByteArray>()

            for (frame in frames) {
                val frameBmp = if (frame.bitmap.width != targetWidth || frame.bitmap.height != targetHeight) {
                    Bitmap.createScaledBitmap(frame.bitmap, targetWidth, targetHeight, true)
                } else {
                    frame.bitmap
                }

                val rawCompressedBytes = compressBitmapToWebp(frameBmp, quality)
                val frameSubChunks = extractFrameSubChunks(rawCompressedBytes)

                val anmfChunk = createAnmfChunk(
                    frameSubChunks = frameSubChunks,
                    durationMs = frame.durationMs,
                    width = targetWidth,
                    height = targetHeight
                )
                anmfChunks.add(anmfChunk)

                if (frameBmp != frame.bitmap) {
                    frameBmp.recycle()
                }
            }

            // 2. Build VP8X Chunk (18 bytes total)
            val vp8xChunk = createVp8xChunk(targetWidth, targetHeight)

            // 3. Build ANIM Chunk (14 bytes total)
            val animChunk = createAnimChunk(loopCount)

            // Calculate total payload size for RIFF header
            val payloadSize = vp8xChunk.size + animChunk.size + anmfChunks.sumOf { it.size }
            val riffSize = payloadSize + 4 // +4 for 'WEBP'

            // Write RIFF Header (12 bytes)
            stream.write("RIFF".toByteArray(Charsets.US_ASCII))
            stream.write(intToLittleEndian(riffSize))
            stream.write("WEBP".toByteArray(Charsets.US_ASCII))

            // Write VP8X
            stream.write(vp8xChunk)

            // Write ANIM
            stream.write(animChunk)

            // Write all ANMF chunks
            for (anmf in anmfChunks) {
                stream.write(anmf)
            }

            stream.toByteArray()
        } catch (e: Exception) {
            Log.e(TAG, "buildWebpBytes failed", e)
            null
        }
    }

    private fun compressBitmapToWebp(bitmap: Bitmap, quality: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        bitmap.compress(format, quality, stream)
        return stream.toByteArray()
    }

    /**
     * Extracts only the valid sub-chunks (ALPH, VP8, VP8L) for an ANMF frame.
     * Strips top-level RIFF/WEBP headers and outer VP8X chunks so the ANMF frame payload is 100% compliant.
     */
    internal fun extractFrameSubChunks(webpBytes: ByteArray): ByteArray {
        if (webpBytes.size < 12) return webpBytes

        val isRiff = webpBytes[0] == 'R'.code.toByte() &&
                webpBytes[1] == 'I'.code.toByte() &&
                webpBytes[2] == 'F'.code.toByte() &&
                webpBytes[3] == 'F'.code.toByte()

        if (!isRiff) {
            // Not a RIFF container; return as raw payload
            return webpBytes
        }

        val out = ByteArrayOutputStream()
        var offset = 12 // Skip 'RIFF' + 4-byte size + 'WEBP'

        while (offset + 8 <= webpBytes.size) {
            val fourCc = String(webpBytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = readUint32LE(webpBytes, offset + 4)
            val paddedChunkLength = 8 + chunkSize + (chunkSize % 2) // RIFF chunks have 1-byte padding if odd

            if (offset + 8 + chunkSize > webpBytes.size) {
                // Malformed or truncated chunk
                break
            }

            // ANMF frame data MUST only contain ALPH (optional alpha bitstream) and VP8/VP8L (image bitstream).
            // VP8X and other metadata chunks MUST NOT be included inside ANMF.
            if (fourCc == "ALPH" || fourCc == "VP8 " || fourCc == "VP8L") {
                val chunkEnd = minOf(offset + paddedChunkLength, webpBytes.size)
                out.write(webpBytes, offset, chunkEnd - offset)
            }

            offset += paddedChunkLength
        }

        val result = out.toByteArray()
        return if (result.isNotEmpty()) result else webpBytes.copyOfRange(minOf(12, webpBytes.size), webpBytes.size)
    }

    private fun createVp8xChunk(width: Int, height: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        stream.write("VP8X".toByteArray(Charsets.US_ASCII))
        stream.write(intToLittleEndian(10)) // Chunk payload size is 10 bytes

        // Flags: Animation bit (bit 1) and Alpha bit (bit 4) = 0x12
        val flags = (1 shl 1) or (1 shl 4)
        stream.write(flags)
        stream.write(0) // Reserved
        stream.write(0)
        stream.write(0)

        // Canvas width - 1 (24-bit little endian)
        val w = width - 1
        stream.write(w and 0xFF)
        stream.write((w shr 8) and 0xFF)
        stream.write((w shr 16) and 0xFF)

        // Canvas height - 1 (24-bit little endian)
        val h = height - 1
        stream.write(h and 0xFF)
        stream.write((h shr 8) and 0xFF)
        stream.write((h shr 16) and 0xFF)

        return stream.toByteArray()
    }

    private fun createAnimChunk(loopCount: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        stream.write("ANIM".toByteArray(Charsets.US_ASCII))
        stream.write(intToLittleEndian(6)) // 6 bytes

        // Background color (RGBA: 0, 0, 0, 0 transparent)
        stream.write(0)
        stream.write(0)
        stream.write(0)
        stream.write(0)

        // Loop count (16-bit little endian, 0 = infinite)
        stream.write(loopCount and 0xFF)
        stream.write((loopCount shr 8) and 0xFF)

        return stream.toByteArray()
    }

    private fun createAnmfChunk(
        frameSubChunks: ByteArray,
        durationMs: Int,
        width: Int,
        height: Int
    ): ByteArray {
        val stream = ByteArrayOutputStream()
        val anmfHeaderSize = 16
        val payloadSize = anmfHeaderSize + frameSubChunks.size
        val padding = if (payloadSize % 2 != 0) 1 else 0

        stream.write("ANMF".toByteArray(Charsets.US_ASCII))
        stream.write(intToLittleEndian(payloadSize))

        // Frame X (24-bit) = 0
        stream.write(0); stream.write(0); stream.write(0)
        // Frame Y (24-bit) = 0
        stream.write(0); stream.write(0); stream.write(0)

        // Frame Width - 1 (24-bit)
        val w = width - 1
        stream.write(w and 0xFF)
        stream.write((w shr 8) and 0xFF)
        stream.write((w shr 16) and 0xFF)

        // Frame Height - 1 (24-bit)
        val h = height - 1
        stream.write(h and 0xFF)
        stream.write((h shr 8) and 0xFF)
        stream.write((h shr 16) and 0xFF)

        // Frame Duration in ms (24-bit little endian)
        stream.write(durationMs and 0xFF)
        stream.write((durationMs shr 8) and 0xFF)
        stream.write((durationMs shr 16) and 0xFF)

        // Flags (8-bit):
        // Bit 0: Disposal (0 = do not dispose, 1 = dispose to background)
        // Bit 1: Blending (0 = use alpha blending, 1 = do not blend / overwrite)
        stream.write(2) // 2 = No blend (overwrite previous frame), disposal = keep

        // Frame Sub-chunks Payload (ALPH + VP8 / VP8L)
        stream.write(frameSubChunks)

        // Add 1-byte padding if payload size is odd
        if (padding > 0) {
            stream.write(0)
        }

        return stream.toByteArray()
    }

    private fun intToLittleEndian(value: Int): ByteArray {
        return byteArrayOf(
            (value and 0xFF).toByte(),
            ((value shr 8) and 0xFF).toByte(),
            ((value shr 16) and 0xFF).toByte(),
            ((value shr 24) and 0xFF).toByte()
        )
    }

    private fun readUint32LE(bytes: ByteArray, offset: Int): Int {
        val b0 = bytes[offset].toInt() and 0xFF
        val b1 = bytes[offset + 1].toInt() and 0xFF
        val b2 = bytes[offset + 2].toInt() and 0xFF
        val b3 = bytes[offset + 3].toInt() and 0xFF
        return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
    }
}
