package com.tikstick.app.ui.packdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tikstick.app.TikStickApplication
import com.tikstick.app.ui.components.CyberBubbleBackground
import com.tikstick.app.ui.components.StickerCard
import com.tikstick.app.ui.components.TikStickTopBar
import com.tikstick.app.ui.components.WhatsAppExportDialog
import com.tikstick.app.ui.theme.CyberBlack
import com.tikstick.app.ui.theme.CyberCardBorder
import com.tikstick.app.ui.theme.CyberDarkBg
import com.tikstick.app.ui.theme.CyberGreen
import com.tikstick.app.ui.theme.CyberSurface
import com.tikstick.app.ui.theme.CyberSurfaceVariant
import com.tikstick.app.ui.theme.ErrorCyberRed
import com.tikstick.app.ui.theme.FruitKiwi
import com.tikstick.app.ui.theme.FruitLime
import com.tikstick.app.ui.theme.FruitMint
import com.tikstick.app.ui.theme.TextPrimaryCyber
import com.tikstick.app.ui.theme.TextSecondaryCyber
import com.tikstick.app.ui.theme.WhatsAppGreen
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun PackDetailScreen(
    packId: String,
    onNavigateBack: () -> Unit,
    onNavigateToStaticEditor: (packId: String) -> Unit,
    onNavigateToVideoEditor: (packId: String) -> Unit,
    onNavigateToTikTokImport: (packId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = TikStickApplication.instance.stickerPackRepository
    val scope = rememberCoroutineScope()

    val pack by repository.getPackFlow(packId).collectAsState(initial = null)
    var showExportDialog by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(packId) {
        repository.repairPackConsistency(packId)
    }

    if (pack == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("Cargando pack...", color = TextSecondaryCyber)
        }
        return
    }

    val currentPack = pack!!
    val packDir = File(context.filesDir, "stickers/${currentPack.identifier}")
    val trayFile = File(packDir, currentPack.trayImageFileName)

    Scaffold(
        topBar = {
            TikStickTopBar(
                title = currentPack.name,
                canNavigateBack = true,
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            repository.deletePack(currentPack.identifier)
                            onNavigateBack()
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Eliminar pack",
                            tint = ErrorCyberRed
                        )
                    }
                }
            )
        },
        bottomBar = {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyberCardBorder, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberSurface),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    if (currentPack.canExportToWhatsApp) {
                        Button(
                            onClick = { showExportDialog = true },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyberGreen,
                                contentColor = CyberBlack
                            )
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Añadir a WhatsApp / W4B (${currentPack.stickers.size}/30)",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }
                    } else {
                        Button(
                            onClick = { },
                            enabled = false,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = CyberSurfaceVariant,
                                disabledContentColor = TextSecondaryCyber
                            )
                        ) {
                            Text(
                                text = "Mínimo 3 stickers para exportar (${currentPack.stickers.size}/3)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        containerColor = CyberDarkBg
    ) { padding ->
        CyberBubbleBackground(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header Info
                item(span = { GridItemSpan(3) }) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = CyberSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyberCardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(CyberSurfaceVariant)
                                    .border(1.dp, CyberCardBorder, RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(trayFile)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Tray Icon",
                                    modifier = Modifier.size(48.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentPack.name,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimaryCyber
                                )
                                Text(
                                    text = "Autor: ${currentPack.publisher}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondaryCyber
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (currentPack.isAnimated) "⚡ Pack Animado (WebP loop)" else "🖼️ Pack Estático (WebP 512×512)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (currentPack.isAnimated) CyberGreen else FruitMint,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                )
                            }
                        }
                    }
                }

                // Quick Actions: Add Image / Add Video / TikTok
                item(span = { GridItemSpan(3) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onNavigateToStaticEditor(currentPack.identifier) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = CyberSurfaceVariant,
                                contentColor = CyberGreen
                            )
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Foto", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        FilledTonalButton(
                            onClick = { onNavigateToVideoEditor(currentPack.identifier) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = CyberSurfaceVariant,
                                contentColor = FruitLime
                            )
                        ) {
                            Icon(Icons.Default.VideoLibrary, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Video", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        FilledTonalButton(
                            onClick = { onNavigateToTikTokImport(currentPack.identifier) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = CyberSurfaceVariant,
                                contentColor = FruitMint
                            )
                        ) {
                            Icon(Icons.Default.Link, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("TikTok", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Section Label
                item(span = { GridItemSpan(3) }) {
                    Text(
                        text = "Stickers (${currentPack.stickers.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimaryCyber,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                    )
                }

                // Stickers Grid
                if (currentPack.stickers.isEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Añade fotos o videos arriba para comenzar",
                                color = TextSecondaryCyber
                            )
                        }
                    }
                } else {
                    items(currentPack.stickers, key = { it.id }) { sticker ->
                        StickerCard(
                            sticker = sticker,
                            packIdentifier = currentPack.identifier,
                            onDeleteClick = {
                                scope.launch {
                                    repository.deleteSticker(
                                        stickerId = sticker.id,
                                        packIdentifier = currentPack.identifier,
                                        fileName = sticker.imageFileName
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        WhatsAppExportDialog(
            pack = currentPack,
            onDismiss = { showExportDialog = false }
        )
    }
}
