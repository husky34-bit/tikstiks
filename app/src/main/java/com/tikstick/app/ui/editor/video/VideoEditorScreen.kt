package com.tikstick.app.ui.editor.video

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.tikstick.app.TikStickApplication
import com.tikstick.app.core.media.VideoProcessor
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
import com.tikstick.app.ui.theme.TextPrimaryCyber
import com.tikstick.app.ui.theme.TextSecondaryCyber
import com.tikstick.app.ui.theme.WhatsAppGreen
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun VideoEditorScreen(
    packId: String,
    initialVideoUri: String?,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = TikStickApplication.instance.stickerPackRepository
    val scope = rememberCoroutineScope()

    var selectedVideoUri by remember {
        mutableStateOf(initialVideoUri?.let { Uri.parse(it) })
    }

    var totalDurationMs by remember { mutableFloatStateOf(3000f) }
    var startMs by remember { mutableFloatStateOf(0f) }
    var endMs by remember { mutableFloatStateOf(2500f) }
    var selectedFps by remember { mutableIntStateOf(12) }
    var isConverting by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedVideoUri = uri
        }
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    LaunchedEffect(selectedVideoUri) {
        val uri = selectedVideoUri ?: return@LaunchedEffect
        val info = VideoProcessor.getVideoInfo(context, uri)
        if (info != null && info.durationMs > 0) {
            totalDurationMs = info.durationMs.toFloat()
            startMs = 0f
            endMs = minOf(3000f, totalDurationMs)
        }

        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.play()
    }

    // Clip loop playback to selected range
    LaunchedEffect(startMs, endMs) {
        exoPlayer.seekTo(startMs.toLong())
    }

    val currentDurationSec = (endMs - startMs) / 1000f
    val estimatedKb = (currentDurationSec * selectedFps * 12).toInt().coerceIn(80, 480)

    Scaffold(
        topBar = {
            TikStickTopBar(
                title = "Editor de Video a Sticker",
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
                // Video Preview Area (1:1 aspect ratio square)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .border(2.dp, CyberCardBorder, RoundedCornerShape(24.dp))
                        .clickable {
                            if (selectedVideoUri == null) {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            }
                        },
                    colors = CardDefaults.cardColors(containerColor = CyberSurface)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedVideoUri != null) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        player = exoPlayer
                                        useController = false
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VideoLibrary,
                                    contentDescription = null,
                                    tint = CyberGreen,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Toca para elegir un video",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimaryCyber
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Recorta hasta 3 segundos para WhatsApp",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondaryCyber
                                )
                            }
                        }

                        if (isConverting) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(CyberBlack.copy(alpha = 0.85f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    CircularProgressIndicator(color = CyberGreen, modifier = Modifier.size(48.dp))
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "Creando Sticker WebP animado...",
                                        style = MaterialTheme.typography.titleMedium.copy(color = TextPrimaryCyber, fontWeight = FontWeight.Bold)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape),
                                        color = FruitLime,
                                        trackColor = CyberSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Time Scrubber / Range Slider
                if (selectedVideoUri != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Recorte de Tiempo",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimaryCyber
                        )
                        Text(
                            text = String.format(Locale.getDefault(), "%.1fs (máx 3.0s)", currentDurationSec),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = if (currentDurationSec <= 3.0f) CyberGreen else FruitLime,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    RangeSlider(
                        value = startMs..endMs,
                        onValueChange = { range ->
                            val duration = range.endInclusive - range.start
                            if (duration in 400f..3100f) {
                                startMs = range.start
                                endMs = range.endInclusive
                            } else if (duration < 400f) {
                                startMs = range.start
                                endMs = (range.start + 400f).coerceAtMost(totalDurationMs)
                            } else {
                                startMs = range.start
                                endMs = (range.start + 3000f).coerceAtMost(totalDurationMs)
                            }
                        },
                        valueRange = 0f..totalDurationMs.coerceAtLeast(1000f),
                        colors = SliderDefaults.colors(
                            thumbColor = CyberGreen,
                            activeTrackColor = CyberGreen,
                            inactiveTrackColor = CyberCardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // FPS selector & Estimated weight
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 12, 15).forEach { fps ->
                                FilterChip(
                                    selected = selectedFps == fps,
                                    onClick = { selectedFps = fps },
                                    label = { Text("${fps} FPS", fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyberGreen.copy(alpha = 0.25f),
                                        selectedLabelColor = CyberGreen,
                                        containerColor = CyberSurfaceVariant,
                                        labelColor = TextSecondaryCyber
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selectedFps == fps,
                                        borderColor = if (selectedFps == fps) CyberGreen else CyberCardBorder
                                    )
                                )
                            }
                        }

                        Text(
                            text = "Est. ~$estimatedKb KB (<500KB)",
                            style = MaterialTheme.typography.labelSmall.copy(color = CyberGreen, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyberCardBorder)
                    ) {
                        Text("Cambiar Video", color = TextSecondaryCyber)
                    }

                    Button(
                        onClick = {
                            val uri = selectedVideoUri ?: return@Button
                            isConverting = true
                            progress = 0f
                            exoPlayer.pause()

                            scope.launch {
                                val tempFile = File(context.cacheDir, "anim_${System.currentTimeMillis()}.webp")
                                val success = VideoProcessor.convertVideoToAnimatedWebp(
                                    context = context,
                                    videoUri = uri,
                                    outputFile = tempFile,
                                    startMs = startMs.toLong(),
                                    endMs = endMs.toLong(),
                                    fps = selectedFps,
                                    onProgress = { p -> progress = p }
                                )

                                if (success) {
                                    repository.addExistingStickerFile(
                                        packIdentifier = packId,
                                        sourceFile = tempFile,
                                        emojis = listOf("🎬"),
                                        isAnimated = true
                                    )
                                    tempFile.delete()
                                    Toast.makeText(context, "¡Sticker animado añadido al pack! ⚡", Toast.LENGTH_SHORT).show()
                                    onNavigateBack()
                                } else {
                                    isConverting = false
                                    Toast.makeText(context, "Error al procesar el video a WebP", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = selectedVideoUri != null && !isConverting,
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyberGreen,
                            contentColor = CyberBlack
                        )
                    ) {
                        Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Crear Sticker", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
