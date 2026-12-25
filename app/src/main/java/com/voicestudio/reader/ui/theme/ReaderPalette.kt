package com.voicestudio.reader.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicestudio.reader.model.ReaderThemeMode

@Immutable
data class ReaderPalette(
    val isDark: Boolean,
    val background: Color,
    val elevated: Color,
    val surfaceGlass: Color,
    val surfacePill: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentOnAccent: Color,
    val accentSoft: Color,
    val accentGlow: Color,
    val accentSecondary: Color,
    val accentSecondarySoft: Color,
    val sentenceHighlight: Color,
    val sentenceHighlightBorder: Color,
    val wordHighlight: Color,
    val success: Color,
    val danger: Color
)

val MidnightPalette = ReaderPalette(
    isDark = true,
    background = Color(0xFF080A11),
    elevated = Color(0xFF111522),
    surfaceGlass = Color(0xFA101420),
    surfacePill = Color(0xFF181D2E),
    border = Color(0x18FFFFFF),
    borderStrong = Color(0x2BFFFFFF),
    textPrimary = Color(0xFFF0F3FA),
    textSecondary = Color(0xFF9EA8C0),
    textMuted = Color(0xFF6B758C),
    accent = Color(0xFFE9AA4C),
    accentOnAccent = Color(0xFF0B0D14),
    accentSoft = Color(0x26E9AA4C),
    accentGlow = Color(0x66E9AA4C),
    accentSecondary = Color(0xFF6E8FFF),
    accentSecondarySoft = Color(0x266E8FFF),
    sentenceHighlight = Color(0x22E9AA4C),
    sentenceHighlightBorder = Color(0x99E9AA4C),
    wordHighlight = Color(0x55E9AA4C),
    success = Color(0xFF34D399),
    danger = Color(0xFFF87171)
)

val PaperPalette = ReaderPalette(
    isDark = false,
    background = Color(0xFFFAF8F4),
    elevated = Color(0xFFFFFFFF),
    surfaceGlass = Color(0xFAFAF8F4),
    surfacePill = Color(0xFFF1EDE4),
    border = Color(0x181A1D24),
    borderStrong = Color(0x2C1A1D24),
    textPrimary = Color(0xFF181B22),
    textSecondary = Color(0xFF4E5666),
    textMuted = Color(0xFF818A9A),
    accent = Color(0xFFC27414),
    accentOnAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x1FC27414),
    accentGlow = Color(0x47C27414),
    accentSecondary = Color(0xFF2E5BCC),
    accentSecondarySoft = Color(0x1A2E5BCC),
    sentenceHighlight = Color(0x24E8A849),
    sentenceHighlightBorder = Color(0xB3C27414),
    wordHighlight = Color(0x45E8A849),
    success = Color(0xFF059669),
    danger = Color(0xFFDC2626)
)

val SepiaPalette = ReaderPalette(
    isDark = false,
    background = Color(0xFFF3EBD7),
    elevated = Color(0xFFEBE0C5),
    surfaceGlass = Color(0xFAF3EBD7),
    surfacePill = Color(0xFFE3D5B6),
    border = Color(0x223B2F23),
    borderStrong = Color(0x383B2F23),
    textPrimary = Color(0xFF31251A),
    textSecondary = Color(0xFF63503E),
    textMuted = Color(0xFF8F7B65),
    accent = Color(0xFFB35A1B),
    accentOnAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x24B35A1B),
    accentGlow = Color(0x4DB35A1B),
    accentSecondary = Color(0xFF3E695B),
    accentSecondarySoft = Color(0x1F3E695B),
    sentenceHighlight = Color(0x21B35A1B),
    sentenceHighlightBorder = Color(0xA6B35A1B),
    wordHighlight = Color(0x40B35A1B),
    success = Color(0xFF2B7A58),
    danger = Color(0xFFB9382C)
)

fun paletteFor(mode: ReaderThemeMode): ReaderPalette = when (mode) {
    ReaderThemeMode.MIDNIGHT -> MidnightPalette
    ReaderThemeMode.PAPER -> PaperPalette
    ReaderThemeMode.SEPIA -> SepiaPalette
}

val LocalReaderPalette = staticCompositionLocalOf { MidnightPalette }

private val ThemeEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val THEME_ANIM_MS = 320

private val ReaderShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

private val ReaderTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 17.5.sp,
        lineHeight = 28.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun VoiceReaderTheme(
    mode: ReaderThemeMode,
    content: @Composable () -> Unit
) {
    val target = paletteFor(mode)
    val spec = tween<Color>(durationMillis = THEME_ANIM_MS, easing = ThemeEasing)

    val animated = ReaderPalette(
        isDark = target.isDark,
        background = animateColorAsState(target.background, spec, label = "bg").value,
        elevated = animateColorAsState(target.elevated, spec, label = "elevated").value,
        surfaceGlass = animateColorAsState(target.surfaceGlass, spec, label = "surfaceGlass").value,
        surfacePill = animateColorAsState(target.surfacePill, spec, label = "surfacePill").value,
        border = animateColorAsState(target.border, spec, label = "border").value,
        borderStrong = animateColorAsState(target.borderStrong, spec, label = "borderStrong").value,
        textPrimary = animateColorAsState(target.textPrimary, spec, label = "textPrimary").value,
        textSecondary = animateColorAsState(target.textSecondary, spec, label = "textSecondary").value,
        textMuted = animateColorAsState(target.textMuted, spec, label = "textMuted").value,
        accent = animateColorAsState(target.accent, spec, label = "accent").value,
        accentOnAccent = animateColorAsState(target.accentOnAccent, spec, label = "accentOnAccent").value,
        accentSoft = animateColorAsState(target.accentSoft, spec, label = "accentSoft").value,
        accentGlow = animateColorAsState(target.accentGlow, spec, label = "accentGlow").value,
        accentSecondary = animateColorAsState(target.accentSecondary, spec, label = "accentSecondary").value,
        accentSecondarySoft = animateColorAsState(target.accentSecondarySoft, spec, label = "accentSecondarySoft").value,
        sentenceHighlight = animateColorAsState(target.sentenceHighlight, spec, label = "sentenceHighlight").value,
        sentenceHighlightBorder = animateColorAsState(target.sentenceHighlightBorder, spec, label = "sentenceBorder").value,
        wordHighlight = animateColorAsState(target.wordHighlight, spec, label = "wordHighlight").value,
        success = animateColorAsState(target.success, spec, label = "success").value,
        danger = animateColorAsState(target.danger, spec, label = "danger").value
    )

    val colorScheme = if (target.isDark) {
        darkColorScheme(
            primary = animated.accent,
            onPrimary = animated.accentOnAccent,
            secondary = animated.accentSecondary,
            background = animated.background,
            surface = animated.elevated,
            onBackground = animated.textPrimary,
            onSurface = animated.textPrimary,
            error = animated.danger
        )
    } else {
        lightColorScheme(
            primary = animated.accent,
            onPrimary = animated.accentOnAccent,
            secondary = animated.accentSecondary,
            background = animated.background,
            surface = animated.elevated,
            onBackground = animated.textPrimary,
            onSurface = animated.textPrimary,
            error = animated.danger
        )
    }

    CompositionLocalProvider(LocalReaderPalette provides animated) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = ReaderShapes,
            typography = ReaderTypography,
            content = content
        )
    }
}
