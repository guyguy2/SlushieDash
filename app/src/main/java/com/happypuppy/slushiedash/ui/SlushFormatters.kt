package com.happypuppy.slushiedash.ui

import com.happypuppy.slushiedash.sim.FlavorId
import kotlin.math.roundToInt

/**
 * Pure-Kotlin, locale-independent ASCII formatting helpers for `arcade_ui.fnt` (ASCII 32..126).
 * Avoids `String.format` default-locale numeral drift and eliminates per-frame HUD allocations.
 */
object SlushFormatters {
    /**
     * Rounds [seconds] to non-negative tenths (e.g. 9.54f -> 95).
     */
    fun toNonNegativeTenths(seconds: Float): Int =
        (seconds.coerceAtLeast(0f) * 10f).roundToInt().coerceAtLeast(0)

    /**
     * Writes zero-padded HUD timer text matching `Locale.US` `"%04.1fs"` (e.g. `"09.5s"`, `"55.0s"`)
     * directly into [out] with zero heap allocation.
     */
    fun appendTimerTenths(tenths: Int, out: StringBuilder): StringBuilder {
        val clamped = tenths.coerceAtLeast(0)
        val whole = clamped / 10
        val frac = clamped % 10
        out.setLength(0)
        if (whole < 10) {
            out.append('0')
        }
        out.append(whole)
        out.append('.')
        out.append(('0'.code + frac).toChar())
        out.append('s')
        return out
    }

    /**
     * Writes `"%.1fs"` in pure ASCII (e.g. `"38.0s"`, `"9.5s"`).
     */
    fun formatTenthsSeconds(seconds: Float): String {
        val tenths = toNonNegativeTenths(seconds)
        val whole = tenths / 10
        val frac = tenths % 10
        return "$whole.$frac" + "s"
    }

    /**
     * Writes `"+%.1fs"` in pure ASCII (e.g. `"+2.5s"`, `"+0.9s"`).
     */
    fun formatTimeBonus(seconds: Float): String {
        val tenths = toNonNegativeTenths(seconds)
        val whole = tenths / 10
        val frac = tenths % 10
        return "+$whole.$frac" + "s"
    }

    /**
     * Station pad label used when Colorblind Emblems is enabled, keeping the 1..5 index visible
     * for Double-Layer Swirl routing (`SWIRL->N`).
     */
    fun colorblindStationPadLabel(stationIndex: Int, flavor: FlavorId): String =
        "${stationIndex + 1} ${flavor.shortLabel}"

    /**
     * Swirl routing badge label (`"SWIRL->1"` .. `"SWIRL->5"`).
     */
    fun swirlBadgeLabel(destStationIndex: Int): String =
        "SWIRL->${destStationIndex + 1}"
}
