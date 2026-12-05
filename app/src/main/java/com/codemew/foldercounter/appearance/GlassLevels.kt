package com.codemew.foldercounter.appearance

import kotlin.math.roundToInt

/**
 * How the transparency and frost settings translate into actual alpha values and blur radii.
 * Kept free of Android and Compose types so it can be unit tested.
 *
 * Transparency runs from 0 (frosted, nearly solid panels) to 1 (clear glass). The default, 0.5, matches
 * the look of version 1.0.
 */
object GlassLevels {
    const val DEFAULT_TRANSPARENCY = 0.5f
    const val DEFAULT_FROST = 0.5f
    const val DEFAULT_WIDGET_OPACITY = 0.7f

    /** Blur radius at full frost. 48dp (the 1.0 value) sits in the middle of the slider. */
    const val MAX_BLUR_DP = 96

    /**
     * Tint laid over the blurred home screen, behind the cards. Without compositor blur (battery saver,
     * reduced effects) the home screen shows through sharp, so the tint stays dense to keep text readable.
     */
    fun scrimAlpha(transparency: Float, blurEnabled: Boolean): Float {
        val t = transparency.coerceIn(0f, 1f)
        return if (blurEnabled) lerp(0.80f, 0.14f, t) else lerp(0.97f, 0.80f, t)
    }

    /** Coloured tint inside each glass panel: only below the midpoint, where the glass turns milky. */
    fun panelTintAlpha(transparency: Float): Float = ((0.5f - transparency.coerceIn(0f, 1f)) * 1.2f).coerceAtLeast(0f)

    /** White sheen at the top and bottom of each panel. */
    fun panelSheenTop(transparency: Float): Float = lerp(0.16f, 0.10f, transparency.coerceIn(0f, 1f))

    fun panelSheenBottom(transparency: Float): Float = lerp(0.065f, 0.03f, transparency.coerceIn(0f, 1f))

    /** The system dim behind the window. 0.25 (the 1.0 value) at the default transparency. */
    fun windowDim(transparency: Float): Float = lerp(0.42f, 0.08f, transparency.coerceIn(0f, 1f))

    fun blurRadiusDp(frost: Float): Int = (frost.coerceIn(0f, 1f) * MAX_BLUR_DP).roundToInt()

    /** An alpha for RemoteViews' setImageAlpha: [opacity] times [scale], as 0–255. */
    fun imageAlpha(opacity: Float, scale: Float = 1f): Int = (opacity * scale * 255f).roundToInt().coerceIn(0, 255)

    private fun lerp(start: Float, stop: Float, fraction: Float) = start + (stop - start) * fraction
}
