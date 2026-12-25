package com.happypuppy.slushiedash.sim

import com.happypuppy.slushiedash.ui.SlushTheme
import com.happypuppy.slushiedash.ui.StartupSplashController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    @Test
    fun primaryTextMeetsWcagAaOnAllSurfaces() {
        val surfaces = listOf(
            SlushTheme.BG_CANVAS,
            SlushTheme.SURFACE_HUD,
            SlushTheme.SURFACE_CARD_ELEVATED,
        )
        for (bg in surfaces) {
            val ratio = SlushTheme.contrastRatio(SlushTheme.TEXT_PRIMARY, bg)
            assertTrue("TEXT_PRIMARY contrast on ${bg.toString(16)} was $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun secondaryTextMeetsWcagAaOnAllSurfaces() {
        val surfaces = listOf(
            SlushTheme.BG_CANVAS,
            SlushTheme.SURFACE_HUD,
            SlushTheme.SURFACE_CARD_ELEVATED,
        )
        for (bg in surfaces) {
            val ratio = SlushTheme.contrastRatio(SlushTheme.TEXT_SECONDARY, bg)
            assertTrue("TEXT_SECONDARY contrast on ${bg.toString(16)} was $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun textOnAccentMeetsWcagAaOnPrimaryButtons() {
        val accents = listOf(
            SlushTheme.ACCENT_PRIMARY,
            SlushTheme.ACCENT_WARN,
            SlushTheme.ACCENT_DANGER,
            SlushTheme.ACCENT_SUCCESS,
        )
        for (accent in accents) {
            val ratio = SlushTheme.contrastRatio(SlushTheme.TEXT_ON_ACCENT, accent)
            assertTrue("TEXT_ON_ACCENT contrast on ${accent.toString(16)} was $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun uiAccentsMeetMinimum3To1AgainstDarkSurfaces() {
        val accents = listOf(
            SlushTheme.ACCENT_PRIMARY,
            SlushTheme.ACCENT_WARN,
            SlushTheme.ACCENT_DANGER,
            SlushTheme.ACCENT_SUCCESS,
        )
        val surfaces = listOf(SlushTheme.BG_CANVAS, SlushTheme.SURFACE_HUD, SlushTheme.SURFACE_CARD_ELEVATED)
        for (accent in accents) {
            for (bg in surfaces) {
                val ratio = SlushTheme.contrastRatio(accent, bg)
                assertTrue("Accent ${accent.toString(16)} on ${bg.toString(16)} was $ratio", ratio >= 3.0)
            }
        }
    }

    @Test
    fun allFiveFlavorColorsAvoidPinkAndMagentaChromaKey() {
        for (flavor in FlavorId.entries) {
            for (hex in listOf(flavor.primaryHex, flavor.highlightHex)) {
                val r = (hex ushr 16) and 0xFF
                val g = (hex ushr 8) and 0xFF
                val b = hex and 0xFF
                val isMagentaLike = r > 150 && b > 150 && g < minOf(r, b) * 0.65
                assertFalse("Flavor ${flavor.shortLabel} has magenta-like color", isMagentaLike)
            }
        }
    }

    @Test
    fun startupSplashControllerSupportsFadeSkipAndReducedMotion() {
        val splash = StartupSplashController()
        assertTrue(splash.isActive)
        splash.step(0.05f, reducedMotion = false)
        assertTrue(splash.contentAlpha > 0f)
        assertEquals(1f, splash.backdropAlpha, 0.001f)

        assertTrue(splash.skip())
        assertFalse(splash.isActive)
        assertFalse(splash.skip())

        val rmSplash = StartupSplashController()
        rmSplash.step(0.05f, reducedMotion = true)
        assertEquals(1f, rmSplash.contentAlpha, 0.001f)
        assertEquals(1f, rmSplash.contentScale, 0.001f)

        // Stepping into the backdrop fade-out phase (t = 1.30s) reveals underlying title smoothly
        val revealSplash = StartupSplashController()
        repeat(26) { revealSplash.step(0.05f, reducedMotion = false) } // t = 1.30s
        assertTrue(revealSplash.isActive)
        assertTrue(revealSplash.isRevealingUnderlying)
        assertEquals(0f, revealSplash.contentAlpha, 0.001f)
        assertTrue(revealSplash.backdropAlpha in 0.01f..0.99f)
    }
}
