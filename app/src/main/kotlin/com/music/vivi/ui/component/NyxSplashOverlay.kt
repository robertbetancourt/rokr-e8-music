/**
 * Nyx Music — Silky Delta-Clamped Animated Equalizer Splash Overlay
 * Licensed under GPL-3.0
 */

package com.music.vivi.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import kotlinx.coroutines.launch
import kotlin.math.sin

private val SplashObsidian = Color(0xFF08080C)
private val SplashBarColors = listOf(
    Color(0xFF22D3EE), // Mokka Voltio (Cyan)
    Color(0xFF5B8CFF), // Mokka Cobalto
    Color(0xFF7C5CFF), // Mokka Ambient Violet
    Color(0xFFA855F7), // Mokka Amatista
    Color(0xFFFF5FC8), // Mokka Chicle (Neon Pink)
)
private val StaticHeights = floatArrayOf(0.32f, 0.70f, 1.0f, 0.64f, 0.28f)

@Composable
fun NyxSplashOverlay(
    durationMillis: Long = 950L
) {
    var finished by remember { mutableStateOf(false) }
    if (finished) return

    val overlayAlpha = remember { Animatable(1f) }
    val waveAmplitude = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    var phase by remember { mutableFloatStateOf(0f) }

    // Delta-clamped frame clock: prevents jumps/glitches if cold-boot frames hitch
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (!finished) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceAtMost(0.032f)
                    phase += dtSec * 6.8f
                }
                lastNanos = now
            }
        }
    }

    // Coordinated entrance, smooth dance, and silky GPU fade-out
    LaunchedEffect(Unit) {
        // Wait briefly for initial composition to settle before starting motion
        delay(80L)
        launch {
            waveAmplitude.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(100L)
            textAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
            )
        }
        delay(durationMillis)
        launch {
            waveAmplitude.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        }
        overlayAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
        )
        finished = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(999f)
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(SplashObsidian),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Single lightweight GPU-friendly Canvas for halo + 5 slim animated neon bars
            Canvas(modifier = Modifier.size(width = 180.dp, height = 140.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val amp = waveAmplitude.value

                // Subtle localized ambient glow (cheap to draw, no full-screen overdraw)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x487C5CFF),
                            Color(0x1AFF5FC8),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension * (0.48f + 0.04f * amp)
                    ),
                    radius = size.minDimension * 0.52f,
                    center = center
                )

                val barCount = 5
                val barWidth = 6.5.dp.toPx()
                val gap = 12.dp.toPx()
                val totalWidth = barCount * barWidth + (barCount - 1) * gap
                val startX = (size.width - totalWidth) / 2f
                val maxBarHeight = 76.dp.toPx()

                for (i in 0 until barCount) {
                    val base = StaticHeights[i]
                    val osc = sin(phase + i * 0.95f) * 0.24f * amp
                    val frac = (base + osc).coerceIn(0.20f, 1.0f)
                    val h = maxBarHeight * frac
                    val x = startX + i * (barWidth + gap)
                    val topY = center.y - h / 2f
                    val barColor = SplashBarColors[i]

                    // Soft neon glow capsule
                    drawRoundRect(
                        color = barColor.copy(alpha = 0.22f),
                        topLeft = Offset(x - 2.dp.toPx(), topY - 2.dp.toPx()),
                        size = Size(barWidth + 4.dp.toPx(), h + 4.dp.toPx()),
                        cornerRadius = CornerRadius(barWidth, barWidth)
                    )

                    // Crisp slim neon bar
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFEDF2F5).copy(alpha = 0.90f),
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

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "NYX",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 9.sp
                ),
                color = Color(0xFFEDF2F5),
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = (1f - textAlpha.value) * 10f
                }
            )
        }
    }
}
