package com.tikstick.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikstick.app.TikStickApplication
import com.tikstick.app.core.tiktok.TikTokSessionManager
import com.tikstick.app.domain.model.StickerPack
import com.tikstick.app.ui.components.CreatePackDialog
import com.tikstick.app.ui.components.CyberBubbleBackground
import com.tikstick.app.ui.components.PackCard
import com.tikstick.app.ui.components.TikStickTopBar
import com.tikstick.app.ui.components.WhatsAppExportDialog
import com.tikstick.app.ui.theme.CyberBlack
import com.tikstick.app.ui.theme.CyberCardBorder
import com.tikstick.app.ui.theme.CyberDarkBg
import com.tikstick.app.ui.theme.CyberGreen
import com.tikstick.app.ui.theme.CyberSurface
import com.tikstick.app.ui.theme.CyberSurfaceVariant
import com.tikstick.app.ui.theme.FruitKiwi
import com.tikstick.app.ui.theme.FruitLime
import com.tikstick.app.ui.theme.FruitMint
import com.tikstick.app.ui.theme.TextPrimaryCyber
import com.tikstick.app.ui.theme.TextSecondaryCyber
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onNavigateToPack: (packId: String) -> Unit,
    onNavigateToTikTok: () -> Unit = {},
    onNavigateToSync: (targetUrl: String?, mode: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = TikStickApplication.instance.stickerPackRepository
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val packs by repository.getAllPacksFlow().collectAsState(initial = emptyList())
    var showCreateDialog by remember { mutableStateOf(false) }
    var showLinkInputDialog by remember { mutableStateOf(false) }
    var inputLinkText by remember { mutableStateOf("") }
    var selectedExportPack by remember { mutableStateOf<StickerPack?>(null) }

    val hasTikTokSession = remember { TikTokSessionManager.isSessionActive(context) }

    Scaffold(
        topBar = {
            TikStickTopBar(
                title = "TikStick",
                canNavigateBack = false
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = CyberGreen,
                contentColor = CyberBlack,
                shape = RoundedCornerShape(18.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = "Nuevo Pack", tint = CyberBlack) },
                text = { Text("Nuevo Pack", fontWeight = FontWeight.ExtraBold, color = CyberBlack) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = CyberDarkBg
    ) { padding ->
        CyberBubbleBackground(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ── 3 Orígenes Directos (Filosofía de 3 Toques) ─────────────
                item {
                    Text(
                        text = "Crear Stickers en 1 Toque ⚡",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                        color = TextPrimaryCyber
                    )
                }

                // Origen 1: Mis Favoritos de TikTok (Recomendado)
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onNavigateToSync(null, "favorites") }
                            .border(1.5.dp, CyberGreen, RoundedCornerShape(20.dp)),
                        colors = CardDefaults.cardColors(containerColor = CyberSurface)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(CyberGreen.copy(alpha = 0.15f))
                                    .border(1.dp, CyberGreen, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "⭐", fontSize = 24.sp)
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(CyberGreen)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "RECOMENDADO • 1-TOQUE",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = CyberBlack
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Mis Favoritos de TikTok",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimaryCyber,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "Sincroniza y extrae tus stickers guardados en tu cuenta",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondaryCyber
                                )
                            }
                        }
                    }
                }

                // Origen 2: Desde un Enlace de Video
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showLinkInputDialog = true }
                            .border(1.dp, CyberCardBorder, RoundedCornerShape(20.dp)),
                        colors = CardDefaults.cardColors(containerColor = CyberSurface)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(FruitMint.copy(alpha = 0.15f))
                                    .border(1.dp, FruitMint, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "🔗", fontSize = 24.sp)
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Desde un Enlace de Video",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimaryCyber,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "Pega un link de TikTok y extrae stickers de sus comentarios",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondaryCyber
                                )
                            }
                        }
                    }
                }

                // Section Title
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mis Colecciones (${packs.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimaryCyber
                        )
                    }
                }

                // Packs List
                if (packs.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "No tienes packs aún",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextSecondaryCyber
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Pulsa '+ Nuevo Pack' para crear tu primera colección",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondaryCyber.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                } else {
                    items(packs, key = { it.identifier }) { pack ->
                        PackCard(
                            pack = pack,
                            onPackClick = { onNavigateToPack(pack.identifier) },
                            onExportToWhatsApp = { selectedExportPack = pack }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(64.dp)) }
            }
        }
    }

    if (showLinkInputDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLinkInputDialog = false },
            title = {
                Text(
                    text = "Extraer de Video de TikTok",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryCyber
                )
            },
            text = {
                Column {
                    Text(
                        text = "Pega el enlace de cualquier video para escanear stickers en sus comentarios:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondaryCyber
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = inputLinkText,
                        onValueChange = { inputLinkText = it },
                        placeholder = { Text("https://vm.tiktok.com/...", fontSize = 12.sp, color = TextSecondaryCyber) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val url = inputLinkText.trim()
                        if (url.isNotBlank()) {
                            showLinkInputDialog = false
                            onNavigateToSync(url, "comments")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberGreen, contentColor = CyberBlack),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Escanear Stickers 🚀", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showLinkInputDialog = false }) {
                    Text("Cancelar", color = TextSecondaryCyber)
                }
            },
            containerColor = CyberSurface
        )
    }

    if (showCreateDialog) {
        CreatePackDialog(
            onDismiss = { showCreateDialog = false },
            onCreatePack = { name, publisher, isAnimated ->
                scope.launch {
                    val newPack = repository.createPack(name, publisher, isAnimated)
                    showCreateDialog = false
                    onNavigateToPack(newPack.identifier)
                }
            }
        )
    }

    selectedExportPack?.let { packToExport ->
        WhatsAppExportDialog(
            pack = packToExport,
            onDismiss = { selectedExportPack = null }
        )
    }
}

@Composable
private fun TikTokImportBanner(
    isConnected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .border(
                1.dp,
                if (isConnected) FruitLime.copy(alpha = 0.6f) else CyberGreen.copy(alpha = 0.4f),
                RoundedCornerShape(22.dp)
            ),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = CyberSurface.copy(alpha = 0.9f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isConnected) FruitLime.copy(alpha = 0.15f) else CyberGreen.copy(alpha = 0.15f)
                    )
                    .border(1.dp, if (isConnected) FruitLime else CyberGreen, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "⚡", fontSize = 22.sp)
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Importar de TikTok ⚡",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimaryCyber
                )
                Text(
                    text = "Convierte videos y stickers de TikTok para WhatsApp",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryCyber
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = if (isConnected) FruitLime else CyberGreen,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
