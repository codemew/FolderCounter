package com.codemew.foldercounter.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.codemew.foldercounter.ui.theme.FoldColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Side view of the phone: the left panel lies flat, the right panel swings around the hinge
 * (0° = closed on top of the left panel, 180° = flat). A gradient arc traces the opening.
 */
@Composable
fun HingeVisual(angle: Float, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(
        targetValue = angle.coerceIn(0f, 180f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "hinge",
    )
    val foldColor = FoldColors.Fold
    val unfoldColor = FoldColors.Unfold
    val deep = FoldColors.Deep

    Canvas(modifier) {
        val stroke = size.minDimension * 0.055f
        val panel = size.width * 0.44f
        val hinge = Offset(size.width / 2f, size.height * 0.80f)
        val arcRadius = panel * 0.80f

        // Track and progress arc over the upper half circle.
        val arcTopLeft = Offset(hinge.x - arcRadius, hinge.y - arcRadius)
        val arcSize = Size(arcRadius * 2, arcRadius * 2)
        drawArc(
            color = Color.White.copy(alpha = 0.10f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(stroke * 0.55f, cap = StrokeCap.Round),
        )
        drawArc(
            brush = Brush.sweepGradient(
                0.5f to foldColor,
                1f to unfoldColor,
                center = hinge,
            ),
            startAngle = 180f,
            sweepAngle = animated.coerceAtLeast(0.5f),
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(stroke * 0.55f, cap = StrokeCap.Round),
        )

        // Base panel (always flat, pointing left).
        drawLine(
            color = Color.White.copy(alpha = 0.55f),
            start = hinge,
            end = Offset(hinge.x - panel, hinge.y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )

        // Moving panel: direction rotates from 180° (closed) to 0° (flat), measured upward.
        val direction = (180f - animated) * (PI / 180f).toFloat()
        val tip = Offset(hinge.x + panel * cos(direction), hinge.y - panel * sin(direction))
        drawLine(
            color = unfoldColor.copy(alpha = 0.25f),
            start = hinge,
            end = tip,
            strokeWidth = stroke * 2.6f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White,
            start = hinge,
            end = tip,
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )

        drawCircle(Color.White, radius = stroke * 0.9f, center = hinge)
        drawCircle(deep, radius = stroke * 0.4f, center = hinge)
    }
}
