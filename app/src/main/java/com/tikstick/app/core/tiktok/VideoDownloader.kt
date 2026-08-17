package com.tikstick.app.core.tiktok

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object VideoDownloader {

    private const val TAG = "VideoDownloader"

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    /**
     * Resolves a TikTok share link / URL, finds the direct MP4 video stream without watermark,
     * and downloads it to a local cache file.
     */
    suspend fun downloadVideo(
        context: Context,
        rawUrl: String,
        onProgress: (Float) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = TikTokUrlParser.extractUrl(rawUrl) ?: rawUrl.trim()
            Log.d(TAG, "Starting download for TikTok URL: $cleanUrl")

            // Step 1: Resolve redirects (e.g. vm.tiktok.com/xyz -> https://www.tiktok.com/@user/video/123456)
            onProgress(0.05f)
            val resolvedUrl = resolveRedirects(cleanUrl)
            Log.d(TAG, "Resolved URL: $resolvedUrl")

            // Step 2: Extract direct MP4 stream URL using multi-tier extractor
            onProgress(0.15f)
            val directStreamUrl = extractDirectVideoUrl(resolvedUrl)
            if (directStreamUrl.isNullOrBlank()) {
                return@withContext Result.failure(Exception("No se pudo obtener el video de TikTok. Comprueba el enlace o que el video sea público."))
            }

            Log.d(TAG, "Direct video stream URL obtained: $directStreamUrl")
            onProgress(0.25f)

            // Step 3: Download the actual MP4 file
            val downloadDir = File(context.cacheDir, "tiktok_downloads").apply {
                if (!exists()) mkdirs()
            }
            val outputFile = File(downloadDir, "tiktok_${System.currentTimeMillis()}.mp4")

            val downloadSuccess = downloadStreamToFile(directStreamUrl, outputFile) { streamProgress ->
                // Map stream progress from 0.25 to 1.0
                onProgress(0.25f + (streamProgress * 0.75f))
            }

            if (!downloadSuccess || !outputFile.exists() || outputFile.length() < 1024) {
                outputFile.delete()
                return@withContext Result.failure(Exception("Error al descargar el archivo de video."))
            }

            // Verify file is not HTML
            val isHtml = checkIfFileIsHtml(outputFile)
            if (isHtml) {
                outputFile.delete()
                return@withContext Result.failure(Exception("El enlace recibido no es un video válido."))
            }

            Log.d(TAG, "Video downloaded successfully: ${outputFile.absolutePath} (${outputFile.length()} bytes)")
            onProgress(1.0f)
            Result.success(outputFile)
        } catch (e: Exception) {
            Log.e(TAG, "downloadVideo error: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Resolves HTTP 301/302 redirects for short TikTok URLs (vm.tiktok.com, vt.tiktok.com, etc.)
     */
    private fun resolveRedirects(initialUrl: String): String {
        return try {
            val url = URL(initialUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.connect()
            val finalUrl = connection.url.toString()
            connection.disconnect()
            finalUrl
        } catch (e: Exception) {
            Log.w(TAG, "Redirect resolution fallback: ${e.message}")
            initialUrl
        }
    }

    /**
     * Multi-tier extractor for TikTok direct MP4 streams without watermark.
     */
    private fun extractDirectVideoUrl(tikTokUrl: String): String? {
        // Tier 1: TikWM Public API (High speed, clean MP4 no watermark)
        try {
            val encoded = URLEncoder.encode(tikTokUrl, "UTF-8")
            val apiUrl = "https://www.tikwm.com/api/?url=$encoded"
            val request = Request.Builder()
                .url(apiUrl)
                .header("User-Agent", USER_AGENT)
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val jsonStr = response.body?.string()
                if (!jsonStr.isNullOrBlank()) {
                    val root = JSONObject(jsonStr)
                    val data = root.optJSONObject("data")
                    if (data != null) {
                        val playUrl = data.optString("play").takeIf { it.isNotBlank() }
                            ?: data.optString("wmplay").takeIf { it.isNotBlank() }
                        if (!playUrl.isNullOrBlank()) {
                            return playUrl
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Tier 1 TikWM failed: ${e.message}")
        }

        // Tier 2: Tiklydown API fallback
        try {
            val encoded = URLEncoder.encode(tikTokUrl, "UTF-8")
            val apiUrl = "https://api.tiklydown.eu.org/api/download?url=$encoded"
            val request = Request.Builder()
                .url(apiUrl)
                .header("User-Agent", USER_AGENT)
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val jsonStr = response.body?.string()
                if (!jsonStr.isNullOrBlank()) {
                    val root = JSONObject(jsonStr)
                    val videoObj = root.optJSONObject("video")
                    val noWmUrl = videoObj?.optString("noWatermark")?.takeIf { it.isNotBlank() }
                        ?: videoObj?.optString("watermark")?.takeIf { it.isNotBlank() }
                    if (!noWmUrl.isNullOrBlank()) {
                        return noWmUrl
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Tier 2 Tiklydown failed: ${e.message}")
        }

        // Tier 3: Extract Video ID and query TikTok Aweme Feed API
        val videoId = extractVideoId(tikTokUrl)
        if (!videoId.isNullOrBlank()) {
            try {
                val awemeUrl = "https://api16-normal-c-useast1a.tiktokv.com/aweme/v1/feed/?aweme_id=$videoId"
                val request = Request.Builder()
                    .url(awemeUrl)
                    .header("User-Agent", USER_AGENT)
                    .build()

                val response = client.newCall(request).execute()
                if (response.isSuccessful) {
                    val jsonStr = response.body?.string()
                    if (!jsonStr.isNullOrBlank()) {
                        val root = JSONObject(jsonStr)
                        val awemeList = root.optJSONArray("aweme_list")
                        if (awemeList != null && awemeList.length() > 0) {
                            val aweme = awemeList.getJSONObject(0)
                            val video = aweme.optJSONObject("video")
                            val playAddr = video?.optJSONObject("play_addr")
                            val urlList = playAddr?.optJSONArray("url_list")
                            if (urlList != null && urlList.length() > 0) {
                                return urlList.getString(0)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Tier 3 Aweme API failed: ${e.message}")
            }
        }

        // Tier 4: Scrape page HTML for SIGI_STATE or __UNIVERSAL_DATA_FOR_REHYDRATION__
        try {
            val request = Request.Builder()
                .url(tikTokUrl)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val html = response.body?.string() ?: ""
                val playAddrRegex = Regex(""""playAddr":"(https?:\\u002F\\u002F[^"]+)"""")
                val match = playAddrRegex.find(html)
                if (match != null) {
                    val rawPlayUrl = match.groupValues[1]
                    return rawPlayUrl.replace("\\u002F", "/").replace("\\u0026", "&")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Tier 4 HTML parse failed: ${e.message}")
        }

        return null
    }

    private fun extractVideoId(url: String): String? {
        val pattern = Pattern.compile("/video/(\\d+)", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(url)
        if (matcher.find()) {
            return matcher.group(1)
        }
        val altPattern = Pattern.compile("/v/(\\d+)", Pattern.CASE_INSENSITIVE)
        val altMatcher = altPattern.matcher(url)
        if (altMatcher.find()) {
            return altMatcher.group(1)
        }
        return null
    }

    private fun downloadStreamToFile(
        streamUrl: String,
        outputFile: File,
        onProgress: (Float) -> Unit
    ): Boolean {
        return try {
            val request = Request.Builder()
                .url(streamUrl)
                .header("User-Agent", USER_AGENT)
                .header("Referer", "https://www.tiktok.com/")
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return false

            val body = response.body ?: return false
            val totalBytes = body.contentLength()
            val inputStream: InputStream = body.byteStream()
            val outputStream = FileOutputStream(outputFile)

            val buffer = ByteArray(16 * 1024)
            var bytesRead: Int
            var downloadedBytes = 0L

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
                downloadedBytes += bytesRead
                if (totalBytes > 0) {
                    onProgress((downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f))
                }
            }

            outputStream.flush()
            outputStream.close()
            inputStream.close()
            true
        } catch (e: Exception) {
            Log.e(TAG, "downloadStreamToFile failed", e)
            false
        }
    }

    private fun checkIfFileIsHtml(file: File): Boolean {
        return try {
            val headerBytes = ByteArray(minOf(256, file.length().toInt()))
            file.inputStream().use { it.read(headerBytes) }
            val headerStr = String(headerBytes).lowercase()
            headerStr.contains("<!doctype html") || headerStr.contains("<html") || headerStr.contains("<head")
        } catch (e: Exception) {
            false
        }
    }
}
