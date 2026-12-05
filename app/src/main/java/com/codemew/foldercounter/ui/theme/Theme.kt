package com.codemew.foldercounter.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.codemew.foldercounter.appearance.ColorTheme
import com.codemew.foldercounter.appearance.GlassLevels

/** The active colour theme plus the glass transparency, resolved to Compose colours. */
@Immutable
class FoldPalette(
    val fold: Color,
    val unfold: Color,
    val glass: Color,
    val deep: Color,
    /** 0 (frosted) to 1 (clear glass). */
    val transparency: Float,
) {
    /** Opaque panel colour for dialogs, which open in their own window with nothing behind them to blur. */
    val surface: Color = lerp(glass, Color.White, 0.07f)
}

/** Aurora, the default theme, for previews and anything drawn outside [FoldCounterTheme]. */
private val DefaultPalette = FoldPalette(
    fold = Color(0xFFB69CFF),
    unfold = Color(0xFF6FE3F5),
    glass = Color(0xFF1B1F38),
    deep = Color(0xFF070A16),
    transparency = GlassLevels.DEFAULT_TRANSPARENCY,
)

val LocalPalette = compositionLocalOf { DefaultPalette }

object FoldColors {
    val Fold: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.fold
    val Unfold: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.unfold
    val Deep: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.deep
    val Surface: Color
        @Composable @ReadOnlyComposable get() = LocalPalette.current.surface

    val Positive = Color(0xFF7CF2B0)
    val Danger = Color(0xFFFF8A9A)
    val Idle = Color(0xFF8A8FA3)

    val TextPrimary = Color.White
    val TextSecondary = Color.White.copy(alpha = 0.72f)
    val TextTertiary = Color.White.copy(alpha = 0.50f)

    val Hairline = Color.White.copy(alpha = 0.08f)
}

/** Keeps white text legible when the glass is turned nearly clear over a bright wallpaper. */
private val TextShadow = Shadow(color = Color.Black.copy(alpha = 0.28f), offset = Offset(0f, 1f), blurRadius = 6f)

object FoldType {
    /** Big counters: light weight, tight tracking and tabular digits so numbers don't jiggle while counting. */
    val Display = TextStyle(
        fontSize = 44.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-1.5).sp,
        lineHeight = 48.sp,
        fontFeatureSettings = "tnum",
        color = FoldColors.TextPrimary,
        shadow = TextShadow,
    )

    val Number = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
        color = FoldColors.TextPrimary,
        shadow = TextShadow,
    )

    val Label = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.4.sp,
        color = FoldColors.TextSecondary,
        shadow = TextShadow,
    )

    val Body = TextStyle(fontSize = 14.sp, color = FoldColors.TextPrimary, shadow = TextShadow)

    val Caption = TextStyle(fontSize = 12.sp, color = FoldColors.TextTertiary, shadow = TextShadow)
}

/** Text drawn without an explicit style (Material's default is bodyLarge) gets the same shadow. */
private val FoldTypography = Typography().let { base ->
    base.copy(bodyLarge = base.bodyLarge.copy(shadow = TextShadow))
}

@Composable
fun FoldCounterTheme(
    theme: ColorTheme = ColorTheme.Default,
    transparency: Float = GlassLevels.DEFAULT_TRANSPARENCY,
    content: @Composable () -> Unit,
) {
    // Switching themes cross-fades every colour instead of snapping.
    val spec = tween<Color>(durationMillis = 450)
    val fold by animateColorAsState(colorResource(theme.fold), spec, label = "fold")
    val unfold by animateColorAsState(colorResource(theme.unfold), spec, label = "unfold")
    val glass by animateColorAsState(colorResource(theme.glass), spec, label = "glass")
    val deep by animateColorAsState(colorResource(theme.deep), spec, label = "deep")

    val palette = remember(fold, unfold, glass, deep, transparency) {
        FoldPalette(fold, unfold, glass, deep, transparency)
    }
    val scheme = remember(fold, unfold, palette.surface, deep) {
        darkColorScheme(
            primary = unfold,
            onPrimary = deep,
            secondary = fold,
            onSecondary = deep,
            background = Color.Transparent,
            onBackground = FoldColors.TextPrimary,
            surface = palette.surface,
            onSurface = FoldColors.TextPrimary,
            onSurfaceVariant = FoldColors.TextSecondary,
            surfaceContainerHigh = palette.surface,
            surfaceContainerHighest = lerp(palette.surface, Color.White, 0.06f),
            outline = Color.White.copy(alpha = 0.18f),
            error = FoldColors.Danger,
        )
    }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = FoldTypography, content = content)
    }
}
