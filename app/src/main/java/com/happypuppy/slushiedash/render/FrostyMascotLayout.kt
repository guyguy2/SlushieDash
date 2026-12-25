package com.happypuppy.slushiedash.render

import com.happypuppy.slushiedash.sim.SlushWorld
import com.happypuppy.slushiedash.ui.HitRect
import kotlin.math.sin

/**
 * Pure-Kotlin layout geometry for Frosty the Husky Pup on the play counter and
 * spill-cleanup visual stacking bounds (zero android.* or com.badlogic.gdx.* imports).
 */
object FrostyMascotLayout {
    const val MIN_WIDESCREEN_WING: Float = 68f
    const val WIDESCREEN_HEIGHT: Float = 96f
    const val BASE_Y: Float = 152f
    const val STATION_CLEARANCE: Float = 6f
    const val EDGE_MARGIN: Float = 4f
    const val HAT_TOP_FRACTION: Float = 0.86f

    /**
     * Computes Frosty's play-counter bounds into [out] when widescreen left wing space
     * is available (`-leftX >= MIN_WIDESCREEN_WING`). Returns `null` on narrow viewports
     * (16:9, 4:3, 3:2) so Frosty never overlaps Station 4's cup or bullseye bar.
     */
    fun computePlayCounterBounds(
        leftX: Float,
        texWidth: Int,
        texHeight: Int,
        animTime: Float,
        reducedMotion: Boolean,
        out: HitRect = HitRect(),
    ): HitRect? {
        val wingSpace = -leftX
        if (wingSpace < MIN_WIDESCREEN_WING || texWidth <= 0 || texHeight <= 0) {
            return null
        }
        val aspect = texWidth.toFloat() / texHeight.toFloat()
        val maxAvailableW = (SlushWorld.STATION_START_X - STATION_CLEARANCE) - (leftX + EDGE_MARGIN)
        val rawW = WIDESCREEN_HEIGHT * aspect
        val drawW: Float
        val drawH: Float
        if (rawW <= maxAvailableW) {
            drawW = rawW
            drawH = WIDESCREEN_HEIGHT
        } else {
            drawW = maxAvailableW.coerceAtLeast(32f)
            drawH = drawW / aspect
        }
        val centeredX = leftX + (wingSpace - drawW) * 0.5f + 8f
        val maxX = SlushWorld.STATION_START_X - STATION_CLEARANCE - drawW
        val fx = centeredX.coerceIn(leftX + EDGE_MARGIN, maxX.coerceAtLeast(leftX + EDGE_MARGIN))
        val fy = BASE_Y + if (reducedMotion) 0f else sin(animTime * 3.2f) * 3f
        return out.set(fx, fy, drawW, drawH)
    }

    fun hatCenterX(frostyBounds: HitRect): Float = frostyBounds.centerX

    fun hatTopY(frostyBounds: HitRect): Float = frostyBounds.y + frostyBounds.h * HAT_TOP_FRACTION
}

/**
 * Pure-Kotlin vertical stacking constants for spill cleanup visuals so `fxSlushSplat`
 * never occludes the `CLEANUP_LOCKED` progress bar or scrubbing sponge.
 */
object StationCleanupLayout {
    const val SPLAT_Y: Float = 150f
    const val SPLAT_SIZE: Float = 44f
    const val SPLAT_TOP: Float = SPLAT_Y + SPLAT_SIZE // 194f

    const val PROGRESS_BAR_Y: Float = 198f
    const val PROGRESS_BAR_H: Float = 10f
    const val PROGRESS_BAR_TOP: Float = PROGRESS_BAR_Y + PROGRESS_BAR_H // 208f

    const val SPONGE_Y: Float = 222f
    const val SPONGE_H: Float = 52f
}
