package com.tikstick.app.ui.editor.image

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tikstick.app.TikStickApplication
import com.tikstick.app.core.media.BackgroundRemover
import com.tikstick.app.core.media.ImageProcessor
import com.tikstick.app.ui.components.CyberBubbleBackground
import com.tikstick.app.ui.components.TikStickTopBar
import com.tikstick.app.ui.theme.CyberBlack
import com.tikstick.app.ui.theme.CyberCardBorder
import com.tikstick.app.ui.theme.CyberDarkBg
import com.tikstick.app.ui.theme.CyberGreen
import com.tikstick.app.ui.theme.CyberSurface
import com.tikstick.app.ui.theme.FruitKiwi
import com.tikstick.app.ui.theme.FruitLime
import com.tikstick.app.ui.theme.FruitMint
import com.tikstick.app.ui.theme.TextPrimaryCyber
import com.tikstick.app.ui.theme.TextSecondaryCyber
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun StaticEditorScreen(
    packId: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = TikStickApplication.instance.stickerPackRepository
    val scope = rememberCoroutineScope()

    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var processedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var backgroundRemoved by remember { mutableStateOf(false) }
    var selectedEmoji by remember { mutableStateOf("⚡") }
    var isProcessing by remember { mutableStateOf(false) }
    var isRemovingBg by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            processedBitmap = null
            originalBitmap = null
            backgroundRemoved = false
        }
    }

    val emojiList = listOf("⚡", "🔥", "😂", "🍈", "🥝", "✨", "🚀", "😎", "💯", "😍", "🥳", "💀")

    Scaffold(
        topBar = {
            TikStickTopBar(
                title = "Editor de Foto",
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
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Square 1:1 Canvas Preview Area
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .border(2.dp, CyberCardBorder, RoundedCornerShape(24.dp))
                        .clickable {
                            if (selectedImageUri == null) {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                    colors = CardDefaults.cardColors(containerColor = CyberSurface)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (processedBitmap != null) {
                            Image(
                                bitmap = processedBitmap!!.asImageBitmap(),
                                contentDescription = "Imagen sin fondo",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else if (selectedImageUri != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(selectedImageUri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Imagen seleccionada",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = CyberGreen,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Toca para elegir una foto",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimaryCyber
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Se ajustará a 512×512 px WebP para WhatsApp",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondaryCyber
                                )
                            }
                        }

                        // Emoji overlay badge
                        if (selectedImageUri != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(16.dp)
                                    .clip(CircleShape)
                                    .background(CyberBlack.copy(alpha = 0.7f))
                                    .border(1.dp, CyberCardBorder, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(text = selectedEmoji, fontSize = 20.sp)
                            }
                        }

                        // Overlay: Processing spinner
                        if (isProcessing || isRemovingBg) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(CyberBlack.copy(alpha = 0.8f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = CyberGreen)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (isRemovingBg) "Quitando fondo con IA..." else "Guardando sticker...",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimaryCyber, fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Background removal button
                AnimatedVisibility(visible = selectedImageUri != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !isRemovingBg && !isProcessing) {
                                    if (backgroundRemoved) {
                                        processedBitmap = null
                                        backgroundRemoved = false
                                    } else {
                                        isRemovingBg = true
                                        scope.launch {
                                            val sourceBitmap = ImageProcessor.decodeBitmapFromUri(context, selectedImageUri!!)
                                            if (sourceBitmap != null) {
                                                val result = BackgroundRemover.removeBackground(sourceBitmap, context)
                                                originalBitmap = sourceBitmap
                                                processedBitmap = result
                                                backgroundRemoved = true
                                            } else {
                                                Toast.makeText(context, "No se pudo cargar la imagen", Toast.LENGTH_SHORT).show()
                                            }
                                            isRemovingBg = false
                                        }
                                    }
                                },
                            color = if (backgroundRemoved) FruitMint.copy(alpha = 0.15f) else CyberGreen.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (backgroundRemoved) FruitMint else CyberGreen.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isRemovingBg) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = CyberGreen
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (backgroundRemoved) Icons.Default.RestartAlt else Icons.Default.AutoFixHigh,
                                        contentDescription = null,
                                        tint = if (backgroundRemoved) FruitMint else CyberGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (backgroundRemoved) "Restaurar fondo" else "✂️ Quitar fondo IA",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (backgroundRemoved) FruitMint else CyberGreen
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CyberCardBorder)
                        ) {
                            Text("Cambiar foto", fontSize = 13.sp, color = TextSecondaryCyber)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Emoji Selection
                Text(
                    text = "Selecciona un emoji para el sticker",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimaryCyber,
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(emojiList) { emoji ->
                        val isSelected = emoji == selectedEmoji
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) CyberGreen.copy(alpha = 0.25f) else CyberSurface
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) CyberGreen else CyberCardBorder,
                                    shape = CircleShape
                                )
                                .clickable { selectedEmoji = emoji },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Save button
                Button(
                    onClick = {
                        val uri = selectedImageUri ?: return@Button
                        isProcessing = true
                        scope.launch {
                            val tempFile = File(context.cacheDir, "temp_static_${System.currentTimeMillis()}.webp")
                            val success = if (processedBitmap != null) {
                                ImageProcessor.saveBitmapAsWebP(processedBitmap!!, tempFile)
                            } else {
                                ImageProcessor.processImageToStickerWebP(
                                    context = context,
                                    imageUri = uri,
                                    outputFile = tempFile
                                )
                            }
                            if (success) {
                                repository.addExistingStickerFile(
                                    packIdentifier = packId,
                                    sourceFile = tempFile,
                                    emojis = listOf(selectedEmoji)
                                )
                                tempFile.delete()
                                Toast.makeText(context, "¡Sticker añadido al pack! ⚡", Toast.LENGTH_SHORT).show()
                                onNavigateBack()
                            } else {
                                isProcessing = false
                                Toast.makeText(context, "Error al procesar la imagen", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = selectedImageUri != null && !isProcessing && !isRemovingBg,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberGreen,
                        contentColor = CyberBlack
                    )
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar Sticker", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
            }
        }
    }
}
