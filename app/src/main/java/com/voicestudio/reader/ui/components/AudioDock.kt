package com.voicestudio.reader.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicestudio.reader.model.TtsEngineMode
import com.voicestudio.reader.ui.theme.LocalReaderPalette
import java.util.Locale

@Composable
fun AudioDock(
    engineMode: TtsEngineMode,
    voiceLabel: String,
    moodLabel: String,
    paragraphIndex: Int,
    paragraphCount: Int,
    activeBatchRange: Pair<Int, Int>? = null,
    isPlaying: Boolean,
    isLoadingAudio: Boolean,
    expressiveMode: Boolean,
    liveTranslateEnabled: Boolean,
    playbackSpeed: Float,
    sleepTimerBadge: String? = null,
    progress: Float,
    positionMs: Int,
    durationMs: Int,
    onPlayPause: () -> Unit,
    onPrevParagraph: () -> Unit,
    onNextParagraph: () -> Unit,
    onSeek: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleExpressive: () -> Unit,
    onToggleTranslate: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val haptic = LocalHapticFeedback.current
    val activeAccent by animateColorAsState(
        targetValue = if (engineMode == TtsEngineMode.GEMINI_TTS) palette.accentSecondary else palette.accent,
        animationSpec = tween(280, easing = VoiceReaderEasing),
        label = "dockAccent"
    )
    val secondaryAccent = if (engineMode == TtsEngineMode.GEMINI_TTS) palette.accent else palette.accentSecondary
    val onAccentColor = if (engineMode == TtsEngineMode.GEMINI_TTS) Color.White else palette.accentOnAccent

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        shape = RoundedCornerShape(24.dp),
        color = palette.surfaceGlass,
        border = BorderStroke(1.dp, palette.borderStrong),
        shadowElevation = if (palette.isDark) 20.dp else 10.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
        ) {
            // Subtle 120 FPS harmonic ribbon behind top half of dock
            LivingAudioRibbon(
                isPlaying = isPlaying,
                isLoading = isLoadingAudio,
                accent = activeAccent,
                secondary = secondaryAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .align(Alignment.TopCenter)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
            // Top Status Row: Waveform + Engine/Voice/Mood + Paragraph Counter
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedWaveformBars(
                        isPlaying = isPlaying,
                        barColor = activeAccent,
                        modifier = Modifier.padding(end = 9.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${engineMode.shortLabelTr} · $voiceLabel",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val isBatch = activeBatchRange != null && activeBatchRange.second > activeBatchRange.first
                        val statusText = when {
                            isLoadingAudio && isBatch -> "Gemini 3.8 blok hazırlıyor…"
                            isLoadingAudio -> "Gemini 3.8 ses hazırlıyor…"
                            isPlaying && isBatch -> "Toplu Blok (1 istek) · $moodLabel"
                            isPlaying -> moodLabel
                            else -> "Hazır · Dokun ve dinle"
                        }
                        Text(
                            text = statusText,
                            color = if (isLoadingAudio || isPlaying) activeAccent else palette.textMuted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!sleepTimerBadge.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(activeAccent.copy(alpha = 0.16f))
                                .border(1.dp, activeAccent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = sleepTimerBadge,
                                color = activeAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    SpeedPill(
                        speed = playbackSpeed,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCycleSpeed()
                        }
                    )
                    val isBatch = activeBatchRange != null && activeBatchRange.second > activeBatchRange.first
                    val counterLabel = if (isBatch) {
                        "P${activeBatchRange!!.first + 1}–${activeBatchRange.second + 1}/$paragraphCount"
                    } else {
                        "P${paragraphIndex + 1}/$paragraphCount"
                    }
                    AnimatedContent(
                        targetState = counterLabel,
                        transitionSpec = { ReaderMotion.counterTransform() },
                        label = "pCounter"
                    ) { label ->
                        Text(
                            text = label,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Scrubbable Progress Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
            ) {
                Text(
                    text = formatTime(positionMs),
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Slider(
                    value = progress.coerceIn(0f, 1f),
                    onValueChange = onSeek,
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                        .padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = activeAccent,
                        activeTrackColor = activeAccent,
                        inactiveTrackColor = palette.borderStrong
                    )
                )
                Text(
                    text = formatTime(durationMs),
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Controls Row: Opposite-corner layout (Left: İfade, Center: Transport, Right: TR)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT CORNER
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    ExpressiveChip(
                        enabled = expressiveMode,
                        accent = activeAccent,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleExpressive()
                        }
                    )
                }

                // CENTER TRANSPORT (mathematically centered)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BouncyIconCircle(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPrevParagraph()
                        },
                        sizeDp = 38
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Önceki paragraf",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    BreathingPlayButton(
                        isPlaying = isPlaying,
                        isLoading = isLoadingAudio,
                        accent = activeAccent,
                        onAccent = onAccentColor,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlayPause()
                        }
                    )

                    BouncyIconCircle(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNextParagraph()
                        },
                        sizeDp = 38
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Sonraki paragraf",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }

                // RIGHT CORNER
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    TranslatePill(
                        enabled = liveTranslateEnabled,
                        accent = activeAccent,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleTranslate()
                        }
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun BreathingPlayButton(
    isPlaying: Boolean,
    isLoading: Boolean,
    accent: Color,
    onAccent: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cornerRadius by animateDpAsState(
        targetValue = if (isPlaying || isLoading) 14.dp else 23.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "playMorphCorner"
    )
    val transition = rememberInfiniteTransition(label = "sonar")
    val ring1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonar1"
    )
    val ring2 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, delayMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonar2"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(58.dp)
            .drawBehind {
                if (isPlaying || isLoading) {
                    val baseR = size.minDimension * 0.38f
                    val maxExtra = size.minDimension * 0.28f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = accent.copy(alpha = (1f - ring1) * 0.32f),
                        radius = baseR + ring1 * maxExtra,
                        center = c
                    )
                    drawCircle(
                        color = accent.copy(alpha = (1f - ring2) * 0.28f),
                        radius = baseR + ring2 * maxExtra,
                        center = c
                    )
                }
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(46.dp)
                .pressBounce(interactionSource, pressedScale = 0.87f)
                .clip(RoundedCornerShape(cornerRadius))
                .background(accent)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = onAccent,
                    strokeWidth = 2.4.dp
                )
            } else {
                AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = {
                        (scaleIn(tween(180)) + fadeIn(tween(160)))
                            .togetherWith(scaleOut(tween(140)) + fadeOut(tween(120)))
                    },
                    label = "playIcon"
                ) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Duraklat" else "Oynat",
                        tint = onAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BouncyIconCircle(
    onClick: () -> Unit,
    sizeDp: Int,
    bordered: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = LocalReaderPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .pressBounce(interactionSource, pressedScale = 0.86f)
            .clip(CircleShape)
            .then(
                if (bordered) {
                    Modifier
                        .background(palette.surfacePill)
                        .border(1.dp, palette.borderStrong, CircleShape)
                } else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        content()
    }
}

@Composable
private fun ExpressiveChip(
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "shift"
    )
    val borderColor by animateColorAsState(
        targetValue = if (enabled) accent.copy(alpha = 0.65f) else palette.borderStrong,
        label = "exprBorder"
    )
    val tint by animateColorAsState(
        targetValue = if (enabled) accent else palette.textMuted,
        label = "exprTint"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .pressBounce(interactionSource, pressedScale = 0.90f)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (enabled) {
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.14f),
                            accent.copy(alpha = 0.30f),
                            accent.copy(alpha = 0.14f)
                        ),
                        start = Offset(shift * 110f, 0f),
                        end = Offset(shift * 110f + 80f, 32f)
                    )
                } else {
                    Brush.linearGradient(listOf(palette.surfacePill, palette.surfacePill))
                }
            )
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = "İfadeli anlatım",
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = "İfade",
            color = tint,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SpeedPill(
    speed: Float,
    onClick: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressBounce(interactionSource, pressedScale = 0.90f)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfacePill)
            .border(1.dp, palette.borderStrong, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        AnimatedContent(
            targetState = String.format(Locale.US, "%.1f×", speed),
            transitionSpec = { ReaderMotion.counterTransform() },
            label = "speedRoll"
        ) { label ->
            Text(
                text = label,
                color = palette.textPrimary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun TranslatePill(
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (enabled) accent.copy(alpha = 0.18f) else palette.surfacePill,
        label = "trBg"
    )
    val tint by animateColorAsState(
        targetValue = if (enabled) accent else palette.textMuted,
        label = "trTint"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .pressBounce(interactionSource, pressedScale = 0.90f)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(
                1.dp,
                if (enabled) accent.copy(alpha = 0.6f) else palette.borderStrong,
                RoundedCornerShape(10.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Translate,
            contentDescription = "Türkçe çeviri",
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = "TR",
            color = tint,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun formatTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%d:%02d", m, s)
}
