package com.tikstick.app.ui.tiktok

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.tikstick.app.core.tiktok.TikTokUrlParser
import com.tikstick.app.core.tiktok.VideoDownloader
import com.tikstick.app.ui.components.CyberBubbleBackground
import com.tikstick.app.ui.components.TikStickTopBar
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
import kotlinx.coroutines.launch

@Composable
fun TikTokImportScreen(
    packId: String,
    onNavigateBack: () -> Unit,
    onNavigateToVideoEditor: (packId: String, videoUri: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var inputUrl by remember { mutableStateOf("") }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }

    Scaffold(
        topBar = {
            TikStickTopBar(
                title = "Importar de TikTok",
                canNavigateBack = true,
                onNavigateBack = onNavigateBack
            )
        },
        containerColor = CyberDarkBg
    ) { padding ->
        CyberBubbleBackground(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Glowing Cyber Icon
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(CyberGreen.copy(alpha = 0.12f))
                        .border(2.dp, CyberGreen.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        tint = CyberGreen,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Pega un enlace de TikTok",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimaryCyber
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Copia el link de cualquier video de TikTok y lo descargaremos sin marca de agua directo al editor.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryCyber,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // URL Input Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberSurface.copy(alpha = 0.9f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CyberCardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        OutlinedTextField(
                            value = inputUrl,
                            onValueChange = { text ->
                                val extracted = TikTokUrlParser.extractUrl(text)
                                inputUrl = extracted ?: text
                            },
                            label = { Text("URL de TikTok", color = FruitMint) },
                            placeholder = { Text("https://vm.tiktok.com/...", color = TextSecondaryCyber.copy(alpha = 0.5f)) },
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyberGreen,
                                unfocusedBorderColor = CyberCardBorder,
                                focusedTextColor = TextPrimaryCyber,
                                unfocusedTextColor = TextPrimaryCyber
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clipData = clipboard.primaryClip
                                if (clipData != null && clipData.itemCount > 0) {
                                    val pasted = clipData.getItemAt(0).text?.toString() ?: ""
                                    val extracted = TikTokUrlParser.extractUrl(pasted)
                                    inputUrl = extracted ?: pasted
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CyberGreen.copy(alpha = 0.4f))
                        ) {
                            Icon(imageVector = Icons.Default.ContentPaste, contentDescription = null, tint = CyberGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pegar desde Portapapeles", color = CyberGreen, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (isDownloading) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = CyberSurfaceVariant),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyberCardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = CyberGreen, modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Descargando video en alta calidad...",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimaryCyber
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = FruitLime,
                                trackColor = CyberDarkBg
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Action Button
                Button(
                    onClick = {
                        val url = inputUrl.trim()
                        if (url.isBlank()) {
                            Toast.makeText(context, "Por favor pega una URL de TikTok", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        isDownloading = true
                        downloadProgress = 0f

                        scope.launch {
                            val result = VideoDownloader.downloadVideo(context, url) { progress ->
                                downloadProgress = progress
                            }

                            isDownloading = false

                            result.onSuccess { downloadedFile ->
                                Toast.makeText(context, "¡Video descargado! Abriendo editor...", Toast.LENGTH_SHORT).show()
                                val videoUri = Uri.fromFile(downloadedFile).toString()
                                onNavigateToVideoEditor(packId, videoUri)
                            }.onFailure { error ->
                                Toast.makeText(
                                    context,
                                    error.localizedMessage ?: "No se pudo descargar el video",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    enabled = inputUrl.isNotBlank() && !isDownloading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberGreen,
                        contentColor = CyberBlack
                    )
                ) {
                    Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Descargar e Importar", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
            }
        }
    }
}
