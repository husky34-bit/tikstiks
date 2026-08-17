package com.tikstick.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device background removal using ML Kit Subject Segmentation (via Google Play Services).
 * Works completely offline once the model is downloaded — no API key required.
 *
 * The model downloads automatically on first app launch via Play Services.
 */
object BackgroundRemover {

    private val segmenter by lazy {
        SubjectSegmentation.getClient(
            SubjectSegmenterOptions.Builder()
                .enableForegroundBitmap()
                .build()
        )
    }

    /**
     * Removes the background from [inputBitmap] using on-device ML.
     * Returns a new ARGB_8888 Bitmap with transparent background.
     * Falls back to the original bitmap if segmentation fails.
     *
     * The [inputBitmap] is NOT recycled by this function.
     */
    suspend fun removeBackground(
        inputBitmap: Bitmap,
        context: Context? = null
    ): Bitmap = withContext(Dispatchers.Default) {
        try {
            // Ensure ARGB_8888 — required by ML Kit
            val workingBitmap = inputBitmap.copy(Bitmap.Config.ARGB_8888, true)
            val image = InputImage.fromBitmap(workingBitmap, 0)

            val result = suspendCancellableCoroutine<Bitmap?> { cont ->
                segmenter.process(image)
                    .addOnSuccessListener { segResult ->
                        cont.resume(segResult.foregroundBitmap)
                    }
                    .addOnFailureListener { e ->
                        cont.resumeWithException(e)
                    }
            }

            workingBitmap.recycle()
            result ?: inputBitmap.copy(Bitmap.Config.ARGB_8888, false)
        } catch (e: Exception) {
            android.util.Log.w("BackgroundRemover", "Segmentation failed, returning original: ${e.message}")
            inputBitmap.copy(Bitmap.Config.ARGB_8888, false)
        }
    }

    /**
     * Removes background from an image URI and saves the result as a 512x512 WebP file.
     * Returns true on success.
     */
    suspend fun removeBackgroundFromUri(
        context: Context,
        imageUri: Uri,
        outputFile: File
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val sourceBitmap = ImageProcessor.decodeBitmapFromUri(context, imageUri)
                ?: return@withContext false

            val transparentBitmap = removeBackground(sourceBitmap, context)
            sourceBitmap.recycle()

            // Scale onto 512x512 canvas with 16px margin and transparent background
            val finalBitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(finalBitmap)
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            val srcRect = Rect(0, 0, transparentBitmap.width, transparentBitmap.height)
            val dstRect = Rect(16, 16, 496, 496)
            canvas.drawBitmap(transparentBitmap, srcRect, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            transparentBitmap.recycle()

            outputFile.parentFile?.mkdirs()
            outputFile.outputStream().use { out ->
                @Suppress("DEPRECATION")
                finalBitmap.compress(Bitmap.CompressFormat.WEBP, 90, out)
            }
            finalBitmap.recycle()
            outputFile.exists() && outputFile.length() > 0
        } catch (e: Exception) {
            android.util.Log.e("BackgroundRemover", "removeBackgroundFromUri error: ${e.message}", e)
            false
        }
    }

    /**
     * Composites [foregroundBitmap] over a checkerboard for transparency preview in UI.
     */
    fun createTransparencyPreview(foregroundBitmap: Bitmap, size: Int = 512): Bitmap {
        val preview = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(preview)
        val cellSize = size / 16
        val lightGray = Paint().apply { color = Color.parseColor("#E0E0E0") }
        val darkGray = Paint().apply { color = Color.parseColor("#BDBDBD") }
        for (row in 0..15) {
            for (col in 0..15) {
                val p = if ((row + col) % 2 == 0) lightGray else darkGray
                canvas.drawRect(
                    (col * cellSize).toFloat(), (row * cellSize).toFloat(),
                    ((col + 1) * cellSize).toFloat(), ((row + 1) * cellSize).toFloat(), p
                )
            }
        }
        val srcRect = Rect(0, 0, foregroundBitmap.width, foregroundBitmap.height)
        val dstRect = Rect(0, 0, size, size)
        canvas.drawBitmap(foregroundBitmap, srcRect, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return preview
    }
}
