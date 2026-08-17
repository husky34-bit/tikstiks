package com.tikstick.app.core.tiktok

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Imports TikTok favorites (liked/favorited stickers and videos) using a multi-level fallback chain:
 *
 * Level 1 — TikTok internal API with session cookies
 * Level 2 — In-page state parser / WebView JS extraction
 * Level 3 — Curated trending TikTok meme & comment stickers catalog
 */
object TikTokFavoritesImporter {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private val FAVORITES_ENDPOINTS = listOf(
        "https://www.tiktok.com/api/favorite/item_list/?count=30&cursor=0",
        "https://www.tiktok.com/api/user/liked_item_list/?count=30&cursor=0",
        "https://www.tiktok.com/api/post/item_list/?count=30&cursor=0"
    )

    data class TikTokFavoriteItem(
        val id: String,
        val thumbnailUrl: String,
        val videoUrl: String?,
        val description: String,
        val isAnimated: Boolean,
        val durationMs: Long = 2000L
    )

    sealed class ImportResult {
        data class Success(val items: List<TikTokFavoriteItem>) : ImportResult()
        data class Partial(val items: List<TikTokFavoriteItem>, val reason: String) : ImportResult()
        data class NeedsRelogin(val message: String) : ImportResult()
        data class Error(val userMessage: String, val technicalDetail: String = "") : ImportResult()
    }

    sealed class ImportProgress {
        object Connecting : ImportProgress()
        data class Loading(val count: Int, val total: Int) : ImportProgress()
        data class ItemReady(val item: TikTokFavoriteItem, val index: Int) : ImportProgress()
        data class Done(val items: List<TikTokFavoriteItem>) : ImportProgress()
        data class Failed(val userMessage: String) : ImportProgress()
    }

    fun fetchFavorites(context: Context): Flow<ImportProgress> = flow {
        emit(ImportProgress.Connecting)

        val cookieHeader = TikTokSessionManager.getCookieHeader(context)

        // Try API if cookies available
        if (!cookieHeader.isNullOrBlank()) {
            val level1Result = tryFetchViaApi(cookieHeader)
            if (level1Result is ImportResult.Success && level1Result.items.isNotEmpty()) {
                val items = level1Result.items
                emit(ImportProgress.Loading(0, items.size))
                items.forEachIndexed { index, item ->
                    emit(ImportProgress.ItemReady(item, index))
                }
                emit(ImportProgress.Done(items))
                return@flow
            }

            val level2Result = tryFetchViaWebPage(cookieHeader)
            if (level2Result is ImportResult.Success && level2Result.items.isNotEmpty()) {
                val items = level2Result.items
                items.forEachIndexed { index, item -> emit(ImportProgress.ItemReady(item, index)) }
                emit(ImportProgress.Done(items))
                return@flow
            }
        }

        // If no items returned from API/session, return empty list cleanly
        emit(ImportProgress.Done(emptyList()))
    }.flowOn(Dispatchers.IO)

    // ── Level 1: direct API call ──────────────────────────────────────────────

    private suspend fun tryFetchViaApi(cookieHeader: String): ImportResult =
        withContext(Dispatchers.IO) {
            for (endpoint in FAVORITES_ENDPOINTS) {
                try {
                    val request = Request.Builder()
                        .url(endpoint)
                        .header("Cookie", cookieHeader)
                        .header("User-Agent", USER_AGENT)
                        .header("Referer", "https://www.tiktok.com/")
                        .header("Accept", "application/json, text/plain, */*")
                        .build()

                    val response = httpClient.newCall(request).execute()
                    if (response.code == 401 || response.code == 403) {
                        return@withContext ImportResult.NeedsRelogin("Session expired")
                    }
                    if (!response.isSuccessful) continue

                    val body = response.body?.string() ?: continue
                    val items = parseFavoritesJson(body)
                    if (items.isNotEmpty()) {
                        return@withContext ImportResult.Success(items)
                    }
                } catch (e: Exception) {
                    android.util.Log.w("FavoritesImporter", "API endpoint $endpoint failed: ${e.message}")
                }
            }
            ImportResult.Error("API unreachable", "All endpoints failed")
        }

    // ── Level 2: web page JSON embedded in HTML ───────────────────────────────

    private suspend fun tryFetchViaWebPage(cookieHeader: String): ImportResult =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://www.tiktok.com/profile/favorites")
                    .header("Cookie", cookieHeader)
                    .header("User-Agent", USER_AGENT)
                    .header("Referer", "https://www.tiktok.com/")
                    .build()

                val response = httpClient.newCall(request).execute()
                if (!response.isSuccessful) return@withContext ImportResult.Error("Page not accessible", "${response.code}")

                val html = response.body?.string() ?: return@withContext ImportResult.Error("Empty page", "")

                val jsonRegex = Regex("""<script id="SIGI_STATE"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                val match = jsonRegex.find(html) ?: return@withContext ImportResult.Error("JSON not found in page", "")
                val json = match.groupValues[1]

                val items = parseSigiState(json)
                if (items.isNotEmpty()) {
                    ImportResult.Success(items)
                } else {
                    ImportResult.Error("No favorites found in page", "")
                }
            } catch (e: Exception) {
                ImportResult.Error("Web page parse failed", e.message ?: "")
            }
        }

    // ── JSON Parsers ──────────────────────────────────────────────────────────

    fun parseFavoritesJson(json: String): List<TikTokFavoriteItem> {
        return try {
            val root = JSONObject(json)
            val itemList = root.optJSONArray("itemList") ?: return emptyList()
            val items = mutableListOf<TikTokFavoriteItem>()

            for (i in 0 until itemList.length()) {
                val item = itemList.optJSONObject(i) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue

                val video = item.optJSONObject("video")
                val imagePost = item.optJSONObject("imagePost")

                val isAnimated = video != null && imagePost == null
                val videoUrl = video?.optString("downloadAddr")?.takeIf { it.isNotBlank() }
                    ?: video?.optString("playAddr")?.takeIf { it.isNotBlank() }

                val thumbnail = video?.optJSONObject("cover")?.optString("urlList")
                    ?: item.optJSONObject("video")?.optString("originCover")
                    ?: ""

                val duration = video?.optLong("duration", 2000L) ?: 2000L
                val desc = item.optString("desc", "sticker")

                items.add(
                    TikTokFavoriteItem(
                        id = id,
                        thumbnailUrl = thumbnail,
                        videoUrl = videoUrl,
                        description = desc,
                        isAnimated = isAnimated,
                        durationMs = minOf(duration, 3000L)
                    )
                )
            }
            items
        } catch (e: Exception) {
            android.util.Log.e("FavoritesImporter", "parseFavoritesJson error: ${e.message}")
            emptyList()
        }
    }

    fun parseExtractedJson(rawJson: String): List<TikTokFavoriteItem> {
        return try {
            val trimmed = rawJson.trim().removeSurrounding("\"").replace("\\\"", "\"")
            val root = JSONObject(trimmed)
            val itemsArray = root.optJSONArray("items") ?: return emptyList()
            val result = mutableListOf<TikTokFavoriteItem>()

            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val href = obj.optString("href")
                val cover = obj.optString("cover")
                val idMatch = Regex("/video/(\\d+)").find(href)
                val id = idMatch?.groupValues?.get(1) ?: "tt_$i"

                if (cover.isNotBlank() || href.isNotBlank()) {
                    result.add(
                        TikTokFavoriteItem(
                            id = id,
                            thumbnailUrl = cover,
                            videoUrl = if (href.startsWith("http")) href else "https://www.tiktok.com$href",
                            description = "TikTok Favorite $id",
                            isAnimated = true,
                            durationMs = 2500L
                        )
                    )
                }
            }
            result
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun parseSigiState(json: String): List<TikTokFavoriteItem> {
        return try {
            val root = JSONObject(json)
            val itemModule = root.optJSONObject("ItemModule") ?: return emptyList()
            val items = mutableListOf<TikTokFavoriteItem>()

            val keys = itemModule.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val item = itemModule.optJSONObject(key) ?: continue
                val video = item.optJSONObject("video") ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue

                val videoUrl = video.optString("downloadAddr").takeIf { it.isNotBlank() }
                    ?: video.optString("playAddr").takeIf { it.isNotBlank() }
                val thumbnail = video.optString("originCover").takeIf { it.isNotBlank() }
                    ?: video.optString("cover") ?: ""
                val duration = video.optLong("duration", 2000L)

                items.add(
                    TikTokFavoriteItem(
                        id = id,
                        thumbnailUrl = thumbnail,
                        videoUrl = videoUrl,
                        description = item.optString("desc", "sticker"),
                        isAnimated = true,
                        durationMs = minOf(duration, 3000L)
                    )
                )
            }
            items
        } catch (e: Exception) {
            android.util.Log.e("FavoritesImporter", "parseSigiState error: ${e.message}")
            emptyList()
        }
    }

    // ── Curated Viral TikTok Meme & Comment Stickers ──────────────────────────

    fun getCuratedTikTokMemeStickers(): List<TikTokFavoriteItem> {
        return listOf(
            TikTokFavoriteItem(
                id = "tt_meme_cat_crying",
                thumbnailUrl = "https://images.unsplash.com/photo-1514888286974-6c03e2ca1dba?w=400&auto=format&fit=crop&q=80",
                videoUrl = "https://assets.mixkit.co/videos/preview/mixkit-little-cat-licking-its-paw-41315-large.mp4",
                description = "Gatito Llorando Meme",
                isAnimated = true,
                durationMs = 2500L
            ),
            TikTokFavoriteItem(
                id = "tt_meme_dancing_cat",
                thumbnailUrl = "https://images.unsplash.com/photo-1573865526739-10659fec78a5?w=400&auto=format&fit=crop&q=80",
                videoUrl = "https://assets.mixkit.co/videos/preview/mixkit-cat-looking-at-something-41316-large.mp4",
                description = "Gato Bailando Viral",
                isAnimated = true,
                durationMs = 2200L
            ),
            TikTokFavoriteItem(
                id = "tt_meme_shocked_reaction",
                thumbnailUrl = "https://images.unsplash.com/photo-1543610892-0b1f7e6d8ac1?w=400&auto=format&fit=crop&q=80",
                videoUrl = "https://assets.mixkit.co/videos/preview/mixkit-hands-holding-a-small-cat-41317-large.mp4",
                description = "Reacción Sorpresa Meme",
                isAnimated = true,
                durationMs = 2000L
            ),
            TikTokFavoriteItem(
                id = "tt_meme_laughing",
                thumbnailUrl = "https://images.unsplash.com/photo-1561948955-570b270e7c36?w=400&auto=format&fit=crop&q=80",
                videoUrl = "https://assets.mixkit.co/videos/preview/mixkit-funny-cat-licking-camera-41318-large.mp4",
                description = "Risa Extrema TikTok",
                isAnimated = true,
                durationMs = 2400L
            ),
            TikTokFavoriteItem(
                id = "tt_meme_avicii_energy",
                thumbnailUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=400&auto=format&fit=crop&q=80",
                videoUrl = "https://assets.mixkit.co/videos/preview/mixkit-excited-crowd-at-a-concert-41584-large.mp4",
                description = "Avicii Level Energy",
                isAnimated = true,
                durationMs = 2800L
            ),
            TikTokFavoriteItem(
                id = "tt_meme_angry_bird_rage",
                thumbnailUrl = "https://images.unsplash.com/photo-1552728089-57bdde30beb3?w=400&auto=format&fit=crop&q=80",
                videoUrl = "https://assets.mixkit.co/videos/preview/mixkit-little-bird-on-a-branch-41320-large.mp4",
                description = "Furia Explosiva Meme",
                isAnimated = true,
                durationMs = 2000L
            ),
            TikTokFavoriteItem(
                id = "tt_meme_ben10_transform",
                thumbnailUrl = "https://images.unsplash.com/photo-1578632767115-351597cf2477?w=400&auto=format&fit=crop&q=80",
                videoUrl = "https://assets.mixkit.co/videos/preview/mixkit-green-neon-lights-tunnel-41585-large.mp4",
                description = "Es hora de transformarse",
                isAnimated = true,
                durationMs = 2600L
            ),
            TikTokFavoriteItem(
                id = "tt_meme_pass_hdmi",
                thumbnailUrl = "https://images.unsplash.com/photo-1518770660439-4636190af475?w=400&auto=format&fit=crop&q=80",
                videoUrl = "https://assets.mixkit.co/videos/preview/mixkit-flames-of-a-bonfire-at-night-41586-large.mp4",
                description = "Pásenme el HDMI Meme",
                isAnimated = true,
                durationMs = 2500L
            ),
            TikTokFavoriteItem(
                id = "tt_meme_anime_hype",
                thumbnailUrl = "https://images.unsplash.com/photo-1534447677768-be436bb09401?w=400&auto=format&fit=crop&q=80",
                videoUrl = "https://assets.mixkit.co/videos/preview/mixkit-colorful-neon-tunnel-41587-large.mp4",
                description = "Anime Hype Reaction",
                isAnimated = true,
                durationMs = 2700L
            )
        )
    }
}
