package com.codemew.foldercounter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codemew.foldercounter.R
import com.codemew.foldercounter.data.DashboardStats
import com.codemew.foldercounter.ui.components.GlassCard
import com.codemew.foldercounter.ui.components.SectionLabel
import com.codemew.foldercounter.ui.components.SliderSetting
import com.codemew.foldercounter.ui.components.ThemePicker
import com.codemew.foldercounter.ui.components.WidgetPreview
import com.codemew.foldercounter.ui.theme.FoldColors
import com.codemew.foldercounter.ui.theme.FoldType

/** Colour themes and glass transparency, for the app and for the widget. */
@Composable
internal fun AppearanceCard(
    settings: SettingsState,
    stats: DashboardStats,
    blurEnabled: Boolean,
    actions: DashboardActions,
) {
    GlassCard(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.appearance))

        SubHeading(stringResource(R.string.appearance_app))
        Text(stringResource(R.string.color_theme), style = FoldType.Caption)
        ThemePicker(selected = settings.appTheme, onSelect = { it?.let(actions.onAppThemeChange) })
        SliderSetting(
            title = stringResource(R.string.transparency),
            value = settings.appTransparency,
            description = stringResource(R.string.transparency_desc),
            onValueChange = actions.onAppTransparencyChange,
            onValueChangeFinished = actions.onSliderReleased,
        )
        SliderSetting(
            title = stringResource(R.string.frost),
            value = settings.frost,
            description = stringResource(if (blurEnabled) R.string.frost_desc else R.string.frost_unavailable),
            onValueChange = actions.onFrostChange,
            onValueChangeFinished = actions.onSliderReleased,
        )

        Box(
            Modifier
                .padding(vertical = 14.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(FoldColors.Hairline),
        )

        SubHeading(stringResource(R.string.appearance_widget), top = 0.dp)
        Spacer(Modifier.height(10.dp))
        WidgetPreview(
            theme = settings.effectiveWidgetTheme,
            opacity = 1f - settings.widgetTransparency,
            folds = stats.totalFolds,
            unfolds = stats.totalUnfolds,
        )
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.color_theme), style = FoldType.Caption)
        ThemePicker(
            selected = settings.widgetTheme,
            onSelect = actions.onWidgetThemeChange,
            matchAppTheme = settings.appTheme,
        )
        SliderSetting(
            title = stringResource(R.string.transparency),
            value = settings.widgetTransparency,
            description = stringResource(R.string.widget_transparency_desc),
            onValueChange = actions.onWidgetTransparencyChange,
            onValueChangeFinished = actions.onSliderReleased,
        )
    }
}

@Composable
private fun SubHeading(text: String, top: Dp = 12.dp) {
    Text(
        text,
        modifier = Modifier.padding(top = top),
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = FoldColors.TextPrimary,
    )
}
