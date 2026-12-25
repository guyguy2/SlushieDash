package com.happypuppy.slushiedash.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.slushiedash.sim.CupSize
import com.happypuppy.slushiedash.sim.FlavorId
import com.happypuppy.slushiedash.sim.SimEvent
import com.happypuppy.slushiedash.sim.SlushEngine
import com.happypuppy.slushiedash.sim.SlushWorld
import com.happypuppy.slushiedash.sim.StationSlot
import com.happypuppy.slushiedash.sim.StationState
import com.happypuppy.slushiedash.ui.GameUiPrimitives
import com.happypuppy.slushiedash.ui.SlushFormatters
import com.happypuppy.slushiedash.ui.SlushTypography
import com.happypuppy.slushiedash.ui.SlushUiPalette
import kotlin.math.cos
import kotlin.math.sin

/**
 * Painter's-order station, tank, rising cup slush, target band, lever pad, and pooled VFX renderer.
 * Zero per-frame allocations inside render passes.
 */
class StationAndCupRenderer(private val sprites: SlushSprites) {
    private val flavorColors = Array(FlavorId.entries.size) { i ->
        hexToColor(FlavorId.entries[i].primaryHex)
    }
    private val flavorHighlights = Array(FlavorId.entries.size) { i ->
        hexToColor(FlavorId.entries[i].highlightHex)
    }
    private val scratchColor = Color()
    private val scratchColor2 = Color()
    private val targetBandColor = Color()
    private val bullseyeColor = Color(1f, 0.96f, 0.45f, 0.95f)
    private val padBgColor = Color(0.085f, 0.125f, 0.23f, 0.95f)
    private val padHeldBgColor = Color(0.14f, 0.22f, 0.36f, 0.98f)
    private val padDisabledBg = Color(0.05f, 0.07f, 0.12f, 0.72f)
    private val tankBubbleColor = Color(1f, 1f, 1f, 0.35f)
    private val tankDisabledColor = Color(0.12f, 0.16f, 0.24f, 0.65f)
    private val cupNeonStripeColor = Color(0.13f, 0.83f, 0.93f, 0.55f)
    private val cupCrystalColor = Color(0.92f, 0.97f, 1f, 0.45f)
    private val cleanupBarBgColor = Color(0.05f, 0.08f, 0.16f, 0.9f)
    private val stationNumberLabels = Array(SlushWorld.STATION_COUNT) { "${it + 1}" }
    private val swirlBadgeLabels = Array(SlushWorld.STATION_COUNT) { SlushFormatters.swirlBadgeLabel(it) }
    private val colorblindPadLabels = Array(FlavorId.entries.size) { i ->
        SlushFormatters.colorblindStationPadLabel(i, FlavorId.entries[i])
    }
    private val layout = GlyphLayout()

    private class Particle {
        var active = false
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var age = 0f
        var life = 0.5f
        var size = 8f
        var isSparkle = false
        val color = Color()
    }

    private class Popup {
        var active = false
        var x = 0f
        var y = 0f
        var age = 0f
        var life = 0.85f
        var text = ""
        val color = Color()
    }

    private val particles = Array(MAX_PARTICLES) { Particle() }
    private val popups = Array(MAX_POPUPS) { Popup() }
    private var rngSeed = 17

    fun resetVfx() {
        for (p in particles) p.active = false
        for (pop in popups) pop.active = false
    }

    fun updateVfx(dt: Float, events: List<SimEvent>, reducedMotion: Boolean) {
        for (ev in events) {
            when (ev) {
                is SimEvent.CupServed -> {
                    val cx = SlushWorld.stationCenterX(ev.station)
                    val label = when {
                        ev.isVip && ev.perfect -> "VIP PERFECT +${ev.points}"
                        ev.isVip -> "VIP +${ev.points}"
                        ev.isSwirl -> "SWIRL +${ev.points}"
                        ev.perfect -> "PERFECT! +${ev.points}"
                        else -> "+${ev.points}"
                    }
                    val c = if (ev.perfect || ev.isVip) SlushUiPalette.ACCENT_WARN else SlushUiPalette.ACCENT_SUCCESS
                    spawnPopup(cx, 305f, label, c)
                    if (ev.timeBonus > 0f) {
                        val secStr = SlushFormatters.formatTimeBonus(ev.timeBonus)
                        spawnPopup(cx, 330f, secStr, SlushUiPalette.ACCENT_PRIMARY)
                    }
                    if (!reducedMotion) {
                        spawnBurst(cx, 250f, FlavorId.forStation(ev.station), if (ev.perfect) 10 else 5, sparkle = true)
                    }
                }
                is SimEvent.OverflowSpill -> {
                    val cx = SlushWorld.stationCenterX(ev.station)
                    spawnPopup(cx, 290f, "SPILL!", SlushUiPalette.ACCENT_DANGER)
                    if (!reducedMotion) {
                        spawnBurst(cx, 190f, FlavorId.forStation(ev.station), 12, sparkle = false)
                    }
                }
                is SimEvent.Underfill -> {
                    // Persistent "TOP OFF!" badge renders cleanly above the cup while underfillPulseTimer > 0
                }
                is SimEvent.EmptyDripWarn -> {
                    // Persistent "NO CUP!" badge renders cleanly above the rinse bar
                }
                is SimEvent.ComboTierUp -> {
                    spawnPopup(SlushWorld.WORLD_W * 0.5f, 360f, "FROST x${ev.multiplier}!", SlushUiPalette.ACCENT_PRIMARY)
                }
                else -> {}
            }
        }

        for (p in particles) {
            if (!p.active) continue
            p.age += dt
            if (p.age >= p.life) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy -= 260f * dt
        }
        for (pop in popups) {
            if (!pop.active) continue
            pop.age += dt
            if (pop.age >= pop.life) {
                pop.active = false
                continue
            }
            if (!reducedMotion) {
                pop.y += 38f * dt
            }
        }
    }

    fun drawShapesPass(
        shapes: ShapeRenderer,
        engine: SlushEngine,
        animTime: Float,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        val cupStyle = engine.progress.equippedCupStyle
        val colorblind = engine.progress.settings.colorblindEmblems

        for (slot in engine.stations) {
            val cx = SlushWorld.stationCenterX(slot.stationIndex)
            val left = SlushWorld.stationLeft(slot.stationIndex)
            val fIdx = slot.flavor.stationIndex
            val fCol = flavorColors[fIdx]
            val fHi = flavorHighlights[fIdx]

            // 1. Top Band: Translucent Tank Slush Fill (inside glass body area)
            val tankTex = sprites.tankGlassBody
            val tankH = 96f
            val tankDrawW = tankH * (tankTex.width.toFloat() / tankTex.height.toFloat())
            val tankW = tankDrawW - 10f
            val tankLiquidH = 74f
            val tankX = cx - tankW * 0.5f
            val tankY = 382f
            if (slot.enabled) {
                scratchColor.set(fCol.r, fCol.g, fCol.b, 0.78f)
                shapes.color = scratchColor
                shapes.rect(tankX, tankY, tankW, tankLiquidH)
                val waveOff = if (reducedMotion) 0f else sin(animTime * 3.5f + slot.stationIndex) * 4f
                scratchColor.set(fHi.r, fHi.g, fHi.b, 0.55f)
                shapes.color = scratchColor
                shapes.rect(tankX + 2f, tankY + tankLiquidH - 12f + waveOff * 0.4f, tankW - 4f, 10f)
                // Animated tank frost bubbles
                if (!reducedMotion) {
                    shapes.color = tankBubbleColor
                    for (b in 0 until 3) {
                        val bx = tankX + 10f + b * 12f
                        val by = tankY + ((animTime * 28f + b * 23f + slot.stationIndex * 11f) % (tankLiquidH - 14f)) + 4f
                        shapes.circle(bx, by, 3f, 10)
                    }
                }
            } else {
                shapes.color = tankDisabledColor
                shapes.rect(tankX, tankY, tankW, tankLiquidH)
            }

            // 2. Middle Band: Active Cup Slush, Pour Stream & Target Fill Line
            val order = slot.order
            if (slot.enabled && order != null && slot.state != StationState.CLEANUP_LOCKED && slot.state != StationState.IDLE) {
                val shellTex = sprites.cupShell(order.cupSize)
                val cupH = cupHeightFor(order.cupSize)
                val cupW = cupH * (shellTex.width.toFloat() / shellTex.height.toFloat())
                val cupCenterX = computeCupCenterX(slot)
                val cupY = computeCupBottomY(slot)
                val cupLeft = cupCenterX - cupW * 0.5f

                // Pouring stream from nozzle tip (y = 356) down to cup slush level
                if (slot.state == StationState.POURING || slot.state == StationState.DRIP_SETTLING) {
                    val streamW = if (slot.state == StationState.POURING) 10f else 4f
                    val fillTopY = cupY + (cupH - 14f) * slot.fillLevel.coerceIn(0f, 1.05f)
                    shapes.color = fCol
                    shapes.rect(cupCenterX - streamW * 0.5f, fillTopY, streamW, (358f - fillTopY).coerceAtLeast(8f))
                    shapes.color = fHi
                    shapes.rect(cupCenterX - streamW * 0.2f, fillTopY, streamW * 0.4f, (358f - fillTopY).coerceAtLeast(8f))
                }

                // Rising slush inside tapered cup (clamped smoothly to rim)
                val bottomHalfW = cupW * 0.25f
                val topHalfW = cupW * 0.37f
                val maxLiquidH = cupH - 12f
                val fillNorm = slot.fillLevel.coerceIn(0f, 1.04f)
                if (fillNorm > 0.005f) {
                    val bottomFlavor = slot.bottomLayerFlavor
                    val bottomNorm = slot.bottomLayerFill.coerceIn(0f, fillNorm)
                    if (bottomFlavor != null && bottomNorm > 0.005f) {
                        val bCol = flavorColors[bottomFlavor.stationIndex]
                        drawTaperedFillSegment(shapes, cupCenterX, cupY + 4f, maxLiquidH, bottomHalfW, topHalfW, 0f, bottomNorm, bCol)
                        if (fillNorm > bottomNorm + 0.005f) {
                            drawTaperedFillSegment(shapes, cupCenterX, cupY + 4f, maxLiquidH, bottomHalfW, topHalfW, bottomNorm, fillNorm, fCol)
                            val surfaceY = cupY + 4f + maxLiquidH * fillNorm
                            val surfHW = bottomHalfW + (topHalfW - bottomHalfW) * fillNorm.coerceIn(0f, 1f)
                            shapes.color = fHi
                            shapes.rect(cupCenterX - surfHW + 2f, surfaceY - 5f, surfHW * 2f - 4f, 5f)
                        }
                    } else {
                        drawTaperedFillSegment(shapes, cupCenterX, cupY + 4f, maxLiquidH, bottomHalfW, topHalfW, 0f, fillNorm, fCol)
                        val surfaceY = cupY + 4f + maxLiquidH * fillNorm
                        val surfHW = bottomHalfW + (topHalfW - bottomHalfW) * fillNorm.coerceIn(0f, 1f)
                        shapes.color = fHi
                        shapes.rect(cupCenterX - surfHW + 2f, surfaceY - 5f, surfHW * 2f - 4f, 5f)
                    }
                }

                // Equipped Cup Style accent overlay
                if (cupStyle == "cup_neon_stripes") {
                    shapes.color = cupNeonStripeColor
                    shapes.rect(cupCenterX - bottomHalfW + 3f, cupY + 10f, 3f, maxLiquidH * 0.72f)
                    shapes.rect(cupCenterX + bottomHalfW - 6f, cupY + 10f, 3f, maxLiquidH * 0.72f)
                } else if (cupStyle == "cup_frost_crystal") {
                    shapes.color = cupCrystalColor
                    shapes.triangle(
                        cupCenterX, cupY + maxLiquidH * 0.6f,
                        cupCenterX - 10f, cupY + maxLiquidH * 0.3f,
                        cupCenterX + 10f, cupY + maxLiquidH * 0.3f,
                    )
                }

                // Target fill band + Bullseye marker
                if (slot.state != StationState.SERVED_ANIM) {
                    val zoneMinY = cupY + 4f + maxLiquidH * order.targetMin
                    val zoneMaxY = cupY + 4f + maxLiquidH * order.targetMax
                    val inZone = slot.fillLevel in order.targetMin..order.targetMax
                    val glowPulse = if (inZone) 0.55f else 0.32f
                    if (inZone) {
                        targetBandColor.set(0.20f, 0.83f, 0.60f, glowPulse)
                    } else {
                        targetBandColor.set(0.96f, 0.62f, 0.04f, glowPulse)
                    }
                    shapes.color = targetBandColor
                    shapes.rect(cupLeft - 6f, zoneMinY, cupW + 12f, (zoneMaxY - zoneMinY).coerceAtLeast(4f))

                    val bullMidY = cupY + 4f + maxLiquidH * ((order.bullseyeMin + order.bullseyeMax) * 0.5f)
                    shapes.color = bullseyeColor
                    shapes.rect(cupLeft - 10f, bullMidY - 1.5f, cupW + 20f, 3f)
                }
            }

            // Cleanup / Empty-drip progress bar
            if (slot.state == StationState.CLEANUP_LOCKED || slot.state == StationState.EMPTY_DRIP_WARN) {
                val frac = if (slot.stateDuration > 0f) (1f - slot.stateTimer / slot.stateDuration).coerceIn(0f, 1f) else 0f
                shapes.color = cleanupBarBgColor
                shapes.rect(cx - 48f, StationCleanupLayout.PROGRESS_BAR_Y, 96f, StationCleanupLayout.PROGRESS_BAR_H)
                shapes.color = if (slot.state == StationState.CLEANUP_LOCKED) SlushUiPalette.ACCENT_DANGER else SlushUiPalette.ACCENT_WARN
                shapes.rect(cx - 46f, StationCleanupLayout.PROGRESS_BAR_Y + 2f, 92f * frac, StationCleanupLayout.PROGRESS_BAR_H - 4f)
            }

            // 3. Bottom Band: Tactile Pull-Handle Pad (y = 14..130, 156x116 u)
            val padX = left + 10f
            val padY = SlushWorld.HANDLE_BOTTOM
            val padW = SlushWorld.STATION_WIDTH - 20f
            val padH = SlushWorld.HANDLE_TOP - SlushWorld.HANDLE_BOTTOM
            val disabled = !slot.enabled || slot.state == StationState.CLEANUP_LOCKED || slot.splashStunTimer > 0f
            val borderColor = when {
                disabled -> SlushUiPalette.BORDER_SUBTLE
                slot.leverHeld -> fHi
                slot.order != null -> fCol
                else -> SlushUiPalette.BORDER_SUBTLE
            }
            val fillColor = when {
                disabled -> padDisabledBg
                slot.leverHeld -> padHeldBgColor
                else -> padBgColor
            }
            GameUiPrimitives.drawRoundedRectFilled(shapes, padX - 2f, padY - 2f, padW + 4f, padH + 4f, 14f, borderColor)
            GameUiPrimitives.drawRoundedRectFilled(shapes, padX, padY, padW, padH, 12f, fillColor)

            // Flavor strip along top of handle pad (high-contrast pill when colorblind ON)
            val stripH = if (colorblind) 22f else 10f
            shapes.color = if (disabled) SlushUiPalette.BORDER_SUBTLE else fCol
            shapes.rect(padX + 10f, padY + padH - stripH - 6f, padW - 20f, stripH)
        }

        // Pooled particle pass
        for (p in particles) {
            if (!p.active) continue
            val alpha = (1f - p.age / p.life).coerceIn(0f, 1f)
            scratchColor2.set(p.color.r, p.color.g, p.color.b, alpha)
            shapes.color = scratchColor2
            shapes.circle(p.x, p.y, p.size * (0.5f + 0.5f * alpha), 8)
        }

        shapes.end()
    }

    fun drawSpritesAndTextPass(
        batch: SpriteBatch,
        engine: SlushEngine,
        animTime: Float,
        reducedMotion: Boolean,
    ) {
        val font = sprites.arcadeFont
        val colorblind = engine.progress.settings.colorblindEmblems

        for (slot in engine.stations) {
            val cx = SlushWorld.stationCenterX(slot.stationIndex)
            val left = SlushWorld.stationLeft(slot.stationIndex)
            val order = slot.order

            // 1. Top Band: Tank glass, nozzle & tank emblem
            if (!slot.enabled) {
                batch.setColor(0.45f, 0.50f, 0.60f, 0.70f)
            } else {
                batch.setColor(1f, 1f, 1f, 1f)
            }
            val tankTex = sprites.tankGlassBody
            val tankDrawW = 96f * (tankTex.width.toFloat() / tankTex.height.toFloat())
            batch.draw(tankTex, cx - tankDrawW * 0.5f, 372f, tankDrawW, 96f)

            val nozzleTex = if (slot.state == StationState.POURING) sprites.nozzleOpen else sprites.nozzleIdle
            val nozH = 34f
            val nozW = nozH * (nozzleTex.width.toFloat() / nozzleTex.height.toFloat())
            batch.draw(nozzleTex, cx - nozW * 0.5f, 348f, nozW, nozH)

            val emblemTex = sprites.emblem(slot.flavor)
            val embSize = if (colorblind) 30f else 24f
            batch.draw(emblemTex, cx - embSize * 0.5f, 408f, embSize, embSize)

            // 2. Middle Band: Drip grate, cup shell, VIP crown, dome lid, sponge cleanup
            batch.setColor(1f, 1f, 1f, 1f)
            val grateTex = if (slot.state == StationState.CLEANUP_LOCKED || slot.state == StationState.EMPTY_DRIP_WARN) {
                sprites.dripGrateSpill
            } else {
                sprites.dripGrateClean
            }
            val grateH = 32f
            val grateW = grateH * (grateTex.width.toFloat() / grateTex.height.toFloat())
            batch.draw(grateTex, cx - grateW * 0.5f, 142f, grateW, grateH)

            if (slot.enabled && order != null && slot.state != StationState.CLEANUP_LOCKED && slot.state != StationState.IDLE) {
                val shellTex = sprites.cupShell(order.cupSize)
                val cupH = cupHeightFor(order.cupSize)
                val cupW = cupH * (shellTex.width.toFloat() / shellTex.height.toFloat())
                val cupCenterX = computeCupCenterX(slot)
                val cupY = computeCupBottomY(slot)
                batch.draw(shellTex, cupCenterX - cupW * 0.5f, cupY, cupW, cupH)

                if (order.isVip) {
                    val crownTex = sprites.cupVipCrownRing
                    val crownH = 26f
                    val crownW = cupW * 0.92f
                    batch.draw(crownTex, cupCenterX - crownW * 0.5f, cupY + cupH - 10f, crownW, crownH)
                }

                if (slot.state == StationState.SERVED_ANIM) {
                    val lidTex = sprites.cupDomeLid
                    val snapFrac = (slot.stateTimer / slot.stateDuration.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                    val dropOffset = (1f - snapFrac) * 28f
                    val lidH = 36f
                    val lidW = cupW * 0.96f
                    batch.draw(lidTex, cupCenterX - lidW * 0.5f, cupY + cupH - 8f + dropOffset, lidW, lidH)
                }

                // Order badge hints (SWIRL arrow + destination flavor emblem / TOP OFF)
                if (order.isSwirl && order.swirlStage == 0) {
                    val destFlavor = order.secondaryFlavor ?: slot.flavor
                    val destIdx = destFlavor.stationIndex
                    val badgeLabel = swirlBadgeLabels[destIdx]
                    val badgeY = cupY + cupH + 16f
                    val destEmbSize = SWIRL_DEST_EMBLEM_SIZE
                    val destEmbGap = SWIRL_DEST_EMBLEM_GAP
                    font.data.setScale(SlushTypography.WORLD_BADGE)
                    layout.setText(font, badgeLabel)
                    val totalW = layout.width + destEmbGap + destEmbSize
                    val startX = cupCenterX - totalW * 0.5f
                    GameUiPrimitives.drawLeftText(
                        batch,
                        font,
                        layout,
                        badgeLabel,
                        startX,
                        badgeY,
                        scale = SlushTypography.WORLD_BADGE,
                        color = SlushUiPalette.ACCENT_PRIMARY,
                    )
                    batch.draw(
                        sprites.emblem(destFlavor),
                        startX + layout.width + destEmbGap,
                        badgeY - destEmbSize * 0.5f,
                        destEmbSize,
                        destEmbSize,
                    )
                } else if (slot.underfillPulseTimer > 0f) {
                    GameUiPrimitives.drawCenteredText(
                        batch,
                        font,
                        layout,
                        "TOP OFF!",
                        cupCenterX,
                        cupY + cupH + 16f,
                        scale = SlushTypography.WORLD_ALERT,
                        color = SlushUiPalette.ACCENT_WARN,
                    )
                } else if (order.isVip) {
                    GameUiPrimitives.drawCenteredText(
                        batch,
                        font,
                        layout,
                        "VIP 3X",
                        cupCenterX,
                        cupY + cupH + 26f,
                        scale = SlushTypography.WORLD_BADGE,
                        color = SlushUiPalette.ACCENT_WARN,
                    )
                }
            }

            if (slot.state == StationState.CLEANUP_LOCKED) {
                val scrubX = if (reducedMotion) 0f else sin(animTime * 18f) * 24f
                val spongeTex = sprites.propSpongeMop
                val sH = StationCleanupLayout.SPONGE_H
                val sW = sH * (spongeTex.width.toFloat() / spongeTex.height.toFloat())
                batch.draw(spongeTex, cx - sW * 0.5f + scrubX, StationCleanupLayout.SPONGE_Y, sW, sH)
                val splatSize = StationCleanupLayout.SPLAT_SIZE
                batch.draw(
                    sprites.fxSlushSplat,
                    cx - splatSize * 0.5f,
                    StationCleanupLayout.SPLAT_Y,
                    splatSize,
                    splatSize,
                )
                GameUiPrimitives.drawCenteredText(
                    batch,
                    font,
                    layout,
                    "CLEANING!",
                    cx,
                    292f,
                    scale = SlushTypography.WORLD_ALERT,
                    color = SlushUiPalette.ACCENT_DANGER,
                )
            } else if (slot.state == StationState.EMPTY_DRIP_WARN) {
                GameUiPrimitives.drawCenteredText(
                    batch,
                    font,
                    layout,
                    "NO CUP! RINSE",
                    cx,
                    224f,
                    scale = SlushTypography.WORLD_BADGE,
                    color = SlushUiPalette.ACCENT_WARN,
                )
            } else if (slot.splashStunTimer > 0f) {
                GameUiPrimitives.drawCenteredText(
                    batch,
                    font,
                    layout,
                    "SPLASHED!",
                    cx,
                    240f,
                    scale = SlushTypography.WORLD_BADGE,
                    color = SlushUiPalette.ACCENT_DANGER,
                )
            }

            // 3. Bottom Band: Lever shaft + flavor knob + accessible flavor emblem
            val pulled = slot.leverVisualPull > 0.45f
            val shaftTex = if (pulled) sprites.leverShaftDown else sprites.leverShaftUp
            val shaftH = 48f
            val shaftW = shaftH * (shaftTex.width.toFloat() / shaftTex.height.toFloat()).coerceIn(0.25f, 0.7f)
            val leverX = cx - 22f
            val knobY = 82f - slot.leverVisualPull * 34f
            if (!slot.enabled) batch.setColor(0.45f, 0.50f, 0.60f, 0.65f) else batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(shaftTex, leverX - shaftW * 0.5f, 44f, shaftW, shaftH)

            val knobTex = sprites.knob(slot.flavor)
            val knobH = 38f
            val knobW = knobH * (knobTex.width.toFloat() / knobTex.height.toFloat())
            batch.draw(knobTex, leverX - knobW * 0.5f, knobY - knobH * 0.4f, knobW, knobH)

            // Accessible emblem + optional large text badge on right half of handle pad
            val padEmbSize = if (colorblind) 40f else 30f
            val badgeX = cx + 28f - padEmbSize * 0.5f
            val badgeY = if (colorblind) 52f else 56f
            batch.draw(emblemTex, badgeX, badgeY, padEmbSize, padEmbSize)

            batch.setColor(1f, 1f, 1f, 1f)
            if (colorblind) {
                GameUiPrimitives.drawCenteredText(
                    batch,
                    font,
                    layout,
                    colorblindPadLabels[slot.stationIndex],
                    cx,
                    28f,
                    scale = SlushTypography.WORLD_BADGE,
                    color = SlushUiPalette.TEXT_PRIMARY,
                )
            } else {
                GameUiPrimitives.drawCenteredText(
                    batch,
                    font,
                    layout,
                    stationNumberLabels[slot.stationIndex],
                    cx + 28f,
                    28f,
                    scale = SlushTypography.WORLD_BADGE,
                    color = SlushUiPalette.TEXT_SECONDARY,
                )
            }
        }

        // Floating score / feedback popups
        for (pop in popups) {
            if (!pop.active) continue
            val alpha = (1f - (pop.age / pop.life) * 0.7f).coerceIn(0f, 1f)
            scratchColor.set(pop.color.r, pop.color.g, pop.color.b, alpha)
            GameUiPrimitives.drawCenteredText(batch, font, layout, pop.text, pop.x, pop.y, scale = SlushTypography.WORLD_POPUP, color = scratchColor)
        }
    }

    private fun computeCupCenterX(slot: StationSlot): Float {
        if (slot.state == StationState.SWIRL_TRANSFER) {
            val fromX = SlushWorld.stationCenterX(slot.swirlFromStation)
            val toX = SlushWorld.stationCenterX(slot.swirlToStation)
            return fromX + (toX - fromX) * slot.swirlProgress
        }
        return SlushWorld.stationCenterX(slot.stationIndex)
    }

    private fun computeCupBottomY(slot: StationSlot): Float {
        val base = SlushWorld.CUP_BOTTOM + 16f
        return when (slot.state) {
            StationState.CUP_ENTERING -> {
                val frac = (slot.stateTimer / slot.stateDuration.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                base + (1f - frac) * 32f
            }
            StationState.SWIRL_TRANSFER -> {
                val arc = sin(slot.swirlProgress * Math.PI).toFloat() * 24f
                base + arc
            }
            else -> base
        }
    }

    private fun drawTaperedFillSegment(
        shapes: ShapeRenderer,
        cx: Float,
        baseY: Float,
        maxH: Float,
        bottomHalfW: Float,
        topHalfW: Float,
        fromFrac: Float,
        toFrac: Float,
        color: Color,
    ) {
        val f0 = fromFrac.coerceIn(0f, 1f)
        val f1 = toFrac.coerceIn(f0, 1.04f)
        val y0 = baseY + maxH * f0
        val y1 = baseY + maxH * f1
        val hw0 = bottomHalfW + (topHalfW - bottomHalfW) * f0
        val hw1 = bottomHalfW + (topHalfW - bottomHalfW) * f1.coerceAtMost(1f)
        shapes.color = color
        shapes.triangle(cx - hw0, y0, cx + hw0, y0, cx + hw1, y1)
        shapes.triangle(cx - hw0, y0, cx + hw1, y1, cx - hw1, y1)
    }

    private fun cupHeightFor(size: CupSize): Float = when (size) {
        CupSize.SMALL -> 82f
        CupSize.MEDIUM -> 102f
        CupSize.LARGE -> 122f
        CupSize.MEGA -> 138f
    }

    private fun spawnBurst(x: Float, y: Float, flavor: FlavorId, count: Int, sparkle: Boolean) {
        val col = flavorHighlights[flavor.stationIndex]
        var spawned = 0
        for (p in particles) {
            if (p.active) continue
            rngSeed = rngSeed * 1664525 + 1013904223
            val angle = ((rngSeed ushr 16) and 0xFF) / 255f * 6.283f
            val speed = 60f + ((rngSeed ushr 8) and 0x7F)
            p.active = true
            p.x = x
            p.y = y
            p.vx = cos(angle) * speed
            p.vy = sin(angle).coerceAtLeast(0.2f) * speed + 60f
            p.age = 0f
            p.life = if (sparkle) 0.55f else 0.45f
            p.size = if (sparkle) 5f else 7f
            p.isSparkle = sparkle
            p.color.set(col)
            spawned++
            if (spawned >= count) break
        }
    }

    private fun spawnPopup(x: Float, y: Float, text: String, color: Color) {
        for (pop in popups) {
            if (!pop.active) {
                pop.active = true
                pop.x = x
                pop.y = y
                pop.age = 0f
                pop.life = 0.90f
                pop.text = text
                pop.color.set(color)
                return
            }
        }
    }

    companion object {
        private const val MAX_PARTICLES = 64
        private const val MAX_POPUPS = 16
        const val SWIRL_DEST_EMBLEM_SIZE = 18f
        const val SWIRL_DEST_EMBLEM_GAP = 4f

        private fun hexToColor(hex: Int): Color {
            val r = ((hex ushr 16) and 0xFF) / 255f
            val g = ((hex ushr 8) and 0xFF) / 255f
            val b = (hex and 0xFF) / 255f
            return Color(r, g, b, 1f)
        }
    }
}
