package com.happypuppy.slushiedash.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.slushiedash.sim.PrizeCatalog
import com.happypuppy.slushiedash.sim.SlushEngine
import com.happypuppy.slushiedash.sim.SlushWorld
import com.happypuppy.slushiedash.sim.StationState
import com.happypuppy.slushiedash.sim.VenueId
import com.happypuppy.slushiedash.ui.GameUiPrimitives
import kotlin.math.max
import kotlin.math.sin

/**
 * Renders cover-aspect venue backdrops, equipped counter trims,
 * customer order cameos, and Frosty the Husky Pup with equipped hat cosmetics.
 */
class CounterBackdropRenderer(private val sprites: SlushSprites) {
    private val trimPrimary = Color()
    private val trimHighlight = Color()
    private val counterBody = Color(0.09f, 0.13f, 0.22f, 0.96f)
    private val counterShelf = Color(0.14f, 0.19f, 0.31f, 0.98f)
    private val dividerColor = Color(0.16f, 0.22f, 0.36f, 0.72f)
    private val crownGold = Color.valueOf("FACC15")
    private val captainNavy = Color.valueOf("1E3A8A")
    private val captainBrim = Color.valueOf("F59E0B")

    fun drawBackdrop(
        batch: SpriteBatch,
        venue: VenueId,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val tex = sprites.backdrop(venue)
        val scale = max(worldW / tex.width.toFloat(), worldH / tex.height.toFloat())
        val drawW = tex.width * scale
        val drawH = tex.height * scale
        batch.setColor(0.92f, 0.92f, 0.95f, 1f)
        batch.draw(
            tex,
            leftX + (worldW - drawW) * 0.5f,
            bottomY + (worldH - drawH) * 0.5f,
            drawW,
            drawH,
        )
        batch.setColor(1f, 1f, 1f, 1f)
    }

    fun drawCounterArchitecture(
        shapes: ShapeRenderer,
        engine: SlushEngine,
        leftX: Float,
        worldW: Float,
        animTime: Float,
    ) {
        resolveTrimColors(engine.progress.equippedCounterTrim, animTime)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Subtle dark stage backing behind the 3 counter bands
        shapes.color = Color(0.043f, 0.063f, 0.125f, 0.56f)
        shapes.rect(leftX, 0f, worldW, SlushWorld.HUD_BOTTOM)

        // Upper machine hood & tank shelf (y = 344..486)
        shapes.color = Color(0.08f, 0.12f, 0.20f, 0.88f)
        shapes.rect(leftX, 344f, worldW, 142f)

        // Lower lever console apron (y = 0..146)
        shapes.color = counterBody
        shapes.rect(leftX, 0f, worldW, SlushWorld.CUP_BOTTOM)

        // Countertop trim rail dividing cup deck (y = 138..148) and nozzle hood rail (y = 344..352)
        shapes.color = counterShelf
        shapes.rect(leftX, 132f, worldW, 14f)
        shapes.color = trimPrimary
        shapes.rect(leftX, 140f, worldW, 5f)
        shapes.rect(leftX, 344f, worldW, 5f)
        shapes.color = trimHighlight
        shapes.rect(leftX, 143f, worldW, 2f)
        shapes.rect(leftX, 347f, worldW, 2f)

        // Station dividers (subtle vertical rails)
        shapes.color = dividerColor
        for (i in 0..SlushWorld.STATION_COUNT) {
            val divX = SlushWorld.STATION_START_X + i * SlushWorld.STATION_STRIDE - SlushWorld.STATION_GAP * 0.75f
            shapes.rect(divX, 12f, 4f, SlushWorld.HUD_BOTTOM - 16f)
        }

        shapes.end()
    }

    fun drawCustomersAndMascot(
        batch: SpriteBatch,
        engine: SlushEngine,
        leftX: Float,
        rightX: Float,
        animTime: Float,
        reducedMotion: Boolean,
    ) {
        // Draw customer bust cameos in the upper-left corner of each active station's tank bay
        for (slot in engine.stations) {
            val order = slot.order ?: continue
            if (!slot.enabled || slot.state == StationState.CLEANUP_LOCKED) continue
            val custTex = sprites.customers[order.customerSpriteIndex.coerceIn(0, sprites.customers.lastIndex)]
            val bob = if (reducedMotion) 0f else sin(animTime * 4f + slot.stationIndex * 1.1f) * 2.5f
            val cx = SlushWorld.stationLeft(slot.stationIndex) + 6f
            val cy = 374f + bob
            val w = 44f * (custTex.width.toFloat() / custTex.height.toFloat()).coerceIn(0.7f, 1.3f)
            batch.setColor(1f, 1f, 1f, 0.94f)
            batch.draw(custTex, cx, cy, w, 44f)
        }
        batch.setColor(1f, 1f, 1f, 1f)

        // Draw Frosty the Husky Pup in the left counter wing if widescreen (> 1040 u),
        // or tucked neatly in the right-side apron edge when narrow
        val spillActive = engine.stations.any { it.state == StationState.CLEANUP_LOCKED }
        val highCombo = engine.comboCount >= 5 || engine.stations.any { it.state == StationState.SERVED_ANIM }
        val frostyTex = when {
            spillActive -> sprites.frostyOops
            highCombo -> sprites.frostyCheer
            else -> sprites.frostyIdle
        }
        val wingSpace = -leftX
        if (wingSpace >= 68f) {
            val fHeight = 96f
            val fWidth = fHeight * (frostyTex.width.toFloat() / frostyTex.height.toFloat())
            val fx = leftX + (wingSpace - fWidth) * 0.5f + 8f
            val fy = 152f + if (reducedMotion) 0f else sin(animTime * 3.2f) * 3f
            batch.draw(frostyTex, fx, fy, fWidth, fHeight)
        } else {
            val fHeight = 64f
            val fWidth = fHeight * (frostyTex.width.toFloat() / frostyTex.height.toFloat())
            val fx = rightX - fWidth - 6f
            val fy = 152f
            batch.setColor(1f, 1f, 1f, 0.92f)
            batch.draw(frostyTex, fx, fy, fWidth, fHeight)
            batch.setColor(1f, 1f, 1f, 1f)
        }
    }

    fun drawMascotHatOverlay(
        shapes: ShapeRenderer,
        engine: SlushEngine,
        leftX: Float,
        rightX: Float,
        animTime: Float,
        reducedMotion: Boolean,
    ) {
        val hatId = engine.progress.equippedFrostyHat
        if (hatId == PrizeCatalog.DEFAULT_HAT_ID) return // Frosty's sprite already wears the teal arcade visor!

        val wingSpace = -leftX
        val fHeight: Float
        val fWidth: Float
        val fx: Float
        val fy: Float
        if (wingSpace >= 68f) {
            fHeight = 96f
            fWidth = fHeight * 0.95f
            fx = leftX + (wingSpace - fWidth) * 0.5f + 8f
            fy = 152f + if (reducedMotion) 0f else sin(animTime * 3.2f) * 3f
        } else {
            fHeight = 64f
            fWidth = fHeight * 0.95f
            fx = rightX - fWidth - 6f
            fy = 152f
        }

        val cx = fx + fWidth * 0.5f
        val topY = fy + fHeight * 0.86f
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        when (hatId) {
            "hat_captain_cap" -> {
                shapes.color = captainNavy
                shapes.rect(cx - 18f, topY, 36f, 12f)
                shapes.color = captainBrim
                shapes.rect(cx - 22f, topY - 2f, 44f, 4f)
            }
            "hat_jackpot_crown" -> {
                shapes.color = crownGold
                shapes.rect(cx - 16f, topY, 32f, 8f)
                shapes.triangle(cx - 16f, topY + 8f, cx - 10f, topY + 20f, cx - 4f, topY + 8f)
                shapes.triangle(cx - 6f, topY + 8f, cx, topY + 22f, cx + 6f, topY + 8f)
                shapes.triangle(cx + 4f, topY + 8f, cx + 10f, topY + 20f, cx + 16f, topY + 8f)
            }
        }
        shapes.end()
    }

    private fun resolveTrimColors(trimId: String, animTime: Float) {
        when (trimId) {
            "trim_synthwave_neon" -> {
                val pulse = 0.85f + 0.15f * sin(animTime * 4f)
                trimPrimary.set(0.96f * pulse, 0.62f * pulse, 0.04f, 1f)
                trimHighlight.set(0.13f, 0.83f, 0.93f, 1f)
            }
            "trim_glacier_ice" -> {
                trimPrimary.set(0.22f, 0.74f, 0.97f, 1f)
                trimHighlight.set(0.88f, 0.96f, 1f, 1f)
            }
            else -> {
                trimPrimary.set(0.58f, 0.64f, 0.72f, 1f)
                trimHighlight.set(0.89f, 0.92f, 0.96f, 1f)
            }
        }
    }
}
