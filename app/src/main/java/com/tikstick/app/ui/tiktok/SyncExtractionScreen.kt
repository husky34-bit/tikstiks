package com.tikstick.app.ui.tiktok

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.tikstick.app.core.tiktok.AutoSyncService
import com.tikstick.app.core.tiktok.AutoSyncService.Companion.SyncState
import com.tikstick.app.core.tiktok.WebViewHolder
import com.tikstick.app.ui.components.CyberBubbleBackground
import com.tikstick.app.ui.theme.CyberBlack
import com.tikstick.app.ui.theme.CyberCardBorder
import com.tikstick.app.ui.theme.CyberCyan
import com.tikstick.app.ui.theme.CyberDarkBg
import com.tikstick.app.ui.theme.CyberGreen
import com.tikstick.app.ui.theme.CyberSurface
import com.tikstick.app.ui.theme.CyberSurfaceVariant
import com.tikstick.app.ui.theme.FruitLime
import com.tikstick.app.ui.theme.FruitMint
import com.tikstick.app.ui.theme.TextPrimaryCyber
import com.tikstick.app.ui.theme.TextSecondaryCyber

/**
 * Dual-Layer Screen:
 *
 * Layer 1 (Bottom): Active WebView from WebViewHolder rendering live DOM & triggering TikTok CDNs.
 * Layer 2 (Top): Cyber-Neon Progress Overlay with Radar, counter, logs, and "👁 Ver en vivo" spectator mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncExtractionScreen(
    targetUrl: String? = null,
    mode: String = "favorites",
    onNavigateBack: () -> Unit,
    onNavigateToResults: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val syncState by AutoSyncService.syncState.collectAsState()
    val capturedStickers by AutoSyncService.capturedStickers.collectAsState()

    var isLiveVisible by remember { mutableStateOf(false) }

    // Start sync service on entry
    LaunchedEffect(Unit) {
        AutoSyncService.startSync(context, targetUrl, mode)
    }

    // Auto-navigate to results when done
    LaunchedEffect(syncState) {
        if (syncState is SyncState.Done) {
            onNavigateToResults()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isLiveVisible) "Modo Espectador (TikTok)" else "Extracción Automática",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimaryCyber
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        AutoSyncService.stopSync(context)
                        onNavigateBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = TextPrimaryCyber)
                    }
                },
                actions = {
                    // "Ver en vivo" toggle button
                    Button(
                        onClick = { isLiveVisible = !isLiveVisible },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLiveVisible) CyberSurfaceVariant else CyberGreen.copy(alpha = 0.2f),
                            contentColor = if (isLiveVisible) TextPrimaryCyber else CyberGreen
                        ),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (isLiveVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isLiveVisible) "Ocultar" else "👁 Ver en vivo",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CyberDarkBg)
            )
        },
        containerColor = CyberDarkBg
    ) { padding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // ── LAYER 1 (BOTTOM): Active rendering WebView ────────────────────
            AndroidView(
                factory = { ctx ->
                    WebViewHolder.getOrCreate(ctx)
                },
                modifier = Modifier.fillMaxSize()
            )

            // ── LAYER 2 (TOP): Cyber-Neon Progress Overlay ───────────────────
            AnimatedVisibility(
                visible = !isLiveVisible && syncState !is SyncState.LoginRequired,
                enter = fadeIn(tween(300)),
                exit = fadeOut(tween(300))
            ) {
                CyberProgressOverlay(
                    stickersCount = capturedStickers.size,
                    statusText = when (val s = syncState) {
                        is SyncState.Crawling -> s.statusText
                        is SyncState.Connecting -> "Conectando a TikTok (${s.targetUrl})..."
                        is SyncState.Done -> "¡${capturedStickers.size} stickers listos!"
                        else -> "Escaneando comentarios y stickers..."
                    },
                    onViewLiveClick = { isLiveVisible = true },
                    onStopAndCreatePack = {
                        AutoSyncService.stopSync(context)
                        onNavigateToResults()
                    }
                )
            }

            // ── FIRST LOGIN BANNER (If login needed) ─────────────────────────
            if (syncState is SyncState.LoginRequired) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = CyberSurface.copy(alpha = 0.95f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, CyberGreen),
                    shadowElevation = 12.dp
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = CyberGreen, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Inicia sesión en TikTok",
                                fontWeight = FontWeight.Bold,
                                color = TextPrimaryCyber,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Solo la primera vez. Una vez listo, la app continuará automáticamente de forma invisible.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondaryCyber
                            )
                        }
                    }
                }
            }

            // ── FLOATING CONTROLS IN SPECTATOR MODE ───────────────────────────
            if (isLiveVisible) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = CyberSurface.copy(alpha = 0.95f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, CyberGreen),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "⚡ ${capturedStickers.size} Stickers Capturados",
                                fontWeight = FontWeight.ExtraBold,
                                color = FruitLime,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Deslizando en vivo por los comentarios...",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondaryCyber
                            )
                        }

                        Button(
                            onClick = {
                                AutoSyncService.stopSync(context)
                                onNavigateToResults()
                            },
                            enabled = capturedStickers.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyberGreen,
                                contentColor = CyberBlack
                            )
                        ) {
                            Text(
                                text = "Crear Pack (${capturedStickers.size})",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CyberProgressOverlay(
    stickersCount: Int,
    statusText: String,
    onViewLiveClick: () -> Unit,
    onStopAndCreatePack: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "rotation"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    CyberBubbleBackground(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberDarkBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(CyberSurfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "⚡ AUTOMATIZACIÓN SILENCIOSA ACTIVA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CyberGreen,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Recolectando Stickers",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                    color = TextPrimaryCyber
                )
                Text(
                    text = "Deslizando comentarios y decodificando WebPs en segundo plano",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryCyber,
                    textAlign = TextAlign.Center
                )
            }

            // Radar Graphic
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .scale(pulseScale),
                contentAlignment = Alignment.Center
            ) {
                // Outer Rings
                Box(
                    modifier = Modifier
                        .size(190.dp)
                        .clip(CircleShape)
                        .border(1.dp, CyberGreen.copy(alpha = 0.3f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .clip(CircleShape)
                        .border(1.dp, CyberCyan.copy(alpha = 0.4f), CircleShape)
                )

                // Rotating sweep beam
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .rotate(rotation)
                        .background(
                            Brush.sweepGradient(
                                listOf(
                                    CyberGreen.copy(alpha = 0.45f),
                                    Color.Transparent,
                                    Color.Transparent
                                )
                            ),
                            CircleShape
                        )
                )

                // Central Counter Hub
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(CyberBlack)
                        .border(2.dp, CyberGreen, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$stickersCount",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = FruitLime
                        )
                        Text(
                            text = "STICKERS",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondaryCyber
                        )
                    }
                }
            }

            // Technical Console Log box
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CyberSurface.copy(alpha = 0.85f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, CyberCardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(FruitLime))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pipeline Activo",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = FruitLime
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "> $statusText",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = TextSecondaryCyber,
                        lineHeight = 16.sp
                    )
                }
            }

            // Actions Footer
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStopAndCreatePack,
                    enabled = stickersCount > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberGreen,
                        contentColor = CyberBlack
                    )
                ) {
                    Text(
                        text = if (stickersCount > 0) "Crear Pack de WhatsApp ($stickersCount) 📦" else "Buscando stickers...",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }

                Button(
                    onClick = onViewLiveClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberSurfaceVariant,
                        contentColor = TextPrimaryCyber
                    )
                ) {
                    Text(text = "👁 Ver en vivo (Modo Espectador)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
