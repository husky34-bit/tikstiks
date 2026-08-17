package com.tikstick.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.tikstick.app.core.whatsapp.StickerPackValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object VideoProcessor {

    private const val TAG = "VideoProcessor"

    data class VideoInfo(
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val rotation: Int
    )

    private fun setRetrieverDataSource(context: Context, retriever: MediaMetadataRetriever, videoUri: Uri) {
        try {
            val pfd = context.contentResolver.openFileDescriptor(videoUri, "r")
            if (pfd != null) {
                retriever.setDataSource(pfd.fileDescriptor)
                pfd.close()
                return
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to open FileDescriptor for $videoUri, falling back to context URI", e)
        }
        retriever.setDataSource(context, videoUri)
    }

    fun getVideoInfo(context: Context, videoUri: Uri): VideoInfo? {
        val retriever = MediaMetadataRetriever()
        return try {
            setRetrieverDataSource(context, retriever, videoUri)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val widthStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val heightStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            val rotationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)

            VideoInfo(
                durationMs = durationStr?.toLongOrNull() ?: 0L,
                width = widthStr?.toIntOrNull() ?: 0,
                height = heightStr?.toIntOrNull() ?: 0,
                rotation = rotationStr?.toIntOrNull() ?: 0
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error reading video info", e)
            null
        } finally {
            try {
                retriever.release()
            } catch (ignored: Throwable) {}
        }
    }

    suspend fun convertVideoToAnimatedWebp(
        context: Context,
        videoUri: Uri,
        outputFile: File,
        startMs: Long,
        endMs: Long,
        fps: Int = 12,
        cropRect: RectF? = null,
        onProgress: (Float) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            setRetrieverDataSource(context, retriever, videoUri)

            val rotationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            val rotation = rotationStr?.toIntOrNull() ?: 0

            val duration = (endMs - startMs).coerceIn(400L, 3000L)
            val frameCount = ((duration / 1000.0) * fps).toInt().coerceIn(4, 36)
            val frameIntervalUs = (duration * 1000L) / frameCount
            val frameDurationMs = (duration / frameCount).toInt().coerceAtLeast(10)

            val frames = mutableListOf<AnimatedWebpEncoder.Frame>()

            for (i in 0 until frameCount) {
                val timeUs = (startMs * 1000L) + (i * frameIntervalUs)

                // Try OPTION_CLOSEST first, fallback to OPTION_CLOSEST_SYNC if device decoder requires it
                var rawBitmap: Bitmap? = try {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                } catch (e: Throwable) {
                    null
                }

                if (rawBitmap == null) {
                    rawBitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }

                if (rawBitmap == null) continue

                // Handle rotation if needed
                val orientedBitmap = if (rotation != 0) {
                    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                    val rotated = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                    if (rotated != rawBitmap) rawBitmap.recycle()
                    rotated
                } else {
                    rawBitmap
                }

                // Process into exact 512x512 transparent sticker canvas
                val processed = ImageProcessor.create512x512StickerBitmap(
                    source = orientedBitmap,
                    cropRect = cropRect,
                    paddingPx = 16
                )
                orientedBitmap.recycle()

                frames.add(
                    AnimatedWebpEncoder.Frame(
                        bitmap = processed,
                        durationMs = frameDurationMs
                    )
                )

                onProgress((i + 1).toFloat() / (frameCount * 1.3f))
            }

            if (frames.isEmpty()) {
                Log.e(TAG, "No video frames could be extracted from $videoUri")
                return@withContext false
            }

            // Encode to animated WebP with built-in size management
            val success = AnimatedWebpEncoder.encodeFramesToAnimatedWebp(
                frames = frames,
                outputFile = outputFile
            )

            // Clean up frame bitmaps
            for (f in frames) {
                try {
                    f.bitmap.recycle()
                } catch (ignored: Throwable) {}
            }

            onProgress(1.0f)
            val isValid = success && outputFile.exists() && outputFile.length() > 0 &&
                    outputFile.length() <= StickerPackValidator.MAX_ANIMATED_STICKER_SIZE_BYTES

            Log.d(TAG, "Video to animated WebP finished: success=$isValid, size=${outputFile.length()} bytes")
            isValid
        } catch (e: Exception) {
            Log.e(TAG, "Error in convertVideoToAnimatedWebp", e)
            false
        } finally {
            try {
                retriever.release()
            } catch (ignored: Throwable) {}
        }
    }
}
