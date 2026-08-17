package com.tikstick.app.core.tiktok

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.NotificationCompat
import com.tikstick.app.MainActivity
import com.tikstick.app.core.tiktok.TikTokStickerExtractor.CommentSticker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Foreground service and WebViewHolder singleton for hidden automated TikTok synchronization.
 *
 * Key features:
 * - Hidden WebView rendering in active viewport (avoids TikTok zero-viewport throttle).
 * - Bridge registered under generic "android" name for stealth.
 * - Auto-scroll and network hooks running in background.
 * - Seamless foreground notifications with live sticker count.
 */
class AutoSyncService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    companion object {
        const val CHANNEL_ID = "tikstick_sync_channel"
        const val NOTIFICATION_ID = 8841

        const val ACTION_START_SYNC = "com.tikstick.app.START_SYNC"
        const val ACTION_STOP_SYNC = "com.tikstick.app.STOP_SYNC"
        const val EXTRA_URL = "extra_target_url"
        const val EXTRA_MODE = "extra_sync_mode" // "favorites" | "comments" | "feed"

        sealed class SyncState {
            object Idle : SyncState()
            data class Connecting(val targetUrl: String) : SyncState()
            object LoginRequired : SyncState()
            data class Crawling(
                val count: Int,
                val statusText: String,
                val isLiveVisible: Boolean = false
            ) : SyncState()
            data class Done(val stickers: List<CommentSticker>) : SyncState()
            data class Error(val message: String) : SyncState()
        }

        private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
        val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

        private val _capturedStickers = MutableStateFlow<List<CommentSticker>>(emptyList())
        val capturedStickers: StateFlow<List<CommentSticker>> = _capturedStickers.asStateFlow()

        fun startSync(context: Context, targetUrl: String? = null, mode: String = "favorites") {
            val intent = Intent(context, AutoSyncService::class.java).apply {
                action = ACTION_START_SYNC
                putExtra(EXTRA_URL, targetUrl)
                putExtra(EXTRA_MODE, mode)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopSync(context: Context) {
            val intent = Intent(context, AutoSyncService::class.java).apply {
                action = ACTION_STOP_SYNC
            }
            context.startService(intent)
        }

        fun clearCapturedStickers() {
            _capturedStickers.value = emptyList()
            _syncState.value = SyncState.Idle
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_SYNC -> {
                val targetUrl = intent.getStringExtra(EXTRA_URL)
                val mode = intent.getStringExtra(EXTRA_MODE) ?: "favorites"
                startForeground(NOTIFICATION_ID, buildNotification("Iniciando sincronización...", 0))
                initiateSyncProcess(targetUrl, mode)
            }
            ACTION_STOP_SYNC -> {
                WebViewHolder.stopAutoScroll()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun initiateSyncProcess(targetUrl: String?, mode: String) {
        _syncState.value = SyncState.Connecting(targetUrl ?: "TikTok")
        _capturedStickers.value = emptyList()

        val context = applicationContext
        val hasSession = TikTokSessionManager.isSessionActive(context)

        val destinationUrl = when {
            !targetUrl.isNullOrBlank() -> targetUrl
            hasSession -> "https://www.tiktok.com/foryou"
            else -> "https://www.tiktok.com/login"
        }

        WebViewHolder.setup(
            context = context,
            onStickerDiscovered = { sticker ->
                serviceScope.launch {
                    val currentList = _capturedStickers.value.toMutableList()
                    if (currentList.none { it.id == sticker.id || (it.animateUrl == sticker.animateUrl && it.animateUrl.isNotBlank()) }) {
                        currentList.add(sticker)
                        _capturedStickers.value = currentList

                        val state = _syncState.value
                        val isLive = if (state is SyncState.Crawling) state.isLiveVisible else false
                        _syncState.value = SyncState.Crawling(
                            count = currentList.size,
                            statusText = "Capturando stickers (${currentList.size} listos)...",
                            isLiveVisible = isLive
                        )

                        updateNotification("Extrayendo stickers...", currentList.size)
                    }
                }
            },
            onStatusUpdated = { status ->
                serviceScope.launch {
                    val count = _capturedStickers.value.size
                    val isLive = (_syncState.value as? SyncState.Crawling)?.isLiveVisible ?: false
                    _syncState.value = SyncState.Crawling(count, status, isLive)
                }
            },
            onSyncFinished = { totalCount ->
                serviceScope.launch {
                    _syncState.value = SyncState.Done(_capturedStickers.value)
                    updateNotification("¡Sincronización completada! 🎉", totalCount, isFinished = true)
                }
            },
            onLoginNeeded = {
                serviceScope.launch {
                    _syncState.value = SyncState.LoginRequired
                }
            }
        )

        WebViewHolder.loadUrl(destinationUrl)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sincronización TikStick",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Progreso de extracción automática de stickers"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String, count: Int, isFinished: Boolean = false): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isFinished) "✓ $count Stickers Listos en TikStick" else "⚡ Sincronizando con TikTok"
        val content = if (isFinished) "Toca para revisar y exportar a WhatsApp" else "$text ($count encontrados)"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentIntent(pendingIntent)
            .setOngoing(!isFinished)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification(text: String, count: Int, isFinished: Boolean = false) {
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(text, count, isFinished))
    }
}

/**
 * Singleton WebViewHolder: Keeps a persistent WebView instance alive across rotations and backgrounds.
 */
object WebViewHolder {

    @SuppressLint("StaticFieldLeak")
    private var webView: WebView? = null

    fun getOrCreate(context: Context): WebView {
        if (webView == null) {
            webView = createWebView(context.applicationContext)
        }
        return webView!!
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun setup(
        context: Context,
        onStickerDiscovered: (CommentSticker) -> Unit,
        onStatusUpdated: (String) -> Unit,
        onSyncFinished: (Int) -> Unit,
        onLoginNeeded: () -> Unit
    ) {
        val view = getOrCreate(context)

        // Generic "android" bridge name as proposed to avoid detection
        view.addJavascriptInterface(
            object {
                @JavascriptInterface
                fun onNetworkData(url: String, payload: String) {
                    val extracted = TikTokStickerExtractor.parseStickersDeep(payload)
                    extracted.forEach { onStickerDiscovered(it) }
                }

                @JavascriptInterface
                fun onImageFound(src: String, alt: String) {
                    if (TikTokStickerExtractor.isValidStickerUrl(src)) {
                        val id = "auto_" + Math.abs(src.hashCode())
                        val isAnim = src.contains(".gif", ignoreCase = true) || src.contains(".webp", ignoreCase = true)
                        onStickerDiscovered(
                            CommentSticker(
                                id = id,
                                name = alt.ifBlank { "TikTok Sticker" },
                                animateUrl = src,
                                staticUrl = src,
                                isAnimated = isAnim
                            )
                        )
                    }
                }

                @JavascriptInterface
                fun onCrawlerStatus(status: String) {
                    onStatusUpdated(status)
                }

                @JavascriptInterface
                fun onCrawlerFinished(total: Int) {
                    onSyncFinished(total)
                }
            },
            "android"
        )

        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (url.startsWith("intent://") || url.startsWith("tiktok://") || url.startsWith("snssdk")) {
                    return true
                }
                return false
            }

            override fun onPageFinished(v: WebView, url: String) {
                val cookies = CookieManager.getInstance().getCookie("https://www.tiktok.com")
                if (cookies != null && (cookies.contains("sessionid") || cookies.contains("tt-target-idc"))) {
                    TikTokSessionManager.saveSessionFromWebView(context, v)
                } else if (url.contains("login") || url.contains("signup")) {
                    onLoginNeeded()
                }

                // Inject auto-crawler JS
                v.evaluateJavascript(TikTokStickerExtractor.NETWORK_HOOK_JS, null)
            }
        }
    }

    fun loadUrl(url: String) {
        webView?.loadUrl(url)
    }

    fun startAutoScroll() {
        webView?.evaluateJavascript("if (window.__startTikStickAutoScroll) window.__startTikStickAutoScroll();", null)
    }

    fun stopAutoScroll() {
        webView?.evaluateJavascript("if (window.__stopTikStickAutoScroll) window.__stopTikStickAutoScroll();", null)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(context: Context): WebView {
        return WebView(context).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportMultipleWindows(false)
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                userAgentString = TikTokStickerExtractor.MOBILE_USER_AGENT
            }

            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            TikTokSessionManager.restoreSessionToWebView(context)

            webChromeClient = WebChromeClient()
        }
    }
}
