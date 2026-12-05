package com.codemew.foldercounter.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codemew.foldercounter.data.DayCount
import com.codemew.foldercounter.ui.theme.FoldColors
import com.codemew.foldercounter.ui.theme.FoldType
import java.time.format.TextStyle as DayStyle

/** Grows charts from zero the first time they appear. */
@Composable
private fun rememberEntrance(): Float {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    return progress.value
}

private fun DrawScope.pill(brush: Brush, x: Float, width: Float, height: Float) {
    drawRoundRect(
        brush = brush,
        topLeft = Offset(x, size.height - height),
        size = Size(width, height),
        cornerRadius = CornerRadius(width / 2f),
    )
}

private val EmptyBar = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.09f)))

private fun barBrush(color: Color, top: Float, bottom: Float) =
    Brush.verticalGradient(listOf(color, color.copy(alpha = 0.30f)), startY = top, endY = bottom)

/** 24 slim bars, one per hour; the current hour glows. */
@Composable
fun HourlyBars(values: List<Int>, currentHour: Int, color: Color, modifier: Modifier = Modifier) {
    val entrance = rememberEntrance()
    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(88.dp),
        ) {
            val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
            val gap = 3.dp.toPx()
            val barWidth = (size.width - gap * (values.size - 1)) / values.size
            val minBar = barWidth.coerceAtMost(4.dp.toPx())
            values.forEachIndexed { hour, value ->
                val x = hour * (barWidth + gap)
                if (value == 0) {
                    pill(EmptyBar, x, barWidth, minBar)
                } else {
                    val h = (value / max.toFloat() * size.height * entrance).coerceAtLeast(minBar)
                    val c = if (hour == currentHour) Color.White else color
                    pill(barBrush(c, size.height - h, size.height), x, barWidth, h)
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("00", "06", "12", "18", "24").forEach { Text(it, style = FoldType.Caption.copy(fontSize = 10.sp)) }
        }
    }
}

/** Seven days of paired bars, folds and unfolds in their theme colours, with the higher count on top. */
@Composable
fun WeekBars(days: List<DayCount>, modifier: Modifier = Modifier) {
    val entrance = rememberEntrance()
    val measurer = rememberTextMeasurer()
    val valueStyle = TextStyle(fontSize = 10.sp, color = FoldColors.TextSecondary, fontWeight = FontWeight.Medium)
    val locale = LocalConfiguration.current.locales[0]
    val foldColor = FoldColors.Fold
    val unfoldColor = FoldColors.Unfold

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(120.dp),
        ) {
            val labelSpace = 16.dp.toPx()
            val chartHeight = size.height - labelSpace
            val max = days.maxOfOrNull { maxOf(it.folds, it.unfolds) }?.coerceAtLeast(1) ?: 1
            val group = size.width / days.size
            val bar = (group * 0.24f).coerceAtMost(12.dp.toPx())
            val gap = 4.dp.toPx()
            val minBar = 4.dp.toPx()

            days.forEachIndexed { i, day ->
                val center = group * i + group / 2f
                val foldX = center - gap / 2f - bar
                val unfoldX = center + gap / 2f

                fun heightOf(v: Int) = if (v == 0) minBar else (v / max.toFloat() * chartHeight * entrance).coerceAtLeast(minBar)
                val fh = heightOf(day.folds)
                val uh = heightOf(day.unfolds)
                pill(if (day.folds == 0) EmptyBar else barBrush(foldColor, size.height - fh, size.height), foldX, bar, fh)
                pill(if (day.unfolds == 0) EmptyBar else barBrush(unfoldColor, size.height - uh, size.height), unfoldX, bar, uh)

                if (day.unfolds > 0 || day.folds > 0) {
                    val label = measurer.measure(maxOf(day.folds, day.unfolds).toString(), valueStyle)
                    drawText(
                        label,
                        topLeft = Offset(
                            center - label.size.width / 2f,
                            size.height - maxOf(fh, uh) - label.size.height - 3.dp.toPx(),
                        ),
                    )
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            days.forEachIndexed { i, day ->
                val isToday = i == days.lastIndex
                Text(
                    text = day.date.dayOfWeek.getDisplayName(DayStyle.SHORT, locale),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = FoldType.Caption.copy(
                        fontSize = 11.sp,
                        color = if (isToday) FoldColors.TextPrimary else FoldColors.TextTertiary,
                        fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                )
            }
        }
    }
}

/** Unfolded vs folded share of a time span as one rounded bar. */
@Composable
fun SplitBar(unfoldedMs: Long, foldedMs: Long, modifier: Modifier = Modifier) {
    val total = (unfoldedMs + foldedMs).coerceAtLeast(1)
    val share by animateFloatAsState(unfoldedMs / total.toFloat(), tween(700), label = "split")
    val foldColor = FoldColors.Fold
    val unfoldColor = FoldColors.Unfold
    Canvas(
        modifier
            .fillMaxWidth()
            .height(10.dp),
    ) {
        val r = CornerRadius(size.height / 2f)
        if (unfoldedMs + foldedMs == 0L) {
            drawRoundRect(Color.White.copy(alpha = 0.09f), cornerRadius = r)
            return@Canvas
        }
        val gap = if (share in 0.01f..0.99f) 3.dp.toPx() else 0f
        val unfoldW = (size.width - gap) * share
        if (unfoldW > 0f) {
            drawRoundRect(
                Brush.horizontalGradient(listOf(unfoldColor, unfoldColor.copy(alpha = 0.7f))),
                size = Size(unfoldW, size.height),
                cornerRadius = r,
            )
        }
        val foldW = size.width - unfoldW - gap
        if (foldW > 0f) {
            drawRoundRect(
                Brush.horizontalGradient(listOf(foldColor.copy(alpha = 0.7f), foldColor)),
                topLeft = Offset(unfoldW + gap, 0f),
                size = Size(foldW, size.height),
                cornerRadius = r,
            )
        }
    }
}

/** Circular progress with a sweep from the fold colour to the unfold colour. */
@Composable
fun ProgressRing(progress: Float, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "ring")
    val foldColor = FoldColors.Fold
    val unfoldColor = FoldColors.Unfold
    Canvas(modifier) {
        val stroke = size.minDimension * 0.10f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(
            color = Color.White.copy(alpha = 0.09f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(stroke),
        )
        drawArc(
            brush = Brush.sweepGradient(listOf(foldColor, unfoldColor, foldColor)),
            startAngle = -90f,
            sweepAngle = 360f * animated.coerceAtLeast(0.005f),
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}
