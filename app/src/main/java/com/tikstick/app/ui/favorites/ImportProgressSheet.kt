package com.tikstick.app.ui.favorites

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikstick.app.TikStickApplication
import com.tikstick.app.core.pack.AutoPackBuilder
import com.tikstick.app.core.tiktok.TikTokFavoritesImporter.TikTokFavoriteItem
import com.tikstick.app.core.tiktok.TikTokSessionManager
import com.tikstick.app.ui.components.WhatsAppExportDialog
import com.tikstick.app.ui.theme.CyberBlack
import com.tikstick.app.ui.theme.CyberCardBorder
import com.tikstick.app.ui.theme.CyberGreen
import com.tikstick.app.ui.theme.CyberSurface
import com.tikstick.app.ui.theme.CyberSurfaceVariant
import com.tikstick.app.ui.theme.ErrorCyberRed
import com.tikstick.app.ui.theme.FruitLime
import com.tikstick.app.ui.theme.FruitMint
import com.tikstick.app.ui.theme.TextPrimaryCyber
import com.tikstick.app.ui.theme.TextSecondaryCyber
import com.tikstick.app.ui.theme.WhatsAppGreen

private enum class ItemState { Pending, Processing, Done, Failed }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportProgressSheet(
    items: List<TikTokFavoriteItem>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val repository = TikStickApplication.instance.stickerPackRepository

    val itemStates = remember { mutableStateListOf(*Array(items.size) { ItemState.Pending }) }
    val itemErrors = remember { mutableStateListOf(*Array(items.size) { "" }) }
    var totalProgress by remember { mutableFloatStateOf(0f) }
    var doneCount by remember { mutableIntStateOf(0) }
    var failCount by remember { mutableIntStateOf(0) }
    var isFinished by remember { mutableStateOf(false) }
    var lastPackId by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val cookieHeader = TikTokSessionManager.getCookieHeader(context)

        items.forEachIndexed { index, item ->
            itemStates[index] = ItemState.Processing
            val result = AutoPackBuilder.processItem(
                context = context,
                repository = repository,
                item = item,
                cookieHeader = cookieHeader,
                onProgress = { p ->
                    totalProgress = (doneCount + failCount + p) / items.size.toFloat()
                }
            )
            when (result) {
                is AutoPackBuilder.ItemResult.Success -> {
                    itemStates[index] = ItemState.Done
                    doneCount++
                    lastPackId = result.packId
                }
                is AutoPackBuilder.ItemResult.AlreadyImported -> {
                    itemStates[index] = ItemState.Done
                    doneCount++
                    itemErrors[index] = "Ya en tu pack"
                }
                is AutoPackBuilder.ItemResult.Failed -> {
                    itemStates[index] = ItemState.Failed
                    failCount++
                    itemErrors[index] = "Error al convertir"
                }
            }
            totalProgress = (doneCount + failCount).toFloat() / items.size
        }
        isFinished = true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CyberSurface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Text(
                text = if (isFinished) {
                    if (failCount == 0) "¡Stickers Preparados! ⚡" else "Proceso Finalizado"
                } else {
                    "Creando Stickers Animados..."
                },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = TextPrimaryCyber
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (isFinished) {
                    "$doneCount de ${items.size} añadidos al pack" +
                        if (failCount > 0) " ($failCount omitidos)" else ""
                } else {
                    "Comprimiendo y adaptando a 512×512 WebP..."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryCyber
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Progress bar
            LinearProgressIndicator(
                progress = { totalProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = CyberGreen,
                trackColor = CyberSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Items list
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(items) { index, item ->
                    ItemRow(
                        item = item,
                        state = itemStates.getOrElse(index) { ItemState.Pending },
                        errorNote = itemErrors.getOrElse(index) { "" }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Action button
            if (isFinished && doneCount > 0 && lastPackId != null) {
                Button(
                    onClick = { showExportDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberGreen,
                        contentColor = CyberBlack
                    )
                ) {
                    Text("⚡ Abrir y Añadir a WhatsApp", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyberSurfaceVariant,
                    contentColor = TextSecondaryCyber
                )
            ) {
                Text(if (isFinished) "Cerrar" else "Continuar en segundo plano")
            }
        }
    }

    if (showExportDialog && lastPackId != null) {
        val pack = remember(lastPackId) {
            mutableStateOf<com.tikstick.app.domain.model.StickerPack?>(null)
        }
        LaunchedEffect(lastPackId) {
            pack.value = repository.getPack(lastPackId!!)
        }
        pack.value?.let { p ->
            WhatsAppExportDialog(
                pack = p,
                onDismiss = {
                    showExportDialog = false
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun ItemRow(
    item: TikTokFavoriteItem,
    state: ItemState,
    errorNote: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CyberSurfaceVariant.copy(alpha = 0.6f))
            .border(1.dp, CyberCardBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    when (state) {
                        ItemState.Done -> CyberGreen.copy(alpha = 0.15f)
                        ItemState.Failed -> ErrorCyberRed.copy(alpha = 0.15f)
                        ItemState.Processing -> FruitLime.copy(alpha = 0.15f)
                        ItemState.Pending -> CyberSurface
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            when (state) {
                ItemState.Done -> Icon(
                    Icons.Default.CheckCircle, null,
                    tint = CyberGreen, modifier = Modifier.size(20.dp)
                )
                ItemState.Failed -> Icon(
                    Icons.Default.ErrorOutline, null,
                    tint = ErrorCyberRed, modifier = Modifier.size(20.dp)
                )
                ItemState.Processing -> CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = FruitLime
                )
                ItemState.Pending -> Icon(
                    Icons.Default.HourglassEmpty, null,
                    tint = TextSecondaryCyber, modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.description.ifBlank { "TikTok Sticker ${item.id.take(6)}" },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = TextPrimaryCyber,
                maxLines = 1
            )
            if (errorNote.isNotBlank()) {
                Text(
                    text = errorNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state == ItemState.Failed) ErrorCyberRed else TextSecondaryCyber
                )
            } else {
                Text(
                    text = when (state) {
                        ItemState.Pending -> "En cola..."
                        ItemState.Processing -> "Procesando..."
                        ItemState.Done -> "¡Listo para WhatsApp!"
                        ItemState.Failed -> "Omitido"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when (state) {
                        ItemState.Done -> CyberGreen
                        ItemState.Failed -> ErrorCyberRed
                        else -> TextSecondaryCyber
                    }
                )
            }
        }

        if (item.isAnimated) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(CyberBlack)
                    .border(0.5.dp, FruitMint, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text("GIF", fontSize = 10.sp, color = FruitMint, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
