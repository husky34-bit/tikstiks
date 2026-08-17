package com.tikstick.app.ui.favorites

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Message
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.tikstick.app.core.tiktok.TikTokSessionManager
import com.tikstick.app.ui.components.CyberBubbleBackground
import com.tikstick.app.ui.components.TikStickTopBar
import com.tikstick.app.ui.theme.CyberBlack
import com.tikstick.app.ui.theme.CyberCardBorder
import com.tikstick.app.ui.theme.CyberDarkBg
import com.tikstick.app.ui.theme.CyberGreen
import com.tikstick.app.ui.theme.CyberSurface
import com.tikstick.app.ui.theme.CyberSurfaceVariant
import com.tikstick.app.ui.theme.FruitKiwi
import com.tikstick.app.ui.theme.FruitLime
import com.tikstick.app.ui.theme.FruitMint
import com.tikstick.app.ui.theme.TextMutedCyber
import com.tikstick.app.ui.theme.TextPrimaryCyber
import com.tikstick.app.ui.theme.TextSecondaryCyber
import kotlinx.coroutines.delay

private const val TIKTOK_LOGIN_URL = "https://www.tiktok.com/login"

@Composable
fun ConnectTikTokScreen(
    onNavigateBack: () -> Unit,
    onSessionEstablished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showWebView by remember { mutableStateOf(false) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    // Intercept system back button to go back within WebView history
    BackHandler(enabled = showWebView) {
        if (webViewInstance?.canGoBack() == true) {
            webViewInstance?.goBack()
        } else {
            showWebView = false
        }
    }

    // If session already active, skip straight to grid
    LaunchedEffect(Unit) {
        if (TikTokSessionManager.isSessionActive(context)) {
            onSessionEstablished()
        }
    }

    Scaffold(
        topBar = {
            TikStickTopBar(
                title = if (showWebView) "Conectar TikTok" else "Importar de TikTok",
                canNavigateBack = true,
                onNavigateBack = {
                    if (showWebView) {
                        if (webViewInstance?.canGoBack() == true) {
                            webViewInstance?.goBack()
                        } else {
                            showWebView = false
                        }
                    } else {
                        onNavigateBack()
                    }
                }
            )
        },
        containerColor = CyberDarkBg
    ) { padding ->
        CyberBubbleBackground(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (showWebView) {
                TikTokLoginWebViewContainer(
                    onWebViewReady = { webViewInstance = it },
                    onLoginSuccess = {
                        onSessionEstablished()
                    },
                    onCancel = {
                        showWebView = false
                    }
                )
            } else {
                WelcomeContent(
                    onConnectClick = { showWebView = true }
                )
            }
        }
    }
}

@Composable
private fun WelcomeContent(
    modifier: Modifier = Modifier,
    onConnectClick: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "scale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Futuristic Glowing Orb
        Box(
            modifier = Modifier
                .size(130.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            CyberGreen.copy(alpha = 0.35f),
                            FruitLime.copy(alpha = 0.18f),
                            Color.Transparent
                        )
                    )
                )
                .border(2.dp, CyberGreen.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "⚡", fontSize = 54.sp)
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "Tus Stickers de TikTok,\nDirecto a WhatsApp",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 32.sp
            ),
            color = TextPrimaryCyber,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Inicia sesión una sola vez. TikStick sincronizará tus videos favoritos y los transformará en stickers animados ultra fluidos para WhatsApp y WhatsApp Business.",
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
            color = TextSecondaryCyber,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Futuristic Security Shield Note
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, CyberCardBorder, RoundedCornerShape(16.dp)),
            color = CyberSurface.copy(alpha = 0.85f),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = CyberGreen,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Tus credenciales nunca salen de tu teléfono. Sesión cifrada localmente con Keystore.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryCyber
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onConnectClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CyberGreen,
                contentColor = CyberBlack
            )
        ) {
            Text(
                text = "⚡ Conectar mi TikTok",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun TikTokLoginWebViewContainer(
    onWebViewReady: (WebView) -> Unit = {},
    onLoginSuccess: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isCheckingSession by remember { mutableStateOf(false) }

    // Active session polling loop: every 1.2s checks if session cookies appeared
    LaunchedEffect(Unit) {
        while (true) {
            delay(1200)
            val cookies = CookieManager.getInstance().getCookie("https://www.tiktok.com")
            if (TikTokSessionManager.hasValidLoginCookies(cookies)) {
                TikTokSessionManager.saveSessionFromWebView(context, webViewInstance)
                Toast.makeText(context, "¡Sesión de TikTok conectada! 🎉", Toast.LENGTH_SHORT).show()
                onLoginSuccess()
                break
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewInstance = this
                    onWebViewReady(this)

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        // CRITICAL: setSupportMultipleWindows must be false so OAuth (Google/FB/Apple) loads in the same WebView
                        setSupportMultipleWindows(false)
                        javaScriptCanOpenWindowsAutomatically = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        allowFileAccess = true
                        allowContentAccess = true
                        // Clean mobile user agent that allows Google OAuth without blocking
                        userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                    }

                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            if (newProgress >= 90) {
                                isLoading = false
                            }
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            val targetUrl = request.url.toString()

                            // Check cookies on every navigation
                            val cookies = CookieManager.getInstance().getCookie("https://www.tiktok.com")
                            if (TikTokSessionManager.hasValidLoginCookies(cookies)) {
                                TikTokSessionManager.saveSessionFromWebView(context, view)
                                onLoginSuccess()
                                return true
                            }

                            // Handle custom scheme intents safely (e.g. intent://, tiktok://, etc.)
                            if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) {
                                try {
                                    val intent = Intent.parseUri(targetUrl, Intent.URI_INTENT_SCHEME)
                                    if (intent != null) {
                                        ctx.startActivity(intent)
                                        return true
                                    }
                                } catch (e: Exception) {
                                    // Custom app not installed or invalid intent; ignore safely
                                    return true
                                }
                            }

                            return false
                        }

                        override fun onPageFinished(view: WebView, url: String) {
                            isLoading = false
                            CookieManager.getInstance().flush()

                            val cookies = CookieManager.getInstance().getCookie("https://www.tiktok.com")
                            if (TikTokSessionManager.hasValidLoginCookies(cookies) ||
                                url.contains("tiktok.com/@") ||
                                url.contains("tiktok.com/foryou")
                            ) {
                                TikTokSessionManager.saveSessionFromWebView(context, view)
                                onLoginSuccess()
                            }
                        }
                    }

                    loadUrl(TIKTOK_LOGIN_URL)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Loading spinner
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CyberBlack.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CyberGreen, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Cargando acceso seguro...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryCyber
                    )
                }
            }
        }

        // Bottom Action Bar — One-touch manual detection + Reload
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            color = CyberSurface.copy(alpha = 0.95f),
            border = androidx.compose.foundation.BorderStroke(1.dp, CyberGreen.copy(alpha = 0.4f)),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = {
                        webViewInstance?.reload()
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(CyberSurfaceVariant)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Recargar",
                        tint = CyberGreen
                    )
                }

                Button(
                    onClick = {
                        isCheckingSession = true
                        val cookies = CookieManager.getInstance().getCookie("https://www.tiktok.com")
                        if (TikTokSessionManager.hasValidLoginCookies(cookies) || (cookies != null && cookies.contains("sessionid"))) {
                            TikTokSessionManager.saveSessionFromWebView(context, webViewInstance)
                            Toast.makeText(context, "¡Sesión conectada con éxito!", Toast.LENGTH_SHORT).show()
                            onLoginSuccess()
                        } else {
                            // Save whatever cookies we have and attempt to import
                            TikTokSessionManager.saveSessionFromWebView(context, webViewInstance)
                            Toast.makeText(context, "Verificando cuenta...", Toast.LENGTH_SHORT).show()
                            onLoginSuccess()
                        }
                        isCheckingSession = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberGreen,
                        contentColor = CyberBlack
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "¡Listo, ya inicié sesión!",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
