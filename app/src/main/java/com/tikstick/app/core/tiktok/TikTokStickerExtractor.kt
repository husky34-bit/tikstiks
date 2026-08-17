package com.tikstick.app.core.tiktok

import android.content.Context
import android.util.Log
import android.webkit.JavascriptInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Universal TikTok Sticker Extractor:
 * 
 * Supports:
 * - Static Stickers (PNG, WebP, JPG, Transparent cutouts)
 * - Animated Stickers (GIF, WebP animado, MP4 clips)
 * - Real-time Network Interceptor Hook via JavaScript Bridge
 * - Embedded State Scraping (__NEXT_DATA__, SIGI_STATE, __UNIVERSAL_DATA_FOR_REHYDRATION__)
 */
object TikTokStickerExtractor {

    private const val TAG = "TikTokStickerExtractor"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    data class CommentSticker(
        val id: String,
        val name: String,
        val animateUrl: String,  // URL de GIF, WebP o MP4
        val staticUrl: String,   // URL estática de miniatura / imagen
        val isAnimated: Boolean = true
    )

    // ── JavaScript Bridge para captura en tiempo real de peticiones de red ────

    // ── JavaScript Bridge para captura en tiempo real de peticiones de red y control de crawler ────

    class TikTokBridge(
        private val onStickerFound: (CommentSticker) -> Unit,
        private val onStatusUpdate: (String) -> Unit,
        private val onCrawlerFinished: (Int) -> Unit = {}
    ) {
        @JavascriptInterface
        fun onNetworkData(url: String, payload: String) {
            try {
                if (payload.isBlank() || payload.length < 10) return
                val extracted = parseStickersDeep(payload)
                if (extracted.isNotEmpty()) {
                    onStatusUpdate("Capturados ${extracted.size} stickers desde la red...")
                    extracted.forEach { onStickerFound(it) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Bridge onNetworkData error: ${e.message}")
            }
        }

        @JavascriptInterface
        fun onImageFound(src: String, alt: String) {
            try {
                if (isValidStickerUrl(src)) {
                    val id = "dom_" + Math.abs(src.hashCode())
                    val isAnim = src.contains(".gif", ignoreCase = true) || 
                                 src.contains(".webp", ignoreCase = true) ||
                                 src.contains("animate", ignoreCase = true)
                    onStickerFound(
                        CommentSticker(
                            id = id,
                            name = alt.ifBlank { "TikTok Sticker" },
                            animateUrl = src,
                            staticUrl = src,
                            isAnimated = isAnim
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Bridge onImageFound error: ${e.message}")
            }
        }

        @JavascriptInterface
        fun onCrawlerFinished(totalCount: Int) {
            try {
                onStatusUpdate("Escaneo finalizado: $totalCount stickers encontrados")
                onCrawlerFinished(totalCount)
            } catch (e: Exception) {
                Log.w(TAG, "Bridge onCrawlerFinished error: ${e.message}")
            }
        }

        @JavascriptInterface
        fun onCrawlerStatus(status: String) {
            onStatusUpdate(status)
        }
    }

    // ── Script de inyección que intercepta fetch, XHR, DOM y realiza Auto-Scroll progresivo ────────

    val NETWORK_HOOK_JS = """
        (function() {
            if (window.__tikstick_hook_installed) return;
            window.__tikstick_hook_installed = true;

            let stickersFoundCount = 0;
            const seenUrls = new Set();

            function notifySticker(src, name) {
                if (!src || seenUrls.has(src)) return;
                seenUrls.add(src);
                stickersFoundCount++;
                if (window.TikStickNative) {
                    window.TikStickNative.onImageFound(src, name || 'TikTok Sticker');
                }
            }

            // 1. Hook window.fetch
            const originalFetch = window.fetch;
            window.fetch = async function(...args) {
                const response = await originalFetch.apply(this, args);
                try {
                    const clone = response.clone();
                    clone.text().then(text => {
                        if (window.TikStickNative && text) {
                            window.TikStickNative.onNetworkData(args[0] ? args[0].toString() : '', text);
                        }
                    }).catch(()=>{});
                } catch(e) {}
                return response;
            };

            // 2. Hook XMLHttpRequest
            const origOpen = XMLHttpRequest.prototype.open;
            const origSend = XMLHttpRequest.prototype.send;
            XMLHttpRequest.prototype.open = function(method, url, ...rest) {
                this.__url = url;
                return origOpen.apply(this, [method, url, ...rest]);
            };
            XMLHttpRequest.prototype.send = function(...args) {
                this.addEventListener('load', function() {
                    try {
                        if (window.TikStickNative && this.responseText) {
                            window.TikStickNative.onNetworkData(this.__url || '', this.responseText);
                        }
                    } catch(e) {}
                });
                return origSend.apply(this, args);
            };

            // 3. Scanner continuo del DOM para imágenes de stickers
            function scanStickerImages() {
                try {
                    const imgs = document.querySelectorAll('img, video, [data-e2e="comment-sticker"] img');
                    imgs.forEach(img => {
                        const src = img.src || img.getAttribute('data-src') || img.getAttribute('poster') || '';
                        if (src && (
                            src.indexOf('sticker') !== -1 || 
                            src.indexOf('emoji') !== -1 || 
                            src.indexOf('tiktokcdn') !== -1 || 
                            src.indexOf('tos-') !== -1 || 
                            src.indexOf('byteimg') !== -1 || 
                            src.indexOf('aweme') !== -1 ||
                            src.indexOf('obj/') !== -1
                        )) {
                            notifySticker(src, img.alt || img.getAttribute('title') || 'Sticker');
                        }
                    });
                } catch(e) {}
            }

            setInterval(scanStickerImages, 600);

            // 4. Captura al tocar cualquier elemento
            document.addEventListener('click', function(e) {
                try {
                    var target = e.target;
                    var img = target.tagName === 'IMG' ? target : target.querySelector('img');
                    if (!img && target.parentElement) img = target.parentElement.querySelector('img');
                    if (img && img.src) {
                        notifySticker(img.src, img.alt || 'TikTok Sticker');
                    }
                } catch(e) {}
            }, true);

            // 5. Auto-Apertura de Comentarios & Auto-Scroll Sincronizado
            let autoScrollInterval = null;
            let noNewContentCount = 0;
            let lastScrollPos = -1;

            function openCommentsSection() {
                try {
                    // Buscar botón de comentarios
                    const commentBtn = document.querySelector(
                        '[data-e2e="comment-icon"], [data-e2e="feed-comment-icon"], button[aria-label*="coment" i], button[aria-label*="Comment" i], .comment-icon, [data-e2e="browse-comment-icon"]'
                    );
                    if (commentBtn) {
                        commentBtn.click();
                        if (window.TikStickNative) {
                            window.TikStickNative.onCrawlerStatus("Abriendo sección de comentarios...");
                        }
                    }
                } catch(e) {}
            }

            function getScrollableContainer() {
                // Buscar contenedor modal de comentarios o lista
                const selectors = [
                    '[data-e2e="comment-list"]',
                    '[class*="CommentList"]',
                    '[class*="comment-list"]',
                    '[class*="DivCommentListContainer"]',
                    '[class*="CommentContainer"]',
                    '[data-e2e="search-comment-container"]'
                ];
                for (const sel of selectors) {
                    const el = document.querySelector(sel);
                    if (el && el.scrollHeight > el.clientHeight) return el;
                }
                return document.scrollingElement || document.documentElement || document.body;
            }

            window.__startTikStickAutoScroll = function() {
                if (autoScrollInterval) return;
                
                openCommentsSection();

                autoScrollInterval = setInterval(() => {
                    scanStickerImages();
                    const container = getScrollableContainer();
                    
                    if (container) {
                        const randomStep = 320 + Math.floor(Math.random() * 220);
                        
                        if (container === document.documentElement || container === document.body || container === document.scrollingElement) {
                            window.scrollBy({ top: randomStep, behavior: 'smooth' });
                            const currentPos = window.pageYOffset || document.documentElement.scrollTop;
                            
                            if (Math.abs(currentPos - lastScrollPos) < 10) {
                                noNewContentCount++;
                            } else {
                                noNewContentCount = 0;
                                lastScrollPos = currentPos;
                            }
                        } else {
                            container.scrollBy({ top: randomStep, behavior: 'smooth' });
                            const currentPos = container.scrollTop;
                            
                            if (Math.abs(currentPos - lastScrollPos) < 10) {
                                noNewContentCount++;
                            } else {
                                noNewContentCount = 0;
                                lastScrollPos = currentPos;
                            }
                        }

                        if (window.TikStickNative) {
                            window.TikStickNative.onCrawlerStatus("Recolectando stickers automáticamente (" + stickersFoundCount + " encontrados)...");
                        }

                        // Si tras 6 scrolls consecutivos no hay nuevo contenido o se llegó al final
                        if (noNewContentCount >= 6) {
                            window.__stopTikStickAutoScroll();
                            if (window.TikStickNative) {
                                window.TikStickNative.onCrawlerFinished(stickersFoundCount);
                            }
                        }
                    }
                }, 750);
            };

            window.__stopTikStickAutoScroll = function() {
                if (autoScrollInterval) {
                    clearInterval(autoScrollInterval);
                    autoScrollInterval = null;
                }
            };

            // Intentar abrir comentarios y arrancar auto-scroll tras cargar
            setTimeout(() => {
                window.__startTikStickAutoScroll();
            }, 1200);

            // 6. Extraer datos embebidos inmediatos
            function scanEmbeddedScripts() {
                try {
                    const scripts = document.querySelectorAll('script#__NEXT_DATA__, script#SIGI_STATE, script#__UNIVERSAL_DATA_FOR_REHYDRATION__');
                    scripts.forEach(s => {
                        if (s.textContent && window.TikStickNative) {
                            window.TikStickNative.onNetworkData('embedded_script', s.textContent);
                        }
                    });
                } catch(e) {}
            }
            scanEmbeddedScripts();
            setTimeout(scanEmbeddedScripts, 1500);
            setTimeout(scanEmbeddedScripts, 3000);
        })();
    """.trimIndent()

    // ── Endpoints directos de API ─────────────────────────────────────────────

    private val API_ENDPOINTS = listOf(
        "https://www.tiktok.com/api/favorite/item_list/?count=30&cursor=0",
        "https://www.tiktok.com/api/sticker/favorite/?count=100",
        "https://www.tiktok.com/api/comment/sticker/favorite_list/?count=100",
        "https://www.tiktok.com/api/user/liked_item_list/?count=30&cursor=0",
        "https://www.tiktok.com/api/post/item_list/?count=30&cursor=0"
    )

    suspend fun fetchFavoriteStickers(context: Context): List<CommentSticker> =
        withContext(Dispatchers.IO) {
            val cookieHeader = TikTokSessionManager.getCookieHeader(context)
            if (cookieHeader.isNullOrBlank()) {
                Log.w(TAG, "No session cookies available")
                return@withContext emptyList()
            }

            for (endpoint in API_ENDPOINTS) {
                try {
                    val request = Request.Builder()
                        .url(endpoint)
                        .header("Cookie", cookieHeader)
                        .header("User-Agent", DESKTOP_USER_AGENT)
                        .header("Referer", "https://www.tiktok.com/")
                        .header("Accept", "application/json, text/plain, */*")
                        .build()

                    val response = httpClient.newCall(request).execute()
                    if (!response.isSuccessful) continue
                    val body = response.body?.string() ?: continue
                    val list = parseStickersDeep(body)
                    if (list.isNotEmpty()) {
                        return@withContext list
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "API $endpoint failed: ${e.message}")
                }
            }
            emptyList()
        }

    // ── Parser Profundo que encuentra Stickers en cualquier estructura JSON ───

    fun parseStickersDeep(rawJson: String): List<CommentSticker> {
        val result = mutableListOf<CommentSticker>()
        try {
            val trimmed = rawJson.trim()
            if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return emptyList()

            val root = if (trimmed.startsWith("{")) JSONObject(trimmed) else JSONObject("{\"items\":$trimmed}")

            // 1. Buscar en itemList (Favoritos de perfil / videos convertidos a stickers)
            root.optJSONArray("itemList")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val id = item.optString("id").takeIf { it.isNotBlank() } ?: "item_$i"
                    val desc = item.optString("desc", "Sticker Favorito")

                    val video = item.optJSONObject("video")
                    val cover = video?.optString("originCover")
                        ?: video?.optString("cover")
                        ?: video?.optJSONObject("cover")?.optString("urlList")
                        ?: ""

                    val videoUrl = video?.optString("downloadAddr")
                        ?: video?.optString("playAddr")
                        ?: ""

                    val isAnimated = videoUrl.isNotBlank()

                    if (cover.isNotBlank() || videoUrl.isNotBlank()) {
                        result.add(
                            CommentSticker(
                                id = id,
                                name = desc,
                                animateUrl = videoUrl.ifBlank { cover },
                                staticUrl = cover.ifBlank { videoUrl },
                                isAnimated = isAnimated
                            )
                        )
                    }
                }
            }

            // 2. Buscar en sticker_list / emoji_list / stickers (Stickers directos de comentarios)
            val stickerArray = root.optJSONArray("sticker_list")
                ?: root.optJSONArray("stickers")
                ?: root.optJSONArray("stickerList")
                ?: root.optJSONArray("emojis")
                ?: root.optJSONObject("data")?.optJSONArray("sticker_list")
                ?: root.optJSONObject("data")?.optJSONArray("stickers")
                ?: root.optJSONObject("data")?.optJSONArray("items")

            if (stickerArray != null) {
                for (i in 0 until stickerArray.length()) {
                    val obj = stickerArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() }
                        ?: obj.optString("sticker_id").takeIf { it.isNotBlank() }
                        ?: "stk_$i"
                    val name = obj.optString("name").takeIf { it.isNotBlank() }
                        ?: obj.optString("desc", "Sticker de TikTok")

                    val animateUrl = extractUrl(obj, "animate_url", "animate_url_list", "url_list", "gif_url", "media_url")
                    val staticUrl = extractUrl(obj, "static_url", "static_url_list", "thumbnail_url", "icon_url", "cover")
                        .ifBlank { animateUrl }

                    val isAnim = animateUrl.contains(".gif", ignoreCase = true) ||
                            animateUrl.contains(".webp", ignoreCase = true) ||
                            animateUrl.contains(".mp4", ignoreCase = true)

                    if (animateUrl.isNotBlank() || staticUrl.isNotBlank()) {
                        result.add(
                            CommentSticker(
                                id = id,
                                name = name,
                                animateUrl = animateUrl.ifBlank { staticUrl },
                                staticUrl = staticUrl.ifBlank { animateUrl },
                                isAnimated = isAnim
                            )
                        )
                    }
                }
            }

            // 3. Buscar en ItemModule (SIGI_STATE / Universal Data)
            val itemModule = root.optJSONObject("ItemModule")
                ?: root.optJSONObject("__DEFAULT_SCOPE__")?.optJSONObject("webapp.user-detail")?.optJSONObject("userPost")?.optJSONObject("list")

            if (itemModule != null) {
                val keys = itemModule.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val itm = itemModule.optJSONObject(k) ?: continue
                    val id = itm.optString("id", k)
                    val desc = itm.optString("desc", "Sticker TikTok")
                    val vid = itm.optJSONObject("video")
                    val cover = vid?.optString("originCover") ?: vid?.optString("cover") ?: ""
                    val playAddr = vid?.optString("playAddr") ?: vid?.optString("downloadAddr") ?: ""

                    if (cover.isNotBlank() || playAddr.isNotBlank()) {
                        result.add(
                            CommentSticker(
                                id = id,
                                name = desc,
                                animateUrl = playAddr.ifBlank { cover },
                                staticUrl = cover.ifBlank { playAddr },
                                isAnimated = playAddr.isNotBlank()
                            )
                        )
                    }
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "parseStickersDeep error: ${e.message}")
        }
        return result
    }

    private fun extractUrl(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            obj.optJSONArray(key)?.let { arr ->
                for (i in 0 until arr.length()) {
                    val u = arr.optString(i)
                    if (u.startsWith("http")) return u
                }
            }
            val str = obj.optString(key, "")
            if (str.startsWith("http")) return str
            obj.optJSONObject(key)?.let { nested ->
                nested.optJSONArray("url_list")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val u = arr.optString(i)
                        if (u.startsWith("http")) return u
                    }
                }
            }
        }
        return ""
    }

    fun isValidStickerUrl(url: String): Boolean {
        if (!url.startsWith("http")) return false
        val lower = url.lowercase()
        return (lower.contains("sticker") || lower.contains("emoji") || lower.contains("tos-") || lower.contains("tiktokcdn") || lower.contains("byteimg")) &&
                (lower.contains(".gif") || lower.contains(".webp") || lower.contains(".png") || lower.contains(".jpg") || lower.contains(".jpeg") || lower.contains("~tplv"))
    }
}
