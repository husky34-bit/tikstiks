package com.tikstick.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import com.tikstick.app.core.whatsapp.StickerPackValidator
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.min

object ImageProcessor {

    private const val TAG = "ImageProcessor"

    /**
     * Loads a Bitmap from Uri with EXIF orientation correction and saves it as a 512x512 WebP sticker.
     */
    fun processImageToStickerWebP(
        context: Context,
        imageUri: Uri,
        outputFile: File,
        cropRect: RectF? = null,
        paddingPx: Int = 16
    ): Boolean {
        return try {
            val orientedBitmap = loadOrientedBitmap(context, imageUri) ?: return false

            val stickerBitmap = create512x512StickerBitmap(orientedBitmap, cropRect, paddingPx)
            val success = saveBitmapAsWebP(stickerBitmap, outputFile, quality = 85)
            stickerBitmap.recycle()
            orientedBitmap.recycle()
            success
        } catch (e: Exception) {
            Log.e(TAG, "Error processing image to sticker WebP", e)
            false
        }
    }

    private fun loadOrientedBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            var inputStream: InputStream? = context.contentResolver.openInputStream(uri) ?: return null
            val bitmap = BitmapFactory.decodeStream(inputStream) ?: return null
            inputStream?.close()

            // Check EXIF orientation
            var orientation = ExifInterface.ORIENTATION_NORMAL
            try {
                inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    val exif = ExifInterface(inputStream)
                    orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                    inputStream.close()
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Could not read EXIF orientation", e)
            }

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                else -> return bitmap
            }

            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) {
                bitmap.recycle()
            }
            rotated
        } catch (e: Exception) {
            Log.e(TAG, "loadOrientedBitmap error", e)
            null
        }
    }

    /**
     * Scales and centers a Bitmap inside a 512x512 canvas with transparent margins.
     */
    fun create512x512StickerBitmap(
        source: Bitmap,
        cropRect: RectF? = null,
        paddingPx: Int = 16
    ): Bitmap {
        val targetSize = StickerPackValidator.STICKER_SIZE_PX // 512
        val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        // Determine cropped source
        val croppedSource = if (cropRect != null && cropRect.width() > 0 && cropRect.height() > 0) {
            val srcX = (cropRect.left * source.width).toInt().coerceIn(0, source.width - 1)
            val srcY = (cropRect.top * source.height).toInt().coerceIn(0, source.height - 1)
            val srcW = (cropRect.width() * source.width).toInt().coerceIn(1, source.width - srcX)
            val srcH = (cropRect.height() * source.height).toInt().coerceIn(1, source.height - srcY)
            Bitmap.createBitmap(source, srcX, srcY, srcW, srcH)
        } else {
            // Default center crop to 1:1
            val minDim = min(source.width, source.height)
            val srcX = (source.width - minDim) / 2
            val srcY = (source.height - minDim) / 2
            Bitmap.createBitmap(source, srcX, srcY, minDim, minDim)
        }

        // Available area with padding
        val availableSize = targetSize - (paddingPx * 2)
        val destRect = Rect(paddingPx, paddingPx, paddingPx + availableSize, paddingPx + availableSize)
        val srcRect = Rect(0, 0, croppedSource.width, croppedSource.height)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(croppedSource, srcRect, destRect, paint)

        if (croppedSource != source) {
            croppedSource.recycle()
        }

        return output
    }

    /**
     * Creates a 96x96 PNG tray icon (< 50 KB).
     */
    fun createTrayIcon(source: Bitmap, outputFile: File): Boolean {
        val targetSize = StickerPackValidator.TRAY_ICON_SIZE_PX // 96
        val trayBitmap = Bitmap.createScaledBitmap(source, targetSize, targetSize, true)
        return try {
            val parentDir = outputFile.parentFile
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs()
            }
            val fos = FileOutputStream(outputFile)
            trayBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            fos.flush()
            fos.close()
            trayBitmap.recycle()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error creating tray icon", e)
            false
        }
    }

    /**
     * Compresses bitmap to WebP ensuring <= 100 KB for static stickers.
     */
    fun saveBitmapAsWebP(bitmap: Bitmap, outputFile: File, quality: Int = 85): Boolean {
        var currentQuality = quality
        var bytes: ByteArray

        do {
            val stream = ByteArrayOutputStream()
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            bitmap.compress(format, currentQuality, stream)
            bytes = stream.toByteArray()
            if (bytes.size <= StickerPackValidator.MAX_STATIC_STICKER_SIZE_BYTES || currentQuality <= 30) {
                break
            }
            currentQuality -= 15
        } while (currentQuality > 20)

        return try {
            val parentDir = outputFile.parentFile
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs()
            }
            val fos = FileOutputStream(outputFile)
            fos.write(bytes)
            fos.flush()
            fos.close()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error saving bitmap as WebP", e)
            false
        }
    }

    /**
     * Generates a decorative sample sticker bitmap (e.g. for initial starter pack).
     */
    fun createSampleStickerBitmap(text: String, emoji: String, bgColor: Int): Bitmap {
        val size = StickerPackValidator.STICKER_SIZE_PX
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        val radius = (size - 32) / 2f
        canvas.drawCircle(size / 2f, size / 2f, radius, circlePaint)

        // Draw inner ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }
        canvas.drawCircle(size / 2f, size / 2f, radius - 8f, ringPaint)

        // Draw Emoji
        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 150f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(emoji, size / 2f, (size / 2f) - 20, emojiPaint)

        // Draw Text
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 46f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(text, size / 2f, (size / 2f) + 110, textPaint)

        return bitmap
    }

    /**
     * Public helper: decode a Bitmap from a content or file URI with EXIF orientation correction.
     */
    fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return loadOrientedBitmap(context, uri)
    }
}
