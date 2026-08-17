package com.tikstick.app.ui.favorites

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.tikstick.app.TikStickApplication
import com.tikstick.app.core.pack.AutoPackBuilder
import com.tikstick.app.core.tiktok.TikTokSessionManager
import com.tikstick.app.core.tiktok.TikTokStickerExtractor
import com.tikstick.app.core.tiktok.TikTokStickerExtractor.CommentSticker
import com.tikstick.app.domain.model.StickerPack
import com.tikstick.app.ui.components.CyberBubbleBackground
import com.tikstick.app.ui.theme.CyberBlack
import com.tikstick.app.ui.theme.CyberCardBorder
import com.tikstick.app.ui.theme.CyberDarkBg
import com.tikstick.app.ui.theme.CyberGreen
import com.tikstick.app.ui.theme.CyberSurface
import com.tikstick.app.ui.theme.CyberSurfaceVariant
import com.tikstick.app.ui.theme.FruitLime
import com.tikstick.app.ui.theme.FruitMint
import com.tikstick.app.ui.theme.TextPrimaryCyber
import com.tikstick.app.ui.theme.TextSecondaryCyber
import com.tikstick.app.ui.theme.WhatsAppGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pantalla Principal de Stickers de TikTok:
 *
 * Pestaña 1: "Explorar TikTok" (Navega directamente en TikTok con tu sesión iniciada; captura cada sticker en tiempo real).
 * Pestaña 2: "Mis Stickers" (Cuadrícula con todos los stickers capturados de TikTok listos para exportar).
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesGridScreen(
    onNavigateBack: () -> Unit,
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val repository = TikStickApplication.instance.stickerPackRepository

    // Pestaña seleccionada: 0 = "Explorar TikTok", 1 = "Mis Stickers"
    var selectedTab by remember { mutableIntStateOf(0) }

    // Fases de exportación: "main" | "importing" | "done"
    var phase by remember { mutableStateOf("main") }

    val stickers = remember { mutableStateListOf<CommentSticker>() }
    val selectedIds = remember { mutableStateListOf<String>() }
    val importedIds = remember {
        mutableStateListOf<String>().also { it.addAll(AutoPackBuilder.getImportedIds(context)) }
    }

    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    // Progreso de exportación
    var importCurrent by remember { mutableIntStateOf(0) }
    var importTotal by remember { mutableIntStateOf(0) }
    var importStatusText by remember { mutableStateOf("") }

    // Lista de packs generados para WhatsApp
    var generatedPacks by remember { mutableStateOf<List<StickerPack>>(emptyList()) }
    val exportedPackIds = remember { mutableStateListOf<String>() }

    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components {
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    var crawlerStatusText by remember { mutableStateOf("Buscando stickers en comentarios...") }
    var isAutoScrolling by remember { mutableStateOf(true) }

    // Interceptar botón atrás en WebView
    BackHandler(enabled = selectedTab == 0 && webViewInstance?.canGoBack() == true) {
        webViewInstance?.goBack()
    }

    // Intentar carga de APIs de inicio en segundo plano
    LaunchedEffect(Unit) {
        val initialList = TikTokStickerExtractor.fetchFavoriteStickers(context)
        initialList.forEach { s ->
            if (stickers.none { it.id == s.id || (it.animateUrl == s.animateUrl && it.animateUrl.isNotBlank()) }) {
                stickers.add(s)
                selectedIds.add(s.id)
            }
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "Stickers de TikTok",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimaryCyber
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás", tint = TextPrimaryCyber)
                        }
                    },
                    actions = {
                        if (selectedTab == 0) {
                            // Botón de Auto-Scroll / Deslizamiento inteligente
                            IconButton(onClick = {
                                isAutoScrolling = !isAutoScrolling
                                if (isAutoScrolling) {
                                    webViewInstance?.evaluateJavascript("window.__startTikStickAutoScroll();", null)
                                    crawlerStatusText = "Deslizamiento automático activado ⚡"
                                } else {
                                    webViewInstance?.evaluateJavascript("window.__stopTikStickAutoScroll();", null)
                                    crawlerStatusText = "Deslizamiento pausado ⏸️"
                                }
                            }) {
                                Text(
                                    text = if (isAutoScrolling) "⚡ Auto" else "⏸️",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAutoScrolling) FruitLime else CyberGreen
                                )
                            }
                            // Recargar TikTok
                            IconButton(onClick = { webViewInstance?.reload() }) {
                                Icon(Icons.Default.Refresh, "Recargar TikTok", tint = CyberGreen)
                            }
                        } else {
                            if (stickers.isNotEmpty()) {
                                // Seleccionar todo
                                IconButton(onClick = {
                                    if (selectedIds.size == stickers.size) {
                                        selectedIds.clear()
                                    } else {
                                        selectedIds.clear()
                                        selectedIds.addAll(stickers.map { it.id })
                                    }
                                }) {
                                    Icon(Icons.Default.SelectAll, "Seleccionar todo", tint = CyberGreen)
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = CyberDarkBg)
                )

                // Pestañas Superiores
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = CyberDarkBg,
                    contentColor = CyberGreen,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = CyberGreen,
                            height = 3.dp
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Language, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Explorar TikTok", fontWeight = FontWeight.Bold)
                            }
                        },
                        selectedContentColor = CyberGreen,
                        unselectedContentColor = TextSecondaryCyber
                    )

                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.GridView, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Mis Stickers (${stickers.size})",
                                    fontWeight = FontWeight.Bold,
                                    color = if (stickers.isNotEmpty()) FruitLime else TextSecondaryCyber
                                )
                            }
                        },
                        selectedContentColor = CyberGreen,
                        unselectedContentColor = TextSecondaryCyber
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = CyberDarkBg
    ) { padding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (phase) {
                "main" -> {
                    // Vista 0: Navegador interactivo de TikTok con extractor en tiempo real
                    Box(modifier = Modifier.fillMaxSize()) {
                        // El WebView de TikTok siempre se mantiene activo
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    webViewInstance = this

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

                                    // Restaurar sesión de cookies del usuario
                                    TikTokSessionManager.restoreSessionToWebView(context)
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                                    // Inyectar puente nativo para capturar stickers
                                    addJavascriptInterface(
                                        TikTokStickerExtractor.TikTokBridge(
                                            onStickerFound = { foundSticker ->
                                                (ctx as? android.app.Activity)?.runOnUiThread {
                                                    if (stickers.none { it.id == foundSticker.id || (it.animateUrl == foundSticker.animateUrl && it.animateUrl.isNotBlank()) }) {
                                                        stickers.add(foundSticker)
                                                        if (!selectedIds.contains(foundSticker.id)) {
                                                            selectedIds.add(foundSticker.id)
                                                        }
                                                    }
                                                }
                                            },
                                            onStatusUpdate = { status ->
                                                (ctx as? android.app.Activity)?.runOnUiThread {
                                                    crawlerStatusText = status
                                                }
                                            },
                                            onCrawlerFinished = { count ->
                                                (ctx as? android.app.Activity)?.runOnUiThread {
                                                    crawlerStatusText = "¡Escaneo completado! $count stickers encontrados 🎉"
                                                    if (count > 0 && selectedTab == 0) {
                                                        selectedTab = 1
                                                    }
                                                }
                                            }
                                        ),
                                        "TikStickNative"
                                    )

                                    webChromeClient = WebChromeClient()

                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                            val url = request.url.toString()
                                            if (url.startsWith("snssdk") || url.startsWith("intent") || url.startsWith("tiktok://")) {
                                                return true
                                            }
                                            return false
                                        }

                                        override fun onPageFinished(view: WebView, url: String) {
                                            // Inyectar script interceptor y crawler
                                            view.evaluateJavascript(TikTokStickerExtractor.NETWORK_HOOK_JS, null)
                                        }
                                    }

                                    loadUrl("https://www.tiktok.com/foryou")
                                }
                            },
                            modifier = if (selectedTab == 0) Modifier.fillMaxSize() else Modifier.size(1.dp)
                        )

                        if (selectedTab == 0) {
                            // Barra flotante inferior de captura activa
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
                                            text = "⚡ ${stickers.size} Stickers Capturados",
                                            fontWeight = FontWeight.ExtraBold,
                                            color = FruitLime,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            text = crawlerStatusText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondaryCyber,
                                            maxLines = 1
                                        )
                                    }

                                    Button(
                                        onClick = { 
                                            webViewInstance?.evaluateJavascript("window.__stopTikStickAutoScroll();", null)
                                            selectedTab = 1 
                                        },
                                        enabled = stickers.isNotEmpty(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CyberGreen,
                                            contentColor = CyberBlack
                                        )
                                    ) {
                                        Text(
                                            text = if (stickers.isNotEmpty()) "Ver Packs (${stickers.size})" else "Esperando...",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        } else {
                            // Vista 1: Cuadrícula de stickers capturados
                            CyberBubbleBackground(modifier = Modifier.fillMaxSize()) {
                                if (stickers.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text("⭐", fontSize = 52.sp)
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = "Aún no has capturado stickers",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = TextPrimaryCyber,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Ve a la pestaña 'Explorar TikTok', abre los comentarios de cualquier video o tus favoritos y los stickers se guardarán automáticamente aquí.",
                                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                            color = TextSecondaryCyber,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(20.dp))
                                        Button(
                                            onClick = { selectedTab = 0 },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = CyberGreen, contentColor = CyberBlack)
                                        ) {
                                            Icon(Icons.Default.Language, null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Ir a TikTok a Capturar", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    CapturedStickersGrid(
                                        stickers = stickers,
                                        selectedIds = selectedIds,
                                        importedIds = importedIds,
                                        imageLoader = imageLoader,
                                        onToggleSelect = { id ->
                                            if (id in selectedIds) selectedIds.remove(id) else selectedIds.add(id)
                                        },
                                        onExportSelected = {
                                            phase = "importing"
                                            importTotal = selectedIds.size
                                            importCurrent = 0
                                            val toImport = stickers.filter { it.id in selectedIds }.toList()

                                            scope.launch {
                                                for ((index, sticker) in toImport.withIndex()) {
                                                    importCurrent = index + 1
                                                    importStatusText = "Convirtiendo sticker $importCurrent de $importTotal..."

                                                    val result = withContext(Dispatchers.IO) {
                                                        AutoPackBuilder.processCommentSticker(context, repository, sticker)
                                                    }

                                                    when (result) {
                                                        is AutoPackBuilder.ItemResult.Success,
                                                        is AutoPackBuilder.ItemResult.AlreadyImported -> {
                                                            val sId = "cs_${sticker.id}"
                                                            if (!importedIds.contains(sId)) importedIds.add(sId)
                                                        }
                                                        is AutoPackBuilder.ItemResult.Failed -> {}
                                                    }
                                                }

                                                // Obtener todos los packs generados
                                                val allPacks = repository.getAllPacksList()
                                                val tikTokPacks = allPacks.filter {
                                                    it.name.contains("TikTok", ignoreCase = true) || it.publisher.contains("TikTok", ignoreCase = true)
                                                }.sortedByDescending { it.createdAt }

                                                generatedPacks = tikTokPacks
                                                selectedIds.clear()
                                                phase = "done"
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                "importing" -> {
                    ImportingLiveUI(
                        current = importCurrent,
                        total = importTotal,
                        statusText = importStatusText
                    )
                }

                "done" -> {
                    MultiPackExportLiveDoneUI(
                        totalStickers = importTotal,
                        packs = generatedPacks,
                        exportedPackIds = exportedPackIds,
                        onExportPack = { pack ->
                            if (pack.stickers.size >= 3) {
                                com.tikstick.app.core.whatsapp.WhatsAppExporter.exportToWhatsApp(
                                    context as android.app.Activity,
                                    pack
                                )
                                if (!exportedPackIds.contains(pack.identifier)) {
                                    exportedPackIds.add(pack.identifier)
                                }
                            } else {
                                Toast.makeText(context, "El pack '${pack.name}' requiere mínimo 3 stickers", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onBackToGrid = {
                            phase = "main"
                            selectedTab = 1
                            selectedIds.clear()
                        }
                    )
                }
            }
        }
    }
}

// ── Cuadrícula de Stickers Capturados ────────────────────────────────────────

@Composable
private fun CapturedStickersGrid(
    stickers: List<CommentSticker>,
    selectedIds: List<String>,
    importedIds: List<String>,
    imageLoader: ImageLoader,
    onToggleSelect: (String) -> Unit,
    onExportSelected: () -> Unit
) {
    val totalSelected = selectedIds.size
    val numPacks = (totalSelected + 29) / 30

    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 100.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(stickers, key = { it.id }) { sticker ->
                val csId = "cs_${sticker.id}"
                val isSelected = sticker.id in selectedIds
                val isImported = csId in importedIds

                CapturedStickerCell(
                    sticker = sticker,
                    isSelected = isSelected,
                    isImported = isImported,
                    imageLoader = imageLoader,
                    onClick = {
                        if (!isImported) onToggleSelect(sticker.id)
                    }
                )
            }
        }

        if (selectedIds.isNotEmpty()) {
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
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "⚡ $totalSelected stickers",
                            fontWeight = FontWeight.ExtraBold,
                            color = FruitLime,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Se crearán $numPacks ${if (numPacks == 1) "pack" else "packs"} para WhatsApp",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondaryCyber
                        )
                    }

                    Button(
                        onClick = onExportSelected,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyberGreen,
                            contentColor = CyberBlack
                        )
                    ) {
                        Text(
                            text = "Exportar a WhatsApp",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CapturedStickerCell(
    sticker: CommentSticker,
    isSelected: Boolean,
    isImported: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit
) {
    val borderColor = when {
        isSelected -> CyberGreen
        isImported -> WhatsAppGreen.copy(alpha = 0.6f)
        else -> CyberCardBorder
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .border(width = if (isSelected) 2.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(14.dp))
            .background(CyberSurface)
            .clickable(enabled = !isImported, onClick = onClick)
    ) {
        val displayUrl = sticker.staticUrl.ifBlank { sticker.animateUrl }

        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(displayUrl.ifBlank { null })
                .crossfade(true)
                .build(),
            imageLoader = imageLoader,
            contentDescription = sticker.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (isImported) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CyberBlack.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = WhatsAppGreen,
                        modifier = Modifier.size(24.dp)
                    )
                    Text("En WhatsApp", fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(CyberGreen),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = CyberBlack,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CyberBlack.copy(alpha = 0.8f))
                .border(0.5.dp, if (sticker.isAnimated) FruitLime else FruitMint, RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (sticker.isAnimated) "ANIM" else "FOTO",
                fontSize = 8.sp,
                color = if (sticker.isAnimated) FruitLime else FruitMint,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

// ── Pantalla Final Multi-Pack ────────────────────────────────────────────────

@Composable
private fun MultiPackExportLiveDoneUI(
    totalStickers: Int,
    packs: List<StickerPack>,
    exportedPackIds: List<String>,
    onExportPack: (StickerPack) -> Unit,
    onBackToGrid: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = WhatsAppGreen,
            modifier = Modifier.size(56.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "¡${packs.size} Paquetes Listos!",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = TextPrimaryCyber,
            textAlign = TextAlign.Center
        )

        Text(
            text = "$totalStickers stickers de TikTok organizados en packs de WhatsApp",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondaryCyber,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(packs, key = { it.identifier }) { pack ->
                val isAdded = pack.identifier in exportedPackIds

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberSurface),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isAdded) WhatsAppGreen else CyberCardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pack.name,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimaryCyber,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${pack.stickers.size} stickers ${if (pack.isAnimated) "animados" else "estáticos"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (pack.isAnimated) FruitLime else FruitMint
                            )
                        }

                        Button(
                            onClick = { onExportPack(pack) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAdded) CyberSurfaceVariant else WhatsAppGreen,
                                contentColor = if (isAdded) WhatsAppGreen else Color.White
                            )
                        ) {
                            if (isAdded) {
                                Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Añadido", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            } else {
                                Icon(Icons.Default.Send, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Añadir", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onBackToGrid,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CyberSurface, contentColor = TextPrimaryCyber)
        ) {
            Text("Volver a mis Stickers", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ImportingLiveUI(
    current: Int,
    total: Int,
    statusText: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = CyberGreen, modifier = Modifier.size(56.dp), strokeWidth = 4.dp)
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Creando tus Stickers de WhatsApp",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = TextPrimaryCyber,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondaryCyber,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        LinearProgressIndicator(
            progress = { if (total > 0) current.toFloat() / total else 0f },
            modifier = Modifier.fillMaxWidth(0.7f).height(6.dp).clip(CircleShape),
            color = FruitLime,
            trackColor = CyberSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "$current / $total stickers procesados",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = FruitLime
        )
    }
}
