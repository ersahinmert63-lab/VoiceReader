package com.voicestudio.reader.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.voicestudio.reader.ui.theme.LocalReaderPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val VoiceReaderEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Tactile spring press scale evaluated strictly in the draw/graphicsLayer phase
 * (zero recomposition overhead).
 */
@Composable
fun Modifier.pressBounce(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.92f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pressBounce"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Slowly drifting radial aurora glow for Night mode (drawn purely in drawBehind,
 * zero recomposition per frame).
 */
@Composable
fun MidnightAmbientGlow(
    isGeminiActive: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    if (!palette.isDark) return

    val transition = rememberInfiniteTransition(label = "ambientGlow")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbPhase"
    )

    val primaryOrb = if (isGeminiActive) palette.accentSecondary else palette.accent
    val secondaryOrb = if (isGeminiActive) palette.accent else palette.accentSecondary

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val w = size.width
                val h = size.height
                val p = phase

                val orb1 = Offset(
                    x = w * 0.85f + cos(p) * w * 0.08f,
                    y = h * 0.09f + sin(p) * h * 0.04f
                )
                val r1 = maxOf(w, h) * 0.56f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryOrb.copy(alpha = 0.16f), Color.Transparent),
                        center = orb1,
                        radius = r1
                    ),
                    radius = r1,
                    center = orb1
                )

                val orb2 = Offset(
                    x = w * 0.12f + sin(p) * w * 0.07f,
                    y = h * 0.88f + cos(p) * h * 0.05f
                )
                val r2 = maxOf(w, h) * 0.52f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryOrb.copy(alpha = 0.14f), Color.Transparent),
                        center = orb2,
                        radius = r2
                    ),
                    radius = r2,
                    center = orb2
                )
            }
    )
}

/**
 * 5-bar animated audio equalizer drawn directly in drawBehind for 60+ FPS smoothness.
 */
@Composable
fun AnimatedWaveformBars(
    isPlaying: Boolean,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val bar0 by transition.animateFloat(
        initialValue = 0.25f, targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(460, 0, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b0"
    )
    val bar1 by transition.animateFloat(
        initialValue = 0.35f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(520, 120, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.22f, targetValue = 0.88f,
        animationSpec = infiniteRepeatable(tween(430, 240, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.32f, targetValue = 0.96f,
        animationSpec = infiniteRepeatable(tween(560, 70, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3"
    )
    val bar4 by transition.animateFloat(
        initialValue = 0.20f, targetValue = 0.78f,
        animationSpec = infiniteRepeatable(tween(490, 310, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b4"
    )

    Spacer(
        modifier = modifier
            .width(22.dp)
            .height(18.dp)
            .drawBehind {
                val levels = if (isPlaying) {
                    floatArrayOf(bar0, bar1, bar2, bar3, bar4)
                } else {
                    floatArrayOf(0.28f, 0.45f, 0.32f, 0.50f, 0.26f)
                }
                val barW = 2.6.dp.toPx()
                val gap = (size.width - barW * 5f) / 4f
                val corner = CornerRadius(barW / 2f, barW / 2f)
                val alpha = if (isPlaying) 1f else 0.5f

                for (i in 0 until 5) {
                    val h = (size.height * levels[i]).coerceAtLeast(3.dp.toPx())
                    val x = i * (barW + gap)
                    val y = size.height - h
                    drawRoundRect(
                        color = barColor.copy(alpha = alpha),
                        topLeft = Offset(x, y),
                        size = Size(barW, h),
                        cornerRadius = corner
                    )
                }
            }
    )
}

object ReaderMotion {
    fun sheetEnter(): EnterTransition =
        slideInVertically(tween(340, easing = VoiceReaderEasing)) { it / 4 } +
            fadeIn(tween(220))

    fun sheetExit(): ExitTransition =
        slideOutVertically(tween(260, easing = VoiceReaderEasing)) { it / 4 } +
            fadeOut(tween(180))

    fun sidePanelEnter(): EnterTransition =
        slideInHorizontally(tween(320, easing = VoiceReaderEasing)) { -it } + fadeIn(tween(220))

    fun sidePanelExit(): ExitTransition =
        slideOutHorizontally(tween(260, easing = VoiceReaderEasing)) { -it } + fadeOut(tween(180))

    fun bannerEnter(): EnterTransition =
        slideInVertically(tween(260, easing = VoiceReaderEasing)) { -it } +
            scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.72f)) +
            fadeIn(tween(200))

    fun bannerExit(): ExitTransition =
        slideOutVertically(tween(200)) { -it } + fadeOut(tween(160))

    fun chapterContentTransform(): ContentTransform =
        (fadeIn(tween(300, easing = VoiceReaderEasing)) +
            slideInVertically(tween(300, easing = VoiceReaderEasing)) { it / 28 })
            .togetherWith(
                fadeOut(tween(160)) +
                    slideOutVertically(tween(160)) { -it / 36 }
            )
}
