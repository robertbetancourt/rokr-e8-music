/**
 * Nyx Music — Fluid Animated Equalizer Splash Overlay
 * Licensed under GPL-3.0
 */

package com.music.vivi.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private val SplashObsidian = Color(0xFF08080C)
private val SplashBarColors = listOf(
    Color(0xFF22D3EE), // Mokka Voltio (Cyan)
    Color(0xFF5B8CFF), // Mokka Cobalto
    Color(0xFF7C5CFF), // Mokka Ambient Violet
    Color(0xFFA855F7), // Mokka Amatista
    Color(0xFFFF5FC8), // Mokka Chicle (Neon Pink)
)

@Composable
fun NyxSplashOverlay(
    durationMillis: Long = 1350L
) {
    var visible by remember { mutableStateOf(true) }
    var textVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(180L)
        textVisible = true
        delay(durationMillis)
        visible = false
    }

    val textAlpha by animateFloatAsState(
        targetValue = if (textVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "NyxSplashTextAlpha"
    )
    val textOffsetY by animateFloatAsState(
        targetValue = if (textVisible) 0f else 18f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "NyxSplashTextOffset"
    )

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(420, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 1.08f, animationSpec = tween(420, easing = FastOutSlowInEasing)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(999f)
    ) {
        val infinite = rememberInfiniteTransition(label = "NyxEqualizerWave")
        val phase by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "NyxWavePhase"
        )
        val haloPulse by infinite.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "NyxHaloPulse"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SplashObsidian),
            contentAlignment = Alignment.Center
        ) {
            // Ambient Mokka radial glow
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension * 0.44f * haloPulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x557C5CFF),
                            Color(0x22FF5FC8),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Fluid 5-bar slim neon equalizer animation
                Canvas(modifier = Modifier.size(width = 124.dp, height = 96.dp)) {
                    val barCount = 5
                    val barWidth = 7.dp.toPx()
                    val gap = 15.dp.toPx()
                    val totalWidth = barCount * barWidth + (barCount - 1) * gap
                    val startX = (size.width - totalWidth) / 2f
                    val centerY = size.height / 2f
                    val maxBarHeight = size.height * 0.90f
                    val baseWeights = floatArrayOf(0.46f, 0.78f, 1.0f, 0.76f, 0.48f)

                    for (i in 0 until barCount) {
                        val wave = (sin(phase + i * 0.85f) + 1f) * 0.5f
                        val h = maxBarHeight * (0.28f + 0.72f * baseWeights[i] * (0.42f + 0.58f * wave))
                        val x = startX + i * (barWidth + gap)
                        val topY = centerY - h / 2f
                        val barColor = SplashBarColors[i]

                        // Soft neon glow behind each slim bar
                        drawRoundRect(
                            color = barColor.copy(alpha = 0.28f),
                            topLeft = Offset(x - 2.5.dp.toPx(), topY - 2.5.dp.toPx()),
                            size = Size(barWidth + 5.dp.toPx(), h + 5.dp.toPx()),
                            cornerRadius = CornerRadius(barWidth, barWidth)
                        )

                        // Crisp luminous capsule bar
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFEDF2F5).copy(alpha = 0.92f),
                                    barColor,
                                    barColor.copy(alpha = 0.85f)
                                ),
                                startY = topY,
                                endY = topY + h
                            ),
                            topLeft = Offset(x, topY),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "NYX",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 8.sp
                    ),
                    color = Color(0xFFEDF2F5),
                    modifier = Modifier.graphicsLayer {
                        alpha = textAlpha
                        translationY = textOffsetY
                    }
                )
            }
        }
    }
}
