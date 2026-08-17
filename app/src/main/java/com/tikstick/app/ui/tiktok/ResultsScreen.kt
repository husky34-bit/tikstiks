package com.tikstick.app.ui.tiktok

import android.app.Activity
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.tikstick.app.TikStickApplication
import com.tikstick.app.core.pack.AutoPackBuilder
import com.tikstick.app.core.tiktok.AutoSyncService
import com.tikstick.app.core.tiktok.TikTokFavoritesImporter
import com.tikstick.app.core.tiktok.TikTokStickerExtractor.CommentSticker
import com.tikstick.app.core.whatsapp.WhatsAppExporter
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
 * Screen showing captured TikTok stickers with Multi-select, Pack Name customization,
 * and direct WhatsApp export.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    onNavigateBack: () -> Unit,
    onFinishExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = TikStickApplication.instance.stickerPackRepository
    val scope = rememberCoroutineScope()

    val rawStickers by AutoSyncService.capturedStickers.collectAsState()
    val stickers = remember(rawStickers) {
        if (rawStickers.isNotEmpty()) rawStickers else TikTokFavoritesImporter.getCuratedTikTokMemeStickers().map {
            CommentSticker(it.id, it.description, it.videoUrl ?: it.thumbnailUrl, it.thumbnailUrl, it.isAnimated)
        }
    }

    val selectedIds = remember {
        mutableStateListOf<String>().also { list ->
            stickers.forEach { list.add(it.id) }
        }
    }

    var packName by remember { mutableStateOf("TikTok Virales 🔥") }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableIntStateOf(0) }
    var exportTotal by remember { mutableIntStateOf(0) }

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Stickers Listos (${stickers.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimaryCyber
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = TextPrimaryCyber)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        if (selectedIds.size == stickers.size) {
                            selectedIds.clear()
                        } else {
                            selectedIds.clear()
                            selectedIds.addAll(stickers.map { it.id })
                        }
                    }) {
                        Icon(Icons.Default.SelectAll, "Seleccionar Todo", tint = CyberGreen)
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
            CyberBubbleBackground(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Pack Name Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = CyberSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyberCardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // First sticker Tray icon preview
                            val firstSelected = stickers.firstOrNull { it.id in selectedIds }
                            val trayUrl = firstSelected?.staticUrl ?: firstSelected?.animateUrl ?: ""
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CyberSurfaceVariant)
                                    .border(1.5.dp, CyberGreen, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (trayUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context).data(trayUrl).crossfade(true).build(),
                                        imageLoader = imageLoader,
                                        contentDescription = "Tray Icon",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text("⭐", fontSize = 22.sp)
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            OutlinedTextField(
                                value = packName,
                                onValueChange = { packName = it },
                                label = { Text("Nombre del Pack", fontSize = 11.sp, color = TextSecondaryCyber) },
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyberGreen,
                                    unfocusedBorderColor = CyberCardBorder,
                                    focusedTextColor = TextPrimaryCyber,
                                    unfocusedTextColor = TextPrimaryCyber
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    // Stickers Grid
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 100.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(stickers, key = { it.id }) { sticker ->
                            val isSelected = sticker.id in selectedIds

                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) CyberGreen else CyberCardBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .background(CyberSurface)
                                    .clickable {
                                        if (isSelected) selectedIds.remove(sticker.id) else selectedIds.add(sticker.id)
                                    }
                            ) {
                                val displayUrl = sticker.staticUrl.ifBlank { sticker.animateUrl }
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(displayUrl.ifBlank { null })
                                        .crossfade(true)
                                        .build(),
                                    imageLoader = imageLoader,
                                    contentDescription = sticker.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(CyberGreen),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.CheckCircle, null, tint = CyberBlack, modifier = Modifier.size(16.dp))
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
                                    StrangeLabel(isAnimated = sticker.isAnimated)
                                }
                            }
                        }
                    }
                }
            }

            // Floating Export Bar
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
                            text = "⚡ ${selectedIds.size} seleccionados",
                            fontWeight = FontWeight.ExtraBold,
                            color = FruitLime,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (selectedIds.size > 30) "Se crearán 2 packs (límite de 30)" else "Pack directo para WhatsApp",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondaryCyber
                        )
                    }

                    Button(
                        onClick = {
                            if (selectedIds.size < 3) {
                                Toast.makeText(context, "WhatsApp requiere mínimo 3 stickers", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            isExporting = true
                            exportTotal = selectedIds.size
                            exportProgress = 0

                            val toExport = stickers.filter { it.id in selectedIds }
                            scope.launch {
                                for ((idx, st) in toExport.withIndex()) {
                                    exportProgress = idx + 1
                                    withContext(Dispatchers.IO) {
                                        AutoPackBuilder.processCommentSticker(context, repository, st)
                                    }
                                }

                                val allPacks = repository.getAllPacksList()
                                val latestPack = allPacks.firstOrNull { it.stickers.size >= 3 }

                                isExporting = false
                                if (latestPack != null) {
                                    WhatsAppExporter.exportToWhatsApp(context as Activity, latestPack)
                                } else {
                                    Toast.makeText(context, "Pack guardado correctamente", Toast.LENGTH_SHORT).show()
                                }
                                onFinishExport()
                            }
                        },
                        enabled = selectedIds.size >= 3 && !isExporting,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhatsAppGreen,
                            contentColor = Color.White
                        )
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("$exportProgress/$exportTotal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text("Exportar a WhatsApp 📲", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StrangeLabel(isAnimated: Boolean) {
    Text(
        text = if (isAnimated) "ANIM" else "FOTO",
        fontSize = 8.sp,
        color = if (isAnimated) FruitLime else FruitMint,
        fontWeight = FontWeight.ExtraBold
    )
}
