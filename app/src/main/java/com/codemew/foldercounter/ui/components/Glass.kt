package com.codemew.foldercounter.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codemew.foldercounter.ui.theme.FoldColors
import com.codemew.foldercounter.ui.theme.FoldType

private val CardShape = RoundedCornerShape(28.dp)

private val GlassFill = Brush.linearGradient(
    listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.045f)),
)

/** Light catching the top-left edge and fading out: the classic frosted-glass rim. */
private val GlassRim = Brush.linearGradient(
    listOf(
        Color.White.copy(alpha = 0.34f),
        Color.White.copy(alpha = 0.06f),
        Color.White.copy(alpha = 0.04f),
        Color.White.copy(alpha = 0.16f),
    ),
)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(GlassFill)
            .border(1.dp, GlassRim, CardShape)
            .padding(contentPadding),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

/**
 * Sits between the blurred home screen and the cards: a tint for contrast plus two soft colour glows.
 * Without compositor blur (battery saver, older devices) the tint gets much denser so text stays readable.
 */
@Composable
fun GlassBackdrop(blurEnabled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(FoldColors.Deep.copy(alpha = if (blurEnabled) 0.42f else 0.90f))
        val r1 = size.maxDimension * 0.65f
        val c1 = Offset(size.width * 0.05f, size.height * 0.02f)
        drawCircle(
            Brush.radialGradient(listOf(FoldColors.Fold.copy(alpha = 0.30f), Color.Transparent), c1, r1),
            r1,
            c1,
        )
        val r2 = size.maxDimension * 0.6f
        val c2 = Offset(size.width * 1.0f, size.height * 0.85f)
        drawCircle(
            Brush.radialGradient(listOf(FoldColors.Unfold.copy(alpha = 0.20f), Color.Transparent), c2, r2),
            r2,
            c2,
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier = modifier, style = FoldType.Label)
}

/** A tinted icon on a soft circular chip. */
@Composable
fun IconBadge(@DrawableRes icon: Int, tint: Color, size: Dp = 34.dp, contentDescription: String? = null) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(size * 0.55f),
        )
    }
}

@Composable
fun StatusPill(running: Boolean, liveText: String, pausedText: String) {
    val color = if (running) FoldColors.Positive else FoldColors.Idle
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulseAlpha",
    )
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .alpha(if (running) pulse else 1f)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = if (running) liveText else pausedText,
            modifier = Modifier.padding(start = 7.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = FoldColors.TextPrimary,
        )
    }
}

/** A small coloured dot with a label and value, used under bars and charts. */
@Composable
fun LegendItem(color: Color, label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(label, modifier = Modifier.padding(start = 6.dp), style = FoldType.Caption)
        Text(
            value,
            modifier = Modifier.padding(start = 6.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = FoldColors.TextPrimary,
        )
    }
}
