package com.codemew.foldercounter.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codemew.foldercounter.R
import com.codemew.foldercounter.appearance.ColorTheme
import com.codemew.foldercounter.ui.Format
import com.codemew.foldercounter.ui.theme.FoldColors
import com.codemew.foldercounter.ui.theme.FoldType

@Composable
internal fun SettingRow(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = FoldType.Body)
            Text(subtitle, style = FoldType.Caption)
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

@Composable
internal fun Chevron() {
    Text("›", fontSize = 22.sp, color = FoldColors.TextTertiary)
}

@Composable
internal fun GlassSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedTrackColor = FoldColors.Unfold,
            checkedThumbColor = Color.White,
            checkedBorderColor = Color.White.copy(alpha = 0.25f),
            uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
            uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
            uncheckedBorderColor = Color.White.copy(alpha = 0.22f),
        ),
    )
}

/**
 * A 0–1 slider with a glass track and a capsule knob that turns into clear glass and swells while you
 * drag it.
 */
@Composable
internal fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fold = FoldColors.Fold
    val unfold = FoldColors.Unfold
    val state = rememberSliderState(value = value)
    val interaction = remember { MutableInteractionSource() }
    val dragged by interaction.collectIsDraggedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val active = dragged || pressed
    val lift by animateFloatAsState(if (active) 1f else 0f, label = "knob")

    Slider(
        state = state,
        onValueChange = {
            state.value = it
            onValueChange(it)
        },
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier,
        interactionSource = interaction,
        thumb = {
            val knob = RoundedCornerShape(50)
            Box(
                Modifier
                    .size(width = 34.dp, height = 22.dp)
                    .scale(1f + 0.25f * lift)
                    .dropShadow(knob, Shadow(radius = 6.dp, color = Color.Black.copy(alpha = 0.30f * (1f - lift)), offset = DpOffset(0.dp, 2.dp)))
                    .clip(knob)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 1f - 0.70f * lift),
                                Color(0xFFE6E9F0).copy(alpha = 1f - 0.82f * lift),
                            ),
                        ),
                    )
                    .innerShadow(knob, Shadow(radius = 4.dp, color = Color.White.copy(alpha = 0.6f * lift), offset = DpOffset(0.dp, 1.dp)))
                    .border(1.dp, Color.White.copy(alpha = 0.35f + 0.5f * lift), knob),
            )
        },
        track = { sliderState ->
            // The value range is the default 0–1, so the value is the filled fraction.
            val fraction = sliderState.value.coerceIn(0f, 1f)
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp),
            ) {
                val r = CornerRadius(size.height / 2f)
                drawRoundRect(Color.White.copy(alpha = 0.12f), cornerRadius = r)
                val w = size.width * fraction
                if (w > 0f) {
                    drawRoundRect(
                        Brush.horizontalGradient(listOf(fold, unfold), startX = 0f, endX = size.width),
                        size = Size(w.coerceAtLeast(size.height), size.height),
                        cornerRadius = r,
                    )
                }
                // Glass highlight along the top of the track.
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), endY = size.height * 0.7f),
                    cornerRadius = r,
                )
            }
        },
    )
}

/** Title, current percentage, an optional explanation and the slider itself. */
@Composable
internal fun SliderSetting(
    title: String,
    value: Float,
    description: String?,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column(Modifier.padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = FoldType.Body, modifier = Modifier.weight(1f))
            Text(
                stringResource(R.string.percent, (value * 100).toInt()),
                style = FoldType.Caption.copy(color = FoldColors.TextSecondary, fontSize = 13.sp),
            )
        }
        if (description != null) Text(description, style = FoldType.Caption)
        GlassSlider(value, onValueChange, onValueChangeFinished)
    }
}

/**
 * A row of glass droplets, one per colour theme. With [matchAppTheme] set, the first droplet means
 * "use the app's theme" and is selected when [selected] is null.
 */
@Composable
internal fun ThemePicker(
    selected: ColorTheme?,
    onSelect: (ColorTheme?) -> Unit,
    modifier: Modifier = Modifier,
    matchAppTheme: ColorTheme? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (matchAppTheme != null) {
            ThemeSwatch(
                theme = matchAppTheme,
                label = stringResource(R.string.match_app),
                selected = selected == null,
                onClick = { onSelect(null) },
                badge = stringResource(R.string.match_app_short),
            )
        }
        ColorTheme.entries.forEach { theme ->
            ThemeSwatch(
                theme = theme,
                label = stringResource(theme.label),
                selected = selected == theme,
                onClick = { onSelect(theme) },
            )
        }
    }
}

@Composable
private fun ThemeSwatch(theme: ColorTheme, label: String, selected: Boolean, onClick: () -> Unit, badge: String? = null) {
    val fold = colorResource(theme.fold)
    val unfold = colorResource(theme.unfold)
    val deep = colorResource(theme.deep)
    val ring by animateFloatAsState(if (selected) 1f else 0f, label = "ring")
    val selectedText = stringResource(R.string.theme_selected)

    Column(
        Modifier
            .width(58.dp)
            .clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = if (selected) "$label, $selectedText" else label }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .drawBehind {
                    if (ring > 0f) {
                        drawCircle(Color.White.copy(alpha = 0.9f * ring), radius = size.minDimension / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            // The droplet: the theme's two accents behind a curved specular highlight.
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(fold, unfold)))
                    .drawBehind {
                        val c = Offset(size.width * 0.32f, size.height * 0.26f)
                        drawCircle(
                            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.65f), Color.Transparent), c, size.width * 0.42f),
                            size.width * 0.42f,
                            c,
                        )
                    }
                    .innerShadow(CircleShape, Shadow(radius = 5.dp, color = Color.Black.copy(alpha = 0.25f), offset = DpOffset(0.dp, (-2).dp)))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (badge != null) {
                    Text(badge, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = deep)
                }
            }
        }
        Text(
            label,
            modifier = Modifier.padding(top = 2.dp),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) FoldColors.TextPrimary else FoldColors.TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A close copy of the 4×1 widget, drawn over a colourful stand-in wallpaper so its theme and
 * transparency are visible before going back to the home screen.
 */
@Composable
internal fun WidgetPreview(theme: ColorTheme, opacity: Float, folds: Int, unfolds: Int, modifier: Modifier = Modifier) {
    val fold = colorResource(theme.fold)
    val unfold = colorResource(theme.unfold)
    val glass = colorResource(theme.glass)
    val widgetShape = RoundedCornerShape(22.dp)
    val description = stringResource(R.string.widget_preview)

    Box(
        modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF4A3A8C), Color(0xFF1E6F8F), Color(0xFFE08A5A))))
            .drawBehind {
                drawCircle(Color(0xFFFFD27A).copy(alpha = 0.9f), 30.dp.toPx(), Offset(size.width * 0.78f, size.height * 0.28f))
                drawCircle(Color(0xFF7FE7F7).copy(alpha = 0.7f), 42.dp.toPx(), Offset(size.width * 0.12f, size.height * 0.9f))
                drawCircle(Color.White.copy(alpha = 0.55f), 14.dp.toPx(), Offset(size.width * 0.45f, size.height * 0.12f))
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(64.dp)
                .clip(widgetShape)
                .drawBehind {
                    // Same layers as the real widget (res/layout/widget_strip.xml), scaled by its opacity.
                    drawRect(glass.copy(alpha = 0.90f * opacity))
                    val r = size.height * 1.6f
                    drawCircle(Brush.radialGradient(listOf(fold.copy(alpha = 0.40f * 0.85f * opacity), Color.Transparent), Offset.Zero, r), r, Offset.Zero)
                    val br = Offset(size.width, size.height)
                    drawCircle(Brush.radialGradient(listOf(unfold.copy(alpha = 0.40f * 0.85f * opacity), Color.Transparent), br, r), r, br)
                    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f * opacity), Color.Transparent)))
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.7f), Color.Transparent)),
                        Offset(size.width * 0.12f, 0.5f),
                        Offset(size.width * 0.88f, 0.5f),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .border(1.dp, Color.White.copy(alpha = 0.28f), widgetShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PreviewCount(R.drawable.ic_fold, fold, folds, Modifier.weight(1f))
            Box(
                Modifier
                    .padding(horizontal = 12.dp)
                    .size(width = 1.dp, height = 28.dp)
                    .background(Color.White.copy(alpha = 0.15f)),
            )
            PreviewCount(R.drawable.ic_unfold, unfold, unfolds, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PreviewCount(icon: Int, color: Color, value: Int, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(icon), contentDescription = null, colorFilter = ColorFilter.tint(color), modifier = Modifier.size(20.dp))
        Text(
            Format.count(value),
            modifier = Modifier.padding(start = 10.dp),
            style = FoldType.Number.copy(fontSize = 28.sp),
            maxLines = 1,
        )
    }
}
