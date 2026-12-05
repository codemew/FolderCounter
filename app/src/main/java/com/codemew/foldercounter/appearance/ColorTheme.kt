package com.codemew.foldercounter.appearance

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.codemew.foldercounter.R

/**
 * A colour theme for the app and the widget. Colours are resources (res/values/colors.xml), so the widget can
 * hand them to the launcher, which resolves them when it draws. That lets the Wallpaper theme follow the
 * system's wallpaper colours without the app having to run.
 */
enum class ColorTheme(
    /** Stored in preferences: never rename. */
    val key: String,
    @StringRes val label: Int,
    /** Accent for folds. */
    @ColorRes val fold: Int,
    /** Accent for unfolds, also the main accent for buttons and switches. */
    @ColorRes val unfold: Int,
    /** Tint of the glass panels. */
    @ColorRes val glass: Int,
    /** Darkest shade: the backdrop behind the cards, and text on accent-coloured buttons. */
    @ColorRes val deep: Int,
) {
    AURORA("aurora", R.string.theme_aurora, R.color.aurora_fold, R.color.aurora_unfold, R.color.aurora_glass, R.color.aurora_deep),
    OCEAN("ocean", R.string.theme_ocean, R.color.ocean_fold, R.color.ocean_unfold, R.color.ocean_glass, R.color.ocean_deep),
    SUNSET("sunset", R.string.theme_sunset, R.color.sunset_fold, R.color.sunset_unfold, R.color.sunset_glass, R.color.sunset_deep),
    FOREST("forest", R.string.theme_forest, R.color.forest_fold, R.color.forest_unfold, R.color.forest_glass, R.color.forest_deep),
    BLOSSOM("blossom", R.string.theme_blossom, R.color.blossom_fold, R.color.blossom_unfold, R.color.blossom_glass, R.color.blossom_deep),
    GRAPHITE("graphite", R.string.theme_graphite, R.color.graphite_fold, R.color.graphite_unfold, R.color.graphite_glass, R.color.graphite_deep),

    /** Material You colours from the current wallpaper (One UI calls them the "Color palette"). */
    WALLPAPER("wallpaper", R.string.theme_wallpaper, R.color.wallpaper_fold, R.color.wallpaper_unfold, R.color.wallpaper_glass, R.color.wallpaper_deep),
    ;

    companion object {
        val Default = AURORA

        fun fromKey(key: String?): ColorTheme? = entries.firstOrNull { it.key == key }
    }
}
