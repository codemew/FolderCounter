package com.codemew.foldercounter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object FoldColors {
    val Fold = Color(0xFFB69CFF)
    val Unfold = Color(0xFF6FE3F5)
    val Positive = Color(0xFF7CF2B0)
    val Danger = Color(0xFFFF8A9A)
    val Idle = Color(0xFF8A8FA3)

    val TextPrimary = Color.White
    val TextSecondary = Color.White.copy(alpha = 0.72f)
    val TextTertiary = Color.White.copy(alpha = 0.50f)

    val Deep = Color(0xFF070A16)
    val Surface = Color(0xFF181B2C)
    val Hairline = Color.White.copy(alpha = 0.08f)
}

object FoldType {
    /** Big counters: light weight, tight tracking and tabular digits so numbers don't jiggle while counting. */
    val Display = TextStyle(
        fontSize = 44.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-1.5).sp,
        lineHeight = 48.sp,
        fontFeatureSettings = "tnum",
        color = FoldColors.TextPrimary,
    )

    val Number = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
        color = FoldColors.TextPrimary,
    )

    val Label = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.4.sp,
        color = FoldColors.TextSecondary,
    )

    val Body = TextStyle(fontSize = 14.sp, color = FoldColors.TextPrimary)

    val Caption = TextStyle(fontSize = 12.sp, color = FoldColors.TextTertiary)
}

private val colors = darkColorScheme(
    primary = FoldColors.Unfold,
    onPrimary = FoldColors.Deep,
    secondary = FoldColors.Fold,
    onSecondary = FoldColors.Deep,
    background = Color.Transparent,
    onBackground = FoldColors.TextPrimary,
    surface = FoldColors.Surface,
    onSurface = FoldColors.TextPrimary,
    onSurfaceVariant = FoldColors.TextSecondary,
    surfaceContainerHigh = FoldColors.Surface,
    surfaceContainerHighest = Color(0xFF23273B),
    outline = Color.White.copy(alpha = 0.18f),
    error = FoldColors.Danger,
)

@Composable
fun FoldCounterTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = Typography(), content = content)
}
