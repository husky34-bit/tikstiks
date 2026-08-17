package com.tikstick.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.tikstick.app.ui.theme.BubbleCyan
import com.tikstick.app.ui.theme.BubbleGreen
import com.tikstick.app.ui.theme.BubbleLime
import com.tikstick.app.ui.theme.CyberBlack
import com.tikstick.app.ui.theme.CyberDarkBg
import kotlin.math.sin

private data class BubbleSpec(
    val initialXRatio: Float,
    val initialYRatio: Float,
    val radiusPx: Float,
    val color: Color,
    val speedFactor: Float,
    val horizontalWobble: Float
)

@Composable
fun CyberBubbleBackground(
    modifier: Modifier = Modifier,
    bubbleCount: Int = 8,
    content: @Composable () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bubble_anim")

    val animationProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubble_progress"
    )

    val bubbles = remember {
        listOf(
            BubbleSpec(0.15f, 0.85f, 140f, BubbleGreen.copy(alpha = 0.09f), 1.0f, 35f),
            BubbleSpec(0.80f, 0.90f, 180f, BubbleLime.copy(alpha = 0.08f), 0.8f, 45f),
            BubbleSpec(0.45f, 0.70f, 90f, BubbleCyan.copy(alpha = 0.07f), 1.2f, 25f),
            BubbleSpec(0.85f, 0.35f, 120f, BubbleGreen.copy(alpha = 0.08f), 0.9f, 30f),
            BubbleSpec(0.10f, 0.25f, 160f, BubbleLime.copy(alpha = 0.07f), 0.7f, 40f),
            BubbleSpec(0.60f, 0.15f, 100f, BubbleCyan.copy(alpha = 0.06f), 1.1f, 20f),
            BubbleSpec(0.30f, 0.50f, 70f, BubbleGreen.copy(alpha = 0.08f), 1.3f, 15f),
            BubbleSpec(0.70f, 0.65f, 130f, BubbleLime.copy(alpha = 0.07f), 0.95f, 35f)
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Base dark gradient
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // Background Deep Black with Cyber Green Glow gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        CyberDarkBg,
                        CyberBlack,
                        Color(0xFF07110B)
                    )
                )
            )

            // Draw floating glowing fruity bubbles
            for (bubble in bubbles) {
                val cycle = (animationProgress * bubble.speedFactor + bubble.initialYRatio) % 1f
                val y = height * (1f - cycle)
                val wobble = sin((animationProgress * 6.28f * bubble.speedFactor) + bubble.initialXRatio * 10f) * bubble.horizontalWobble
                val x = (width * bubble.initialXRatio) + wobble

                // Inner radial glow for futuristic bubble effect
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            bubble.color.copy(alpha = bubble.color.alpha * 1.5f),
                            bubble.color,
                            Color.Transparent
                        ),
                        center = Offset(x, y),
                        radius = bubble.radiusPx
                    ),
                    radius = bubble.radiusPx,
                    center = Offset(x, y)
                )

                // Delicate outer bubble ring
                drawCircle(
                    color = bubble.color.copy(alpha = bubble.color.alpha * 2.2f),
                    radius = bubble.radiusPx * 0.95f,
                    center = Offset(x, y),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
                )
            }
        }

        // Screen content on top of glowing bubble background
        content()
    }
}
