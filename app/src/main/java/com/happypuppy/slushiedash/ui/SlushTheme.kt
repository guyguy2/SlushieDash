package com.happypuppy.slushiedash.ui

import kotlin.math.pow

/**
 * Pure-Kotlin Option A dark-first color tokens and WCAG contrast calculator.
 * Zero android.* or com.badlogic.gdx.* imports so ThemeContrastTest runs directly on JVM.
 */
object SlushTheme {
    const val BG_CANVAS = 0x0B1020
    const val SURFACE_HUD = 0x11182C
    const val SURFACE_CARD_ELEVATED = 0x18223D
    const val BORDER_SUBTLE = 0x2B3A5C
    const val SCRIM_MODAL = 0x070B16

    const val TEXT_PRIMARY = 0xF8FAFC
    const val TEXT_SECONDARY = 0x94A3B8
    const val TEXT_ON_ACCENT = 0x07101F

    const val ACCENT_PRIMARY = 0x22D3EE
    const val ACCENT_WARN = 0xF59E0B
    const val ACCENT_DANGER = 0xFB7185
    const val ACCENT_SUCCESS = 0x34D399

    fun relativeLuminance(rgbHex: Int): Double {
        val r = ((rgbHex ushr 16) and 0xFF) / 255.0
        val g = ((rgbHex ushr 8) and 0xFF) / 255.0
        val b = (rgbHex and 0xFF) / 255.0
        fun lin(c: Double): Double =
            if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    fun contrastRatio(fgHex: Int, bgHex: Int): Double {
        val l1 = relativeLuminance(fgHex)
        val l2 = relativeLuminance(bgHex)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
