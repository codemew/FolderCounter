package com.codemew.foldercounter

import com.codemew.foldercounter.appearance.ColorTheme
import com.codemew.foldercounter.appearance.GlassLevels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {

    @Test
    fun themeKeysAreUniqueAndRoundTrip() {
        val keys = ColorTheme.entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        ColorTheme.entries.forEach { assertEquals(it, ColorTheme.fromKey(it.key)) }
    }

    @Test
    fun unknownOrMissingThemeKeyIsNull() {
        assertNull(ColorTheme.fromKey(null))
        assertNull(ColorTheme.fromKey("neon"))
    }

    @Test
    fun defaultsKeepTheOriginalLook() {
        // Version 1.0 used a 0.42 scrim, 0.25 window dim and a 48dp blur.
        assertEquals(0.47f, GlassLevels.scrimAlpha(GlassLevels.DEFAULT_TRANSPARENCY, blurEnabled = true), 0.06f)
        assertEquals(0.25f, GlassLevels.windowDim(GlassLevels.DEFAULT_TRANSPARENCY), 0.001f)
        assertEquals(48, GlassLevels.blurRadiusDp(GlassLevels.DEFAULT_FROST))
        assertEquals(0f, GlassLevels.panelTintAlpha(GlassLevels.DEFAULT_TRANSPARENCY), 0f)
    }

    @Test
    fun moreTransparencyMeansLessTint() {
        val steps = (0..10).map { it / 10f }
        steps.zipWithNext().forEach { (a, b) ->
            assertTrue(GlassLevels.scrimAlpha(b, true) < GlassLevels.scrimAlpha(a, true))
            assertTrue(GlassLevels.scrimAlpha(b, false) < GlassLevels.scrimAlpha(a, false))
            assertTrue(GlassLevels.windowDim(b) < GlassLevels.windowDim(a))
            assertTrue(GlassLevels.panelTintAlpha(b) <= GlassLevels.panelTintAlpha(a))
        }
    }

    @Test
    fun withoutBlurTheBackdropStaysReadable() {
        // A sharp home screen behind white text needs a dense tint, even at full transparency.
        assertTrue(GlassLevels.scrimAlpha(1f, blurEnabled = false) >= 0.8f)
        assertTrue(GlassLevels.scrimAlpha(1f, blurEnabled = true) > 0.1f)
    }

    @Test
    fun valuesAreClamped() {
        assertEquals(GlassLevels.scrimAlpha(0f, true), GlassLevels.scrimAlpha(-3f, true), 0f)
        assertEquals(GlassLevels.MAX_BLUR_DP, GlassLevels.blurRadiusDp(7f))
        assertEquals(0, GlassLevels.blurRadiusDp(-1f))
        assertEquals(255, GlassLevels.imageAlpha(1f))
        assertEquals(0, GlassLevels.imageAlpha(0f))
        assertEquals(255, GlassLevels.imageAlpha(2f))
        assertEquals(108, GlassLevels.imageAlpha(0.5f, 0.85f))
    }
}
