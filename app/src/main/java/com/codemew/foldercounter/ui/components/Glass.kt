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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codemew.foldercounter.appearance.GlassLevels
import com.codemew.foldercounter.ui.theme.FoldColors
import com.codemew.foldercounter.ui.theme.FoldPalette
import com.codemew.foldercounter.ui.theme.FoldType
import com.codemew.foldercounter.ui.theme.LocalPalette

private val CardShape = RoundedCornerShape(28.dp)

/**
 * The rim catches light at the top-left and, more faintly, where it exits at the bottom-right,
 * like the edge of a thick pane of glass.
 */
private val RimBrush = Brush.linearGradient(
    0f to Color.White.copy(alpha = 0.55f),
    0.28f to Color.White.copy(alpha = 0.14f),
    0.68f to Color.White.copy(alpha = 0.05f),
    1f to Color.White.copy(alpha = 0.30f),
)

private val SoftRimBrush = Brush.linearGradient(
    0f to Color.White.copy(alpha = 0.30f),
    0.5f to Color.White.copy(alpha = 0.06f),
    1f to Color.White.copy(alpha = 0.16f),
)

/** Light bending through the glass's top bevel. */
private val TopBevel = Shadow(radius = 9.dp, color = Color.White.copy(alpha = 0.20f), offset = DpOffset(0.dp, 2.dp))

/** The fainter refraction along the bottom edge that gives the pane its thickness. */
private val BottomBevel = Shadow(radius = 12.dp, color = Color.White.copy(alpha = 0.08f), offset = DpOffset(0.dp, (-2).dp))

/** Tint, sheen and specular highlight of a glass panel. The transparency setting controls how milky it is. */
private fun DrawScope.drawGlassBody(palette: FoldPalette) {
    val t = palette.transparency
    val tint = GlassLevels.panelTintAlpha(t)
    if (tint > 0f) drawRect(palette.glass.copy(alpha = tint))
    drawRect(
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = GlassLevels.panelSheenTop(t)),
                Color.White.copy(alpha = GlassLevels.panelSheenBottom(t)),
            ),
        ),
    )
    // Specular highlight: a soft pool of light near the top-left corner.
    val radius = size.width * 0.75f
    val center = Offset(size.width * 0.12f, -size.width * 0.08f)
    drawCircle(
        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), center, radius),
        radius,
        center,
    )
}

/**
 * Liquid glass for any shape: a tinted body with sheen, inner bevel light at the top and bottom edges and
 * a specular rim. The home screen behind the window is already blurred by the compositor.
 */
fun Modifier.liquidGlass(shape: Shape, palette: FoldPalette): Modifier = this
    .clip(shape)
    .drawBehind { drawGlassBody(palette) }
    .innerShadow(shape, TopBevel)
    .innerShadow(shape, BottomBevel)
    .border(1.dp, RimBrush, shape)

/** A lighter pane for chips and tiles that sit on a glass card. */
fun Modifier.glassChip(shape: Shape, fill: Color = Color.White.copy(alpha = 0.07f)): Modifier = this
    .clip(shape)
    .background(fill)
    .border(1.dp, SoftRimBrush, shape)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .liquidGlass(CardShape, LocalPalette.current)
            .padding(contentPadding),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

/**
 * Sits between the blurred home screen and the cards: a tint for contrast plus soft glows in the theme's
 * colours. Without compositor blur (battery saver, older devices) the tint gets much denser so text stays
 * readable.
 */
@Composable
fun GlassBackdrop(blurEnabled: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Canvas(modifier.fillMaxSize()) {
        val t = palette.transparency
        drawRect(palette.deep.copy(alpha = GlassLevels.scrimAlpha(t, blurEnabled)))
        // Clearer glass shows more of the wallpaper's own colours, so the glows step back a little.
        val glow = 1f - 0.4f * t
        val r1 = size.maxDimension * 0.65f
        val c1 = Offset(size.width * 0.05f, size.height * 0.02f)
        drawCircle(
            Brush.radialGradient(listOf(palette.fold.copy(alpha = 0.30f * glow), Color.Transparent), c1, r1),
            r1,
            c1,
        )
        val r2 = size.maxDimension * 0.6f
        val c2 = Offset(size.width * 1.0f, size.height * 0.85f)
        drawCircle(
            Brush.radialGradient(listOf(palette.unfold.copy(alpha = 0.22f * glow), Color.Transparent), c2, r2),
            r2,
            c2,
        )
        val r3 = size.maxDimension * 0.35f
        val c3 = Offset(size.width * 0.9f, size.height * 0.30f)
        drawCircle(
            Brush.radialGradient(listOf(palette.fold.copy(alpha = 0.10f * glow), Color.Transparent), c3, r3),
            r3,
            c3,
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier = modifier, style = FoldType.Label)
}

/** A tinted icon on a small glass bead. */
@Composable
fun IconBadge(@DrawableRes icon: Int, tint: Color, size: Dp = 34.dp, contentDescription: String? = null) {
    Box(
        modifier = Modifier
            .size(size)
            .glassChip(CircleShape, fill = tint.copy(alpha = 0.16f)),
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
            .liquidGlass(CircleShape, LocalPalette.current)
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
