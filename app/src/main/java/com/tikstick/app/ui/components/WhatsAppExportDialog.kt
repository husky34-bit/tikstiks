package com.tikstick.app.ui.components

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.window.Dialog
import com.tikstick.app.core.whatsapp.StickerPackValidator
import com.tikstick.app.core.whatsapp.WhatsAppExporter
import com.tikstick.app.domain.model.StickerPack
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
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun WhatsAppExportDialog(
    pack: StickerPack,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity ?: return

    val repository = remember { com.tikstick.app.TikStickApplication.instance.stickerPackRepository }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    val packDir = File(context.filesDir, "stickers/${pack.identifier}")
    var currentPackState by remember { mutableStateOf(pack) }
    var validation by remember { mutableStateOf(StickerPackValidator.validatePack(pack, packDir)) }

    androidx.compose.runtime.LaunchedEffect(pack.identifier) {
        repository.repairPackConsistency(pack.identifier)
        val refreshed = repository.getPack(pack.identifier) ?: pack
        currentPackState = refreshed
        validation = StickerPackValidator.validatePack(refreshed, packDir)
    }

    val isWhatsAppInstalled = remember { WhatsAppExporter.isWhatsAppInstalled(context) }
    val isBusinessInstalled = remember { WhatsAppExporter.isWhatsAppBusinessInstalled(context) }

    var selectedTarget by remember {
        mutableStateOf(
            when {
                isWhatsAppInstalled -> WhatsAppExporter.WhatsAppTarget.WHATSAPP
                isBusinessInstalled -> WhatsAppExporter.WhatsAppTarget.WHATSAPP_BUSINESS
                else -> WhatsAppExporter.WhatsAppTarget.WHATSAPP
            }
        )
    }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, CyberCardBorder, RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = CyberSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(CyberGreen.copy(alpha = 0.15f))
                            .border(1.dp, CyberGreen, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = CyberGreen,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Exportar a WhatsApp",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            ),
                            color = TextPrimaryCyber
                        )
                        Text(
                            text = pack.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryCyber
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Validation Status Box
                if (!validation.isValid) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ErrorCyberRed.copy(alpha = 0.15f))
                            .border(1.dp, ErrorCyberRed.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = ErrorCyberRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Requisitos de WhatsApp:",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = ErrorCyberRed
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                validation.errors.forEach { err ->
                                    Text(
                                        text = "• $err",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimaryCyber
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CyberGreen.copy(alpha = 0.12f))
                            .border(1.dp, CyberGreen.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = CyberGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Pack listo (${pack.stickers.size} stickers • ${if (pack.isAnimated) "Animado WebP" else "Estático WebP"})",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = CyberGreen
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Choose Target: WhatsApp or WhatsApp Business
                Text(
                    text = "Selecciona la aplicación de destino:",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimaryCyber
                )
                Spacer(modifier = Modifier.height(8.dp))

                // WhatsApp Option
                TargetSelectionCard(
                    target = WhatsAppExporter.WhatsAppTarget.WHATSAPP,
                    isSelected = selectedTarget == WhatsAppExporter.WhatsAppTarget.WHATSAPP,
                    isInstalled = isWhatsAppInstalled,
                    onSelect = { selectedTarget = WhatsAppExporter.WhatsAppTarget.WHATSAPP }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // WhatsApp Business Option
                TargetSelectionCard(
                    target = WhatsAppExporter.WhatsAppTarget.WHATSAPP_BUSINESS,
                    isSelected = selectedTarget == WhatsAppExporter.WhatsAppTarget.WHATSAPP_BUSINESS,
                    isInstalled = isBusinessInstalled,
                    onSelect = { selectedTarget = WhatsAppExporter.WhatsAppTarget.WHATSAPP_BUSINESS }
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorMessage!!,
                        color = ErrorCyberRed,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyberCardBorder)
                    ) {
                        Text("Cerrar", color = TextSecondaryCyber)
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                repository.repairPackConsistency(pack.identifier)
                                val finalPack = repository.getPack(pack.identifier) ?: currentPackState
                                val result = WhatsAppExporter.exportToWhatsApp(
                                    activity = activity,
                                    pack = finalPack,
                                    target = selectedTarget
                                )

                                when (result) {
                                    is WhatsAppExporter.ExportResult.Success -> {
                                        onDismiss()
                                    }
                                    is WhatsAppExporter.ExportResult.ValidationError -> {
                                        errorMessage = result.errors.firstOrNull() ?: "Validación fallida"
                                    }
                                    is WhatsAppExporter.ExportResult.TargetNotInstalled -> {
                                        errorMessage = "${result.target.title} no está instalado."
                                    }
                                    is WhatsAppExporter.ExportResult.Error -> {
                                        errorMessage = result.message
                                    }
                                }
                            }
                        },
                        enabled = validation.isValid && (isWhatsAppInstalled || isBusinessInstalled),
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyberGreen,
                            contentColor = CyberBlack
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Exportar",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetSelectionCard(
    target: WhatsAppExporter.WhatsAppTarget,
    isSelected: Boolean,
    isInstalled: Boolean,
    onSelect: () -> Unit
) {
    val context = LocalContext.current
    val isBusiness = target == WhatsAppExporter.WhatsAppTarget.WHATSAPP_BUSINESS

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isSelected) CyberGreen.copy(alpha = 0.12f)
                else CyberSurfaceVariant.copy(alpha = 0.5f)
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) CyberGreen else CyberCardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = isInstalled) { onSelect() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (isBusiness) FruitMint.copy(alpha = 0.2f) else CyberGreen.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isBusiness) Icons.Default.BusinessCenter else Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    tint = if (isBusiness) FruitMint else CyberGreen,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isInstalled) TextPrimaryCyber else TextSecondaryCyber
                )
                Text(
                    text = if (isInstalled) "Instalado y listo" else "No instalado en el teléfono",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isInstalled) CyberGreen else ErrorCyberRed
                )
            }
        }

        if (!isInstalled) {
            TextButton(
                onClick = {
                    try {
                        val playStoreIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=${target.packageName}")
                        ).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                        context.startActivity(playStoreIntent)
                    } catch (e: Exception) {
                        val webIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://play.google.com/store/apps/details?id=${target.packageName}")
                        ).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                        context.startActivity(webIntent)
                    }
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Instalar", fontSize = 12.sp, color = FruitLime)
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = FruitLime
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) CyberGreen else Color.Transparent)
                    .border(1.5.dp, if (isSelected) CyberGreen else CyberCardBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = CyberBlack,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
