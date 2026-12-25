package com.happypuppy.slushiedash.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.slushiedash.render.SlushSprites
import com.happypuppy.slushiedash.sim.GameMode
import com.happypuppy.slushiedash.sim.GamePhase
import com.happypuppy.slushiedash.sim.ModeAndShiftCatalog
import com.happypuppy.slushiedash.sim.PrizeCatalog
import com.happypuppy.slushiedash.sim.PrizeSlot
import com.happypuppy.slushiedash.sim.RushDifficulty
import com.happypuppy.slushiedash.sim.SlushEngine
import com.happypuppy.slushiedash.sim.SlushWorld

enum class ModalOverlay {
    NONE,
    SETTINGS,
    ABOUT,
    CONFIRM_RESET,
}

sealed interface HudAction {
    data object SkipIntro : HudAction
    data class SelectDifficulty(val difficulty: RushDifficulty) : HudAction
    data object StartRush : HudAction
    data object OpenShiftSelect : HudAction
    data object StartEndless : HudAction
    data object OpenPrizeCounter : HudAction
    data class StartShift(val shiftIndex: Int) : HudAction
    data class PurchaseOrEquipPrize(val itemId: String) : HudAction
    data object PauseGame : HudAction
    data object ResumeGame : HudAction
    data object RestartGame : HudAction
    data object NextShift : HudAction
    data object ReturnToMenu : HudAction
    data object OpenSettings : HudAction
    data object OpenAbout : HudAction
    data object CloseOverlay : HudAction
    data object ToggleSound : HudAction
    data object ToggleMusic : HudAction
    data object ToggleHaptics : HudAction
    data object ToggleColorblind : HudAction
    data object ToggleReducedMotion : HudAction
    data object ToggleSwirlInArcade : HudAction
    data object PromptResetProgress : HudAction
    data object ConfirmResetProgress : HudAction
    data object CancelResetProgress : HudAction
    data object OpenPrivacyPolicy : HudAction
    data object OpenRateApp : HudAction
}

/**
 * Option A dark-first HUD bar, mode cards, 12-shift selector, Prize Counter,
 * Results summary, Pause, grouped Settings, About, and Startup Intro renderer.
 */
class SlushHudAndModals(
    private val sprites: SlushSprites,
    private val buildInfo: AppBuildInfo,
) {
    var modalOverlay: ModalOverlay = ModalOverlay.NONE
        private set

    private val layout = GlyphLayout()
    private val touchVec = Vector2()

    // Reusable dynamic HUD rects (zero per-frame allocation)
    private val btnPauseHit = HitRect()
    private val btnPauseVisual = HitRect()
    private val modePillRect = HitRect()
    private val comboChipRect = HitRect()

    // Precomputed static labels & reusable StringBuilders for zero-GC gameplay HUD
    private val shiftTagLabels = Array(12) { "SHIFT ${it + 1}" }
    private val prizeColTitles = arrayOf(
        PrizeSlot.CUP_STYLE.label,
        PrizeSlot.COUNTER_TRIM.label,
        PrizeSlot.FROSTY_HAT.label,
    )
    private val cupsSb = StringBuilder(16)
    private val spillsSb = StringBuilder(12)
    private val comboSb = StringBuilder(16)
    private val timerSb = StringBuilder(10)
    private val scoreSb = StringBuilder(16)
    private val badgeSb = StringBuilder(16)

    private var lastCupsServed: Int = -1
    private var lastCupQuota: Int = -1
    private var lastSpillCount: Int = -1
    private var lastComboMult: Int = -1
    private var lastComboCount: Int = -1
    private var lastTimerTenths: Int = -1
    private var lastScore: Int = -1
    private var lastBadgeMode: GameMode? = null
    private var lastBadgeValue: Int = -1

    // Reusable splash tint colors (zero per-frame allocation)
    private val splashBackdropColor = Color(0.043f, 0.063f, 0.125f, 1f)
    private val splashBarBgColor = Color(0.11f, 0.16f, 0.28f, 1f)
    private val splashBarFillColor = Color(0.133f, 0.827f, 0.933f, 1f)
    private val splashPrimaryColor = Color(0.97f, 0.98f, 0.99f, 1f)
    private val splashSecondaryColor = Color(0.58f, 0.64f, 0.72f, 1f)
    private val splashAccentColor = Color(0.13f, 0.83f, 0.93f, 1f)
    private val titleScrimColor = Color(0.027f, 0.043f, 0.086f, 0.64f)

    private var returnOverlayAfterAbout: ModalOverlay = ModalOverlay.NONE

    val isBlockingGameplayInput: Boolean
        get() = modalOverlay != ModalOverlay.NONE

    fun openSettings() {
        modalOverlay = ModalOverlay.SETTINGS
    }

    fun openAbout(fromOverlay: ModalOverlay = modalOverlay) {
        returnOverlayAfterAbout = fromOverlay
        modalOverlay = ModalOverlay.ABOUT
    }

    fun promptResetConfirmation() {
        modalOverlay = ModalOverlay.CONFIRM_RESET
    }

    fun closeOverlay() {
        modalOverlay = when (modalOverlay) {
            ModalOverlay.ABOUT -> returnOverlayAfterAbout
            ModalOverlay.CONFIRM_RESET -> ModalOverlay.SETTINGS
            else -> ModalOverlay.NONE
        }
    }

    fun handleTouchDown(
        viewport: Viewport,
        screenX: Int,
        screenY: Int,
        engine: SlushEngine,
        splashActive: Boolean,
        safeInsets: WorldSafeInsets = WorldSafeInsets.ZERO,
    ): HudAction? {
        if (splashActive) return HudAction.SkipIntro

        touchVec.set(screenX.toFloat(), screenY.toFloat())
        viewport.unproject(touchVec)
        val wx = touchVec.x
        val wy = touchVec.y

        val leftX = viewport.camera.position.x - viewport.worldWidth * 0.5f
        val rightX = leftX + viewport.worldWidth
        SlushUiLayout.Hud.pauseButtonRect(rightX, btnPauseHit, safeInsets)

        // Modal overlays consume all pointer input cleanly
        when (modalOverlay) {
            ModalOverlay.CONFIRM_RESET -> {
                if (SlushUiLayout.ConfirmReset.btnCancel.contains(wx, wy)) return HudAction.CancelResetProgress
                if (SlushUiLayout.ConfirmReset.btnConfirm.contains(wx, wy)) return HudAction.ConfirmResetProgress
                return null
            }
            ModalOverlay.ABOUT -> {
                if (SlushUiLayout.About.btnPrivacy.contains(wx, wy)) return HudAction.OpenPrivacyPolicy
                if (SlushUiLayout.About.btnRate.contains(wx, wy)) return HudAction.OpenRateApp
                if (SlushUiLayout.About.btnBack.contains(wx, wy) || SlushUiLayout.About.btnCloseTop.contains(wx, wy)) return HudAction.CloseOverlay
                return null
            }
            ModalOverlay.SETTINGS -> {
                val s = SlushUiLayout.Settings
                if (s.btnMusic.contains(wx, wy)) return HudAction.ToggleMusic
                if (s.btnSound.contains(wx, wy)) return HudAction.ToggleSound
                if (s.btnHaptics.contains(wx, wy)) return HudAction.ToggleHaptics
                if (s.btnColorblind.contains(wx, wy)) return HudAction.ToggleColorblind
                if (s.btnReducedMotion.contains(wx, wy)) return HudAction.ToggleReducedMotion
                if (s.btnSwirlArcade.contains(wx, wy)) return HudAction.ToggleSwirlInArcade
                if (s.btnReset.contains(wx, wy)) return HudAction.PromptResetProgress
                if (s.btnAbout.contains(wx, wy)) return HudAction.OpenAbout
                if (s.btnClose.contains(wx, wy) || s.btnCloseTop.contains(wx, wy)) return HudAction.CloseOverlay
                return null
            }
            ModalOverlay.NONE -> {}
        }

        return when (engine.phase) {
            GamePhase.INTRO -> HudAction.SkipIntro
            GamePhase.READY -> {
                val t = SlushUiLayout.Title
                when {
                    t.btnPrize.contains(wx, wy) -> HudAction.OpenPrizeCounter
                    t.btnSettings.contains(wx, wy) -> HudAction.OpenSettings
                    t.btnAbout.contains(wx, wy) -> HudAction.OpenAbout
                    t.btnDiffCasual.contains(wx, wy) -> HudAction.SelectDifficulty(RushDifficulty.CASUAL)
                    t.btnDiffArcade.contains(wx, wy) -> HudAction.SelectDifficulty(RushDifficulty.ARCADE)
                    t.btnDiffPro.contains(wx, wy) -> HudAction.SelectDifficulty(RushDifficulty.DB_PRO)
                    t.btnPlayRush.contains(wx, wy) -> HudAction.StartRush
                    t.btnPlayCampaign.contains(wx, wy) -> HudAction.OpenShiftSelect
                    t.btnPlayEndless.contains(wx, wy) -> HudAction.StartEndless
                    else -> null
                }
            }
            GamePhase.SHIFT_SELECT -> {
                val sh = SlushUiLayout.ShiftSelect
                if (sh.btnBack.contains(wx, wy)) return HudAction.ReturnToMenu
                for (i in sh.shiftCards.indices) {
                    if (sh.shiftCards[i].contains(wx, wy)) return HudAction.StartShift(i)
                }
                null
            }
            GamePhase.PRIZE_COUNTER -> {
                val pr = SlushUiLayout.PrizeCounter
                if (pr.btnBack.contains(wx, wy)) return HudAction.ReturnToMenu
                for (i in pr.prizeCards.indices) {
                    if (pr.prizeCards[i].contains(wx, wy)) {
                        return HudAction.PurchaseOrEquipPrize(PrizeCatalog.ITEMS[i].id)
                    }
                }
                null
            }
            GamePhase.COUNTDOWN, GamePhase.PLAYING -> {
                if (btnPauseHit.contains(wx, wy)) HudAction.PauseGame else null
            }
            GamePhase.PAUSED -> {
                val p = SlushUiLayout.Pause
                when {
                    p.btnResume.contains(wx, wy) -> HudAction.ResumeGame
                    p.btnRestart.contains(wx, wy) -> HudAction.RestartGame
                    p.btnSettings.contains(wx, wy) -> HudAction.OpenSettings
                    p.btnMenu.contains(wx, wy) -> HudAction.ReturnToMenu
                    else -> null
                }
            }
            GamePhase.JACKPOT_WIN, GamePhase.SHIFT_COMPLETE, GamePhase.TIME_UP -> {
                val r = SlushUiLayout.Results
                when {
                    r.btnPrimary.contains(wx, wy) -> {
                        if (engine.phase == GamePhase.SHIFT_COMPLETE && engine.selectedShiftIndex < 11) {
                            HudAction.NextShift
                        } else {
                            HudAction.RestartGame
                        }
                    }
                    r.btnPrize.contains(wx, wy) -> HudAction.OpenPrizeCounter
                    r.btnMenu.contains(wx, wy) -> HudAction.ReturnToMenu
                    else -> null
                }
            }
        }
    }

    fun draw(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        viewport: Viewport,
        engine: SlushEngine,
        splash: StartupSplashController,
        safeInsets: WorldSafeInsets = WorldSafeInsets.ZERO,
    ) {
        val leftX = viewport.camera.position.x - viewport.worldWidth * 0.5f
        val bottomY = viewport.camera.position.y - viewport.worldHeight * 0.5f
        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight
        val rightX = leftX + worldW

        SlushUiLayout.Hud.modePillRect(leftX, modePillRect, safeInsets)
        SlushUiLayout.Hud.comboChipRect(comboChipRect, leftX, safeInsets)
        SlushUiLayout.Hud.pauseButtonRect(rightX, btnPauseHit, safeInsets)
        SlushUiLayout.Hud.pauseButtonVisualRect(rightX, btnPauseVisual, safeInsets)

        // Draw HUD bar during gameplay/countdown/pause
        if (engine.phase == GamePhase.PLAYING ||
            engine.phase == GamePhase.COUNTDOWN ||
            engine.phase == GamePhase.PAUSED
        ) {
            drawTopHudBar(batch, shapes, leftX, rightX, worldW, safeInsets, engine)
        }

        // Countdown banner (3 - 2 - 1 - GO)
        if (engine.phase == GamePhase.COUNTDOWN) {
            drawCountdownOverlay(batch, shapes, engine)
        }

        // Fullscreen Phase screens
        if (modalOverlay == ModalOverlay.NONE) {
            when (engine.phase) {
                GamePhase.READY -> drawTitleScreen(batch, shapes, leftX, bottomY, worldW, worldH, engine)
                GamePhase.SHIFT_SELECT -> drawShiftSelect(batch, shapes, leftX, bottomY, worldW, worldH, engine)
                GamePhase.PRIZE_COUNTER -> drawPrizeCounter(batch, shapes, leftX, bottomY, worldW, worldH, engine)
                GamePhase.PAUSED -> drawPauseModal(batch, shapes, leftX, bottomY, worldW, worldH)
                GamePhase.JACKPOT_WIN, GamePhase.SHIFT_COMPLETE, GamePhase.TIME_UP ->
                    drawResultsModal(batch, shapes, leftX, bottomY, worldW, worldH, engine)
                else -> {}
            }
        } else {
            when (modalOverlay) {
                ModalOverlay.SETTINGS -> drawSettingsModal(batch, shapes, leftX, bottomY, worldW, worldH, engine)
                ModalOverlay.ABOUT -> drawAboutModal(batch, shapes, leftX, bottomY, worldW, worldH)
                ModalOverlay.CONFIRM_RESET -> drawConfirmResetModal(batch, shapes, leftX, bottomY, worldW, worldH)
                ModalOverlay.NONE -> {}
            }
        }

        // Happy Puppy startup intro overlay renders above everything
        if (splash.isActive) {
            drawStartupIntro(batch, shapes, leftX, bottomY, worldW, worldH, splash)
        }
    }

    private fun drawTopHudBar(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        rightX: Float,
        worldW: Float,
        safeInsets: WorldSafeInsets,
        engine: SlushEngine,
    ) {
        val hudL = SlushUiLayout.Hud
        val safeLeftX = hudL.safeLeftX(leftX, safeInsets)
        val safeRightX = hudL.safeRightX(rightX, safeInsets)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = SlushUiPalette.SURFACE_HUD
        shapes.rect(leftX, SlushWorld.HUD_BOTTOM, worldW, SlushWorld.HUD_H)
        shapes.color = SlushUiPalette.BORDER_SUBTLE
        shapes.rect(leftX, SlushWorld.HUD_BOTTOM, worldW, 2f)

        // Mode pill on left
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            modePillRect.x,
            modePillRect.y,
            modePillRect.w,
            modePillRect.h,
            8f,
            SlushUiPalette.SURFACE_ELEVATED,
        )

        // Combo chip near center-left
        val comboMult = engine.comboMultiplier
        val comboColor = if (comboMult >= 2) SlushUiPalette.ACCENT_WARN else SlushUiPalette.SURFACE_ELEVATED
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            comboChipRect.x,
            comboChipRect.y,
            comboChipRect.w,
            comboChipRect.h,
            8f,
            comboColor,
        )

        // Pause button (Tier 1 icon-only; 64u x 48u visual, 64u x 64u hit target)
        GameUiPrimitives.drawButtonFilled(shapes, btnPauseVisual, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_PRIMARY, 10f)
        SlushUiIcons.drawPauseIcon(shapes, btnPauseVisual.centerX, btnPauseVisual.centerY, SlushUiPalette.TEXT_PRIMARY, scale = 1.0f)
        shapes.end()

        val font = sprites.arcadeFont
        val cy = hudL.BAR_CENTER_Y
        batch.begin()
        val modeTag = when (engine.mode) {
            GameMode.RUSH_50 -> engine.difficulty.displayName
            GameMode.SHIFT_CAMPAIGN -> shiftTagLabels[engine.selectedShiftIndex.coerceIn(0, shiftTagLabels.lastIndex)]
            GameMode.ENDLESS_FREEZE -> "ENDLESS"
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, modeTag,
            modePillRect.centerX, cy, SlushTypography.HUD_TAG, SlushUiPalette.ACCENT_PRIMARY,
        )

        if (engine.cupsServed != lastCupsServed || engine.cupQuota != lastCupQuota) {
            lastCupsServed = engine.cupsServed
            lastCupQuota = engine.cupQuota
            cupsSb.setLength(0)
            cupsSb.append(lastCupsServed)
            if (lastCupQuota > 0) {
                cupsSb.append('/').append(lastCupQuota)
            } else {
                cupsSb.append(" CUPS")
            }
        }
        GameUiPrimitives.drawLeftText(
            batch, font, layout, cupsSb,
            safeLeftX + hudL.CUPS_OFFSET_X, cy, SlushTypography.HUD_METRIC, SlushUiPalette.TEXT_PRIMARY,
        )

        if (engine.spillCount != lastSpillCount) {
            lastSpillCount = engine.spillCount
            spillsSb.setLength(0)
            spillsSb.append("SPL ").append(lastSpillCount)
        }
        val spillCol = if (engine.spillCount > 0) SlushUiPalette.ACCENT_DANGER else SlushUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawLeftText(
            batch, font, layout, spillsSb,
            safeLeftX + hudL.SPILLS_OFFSET_X, cy, SlushTypography.HUD_TAG, spillCol,
        )

        if (comboMult != lastComboMult || engine.comboCount != lastComboCount) {
            lastComboMult = comboMult
            lastComboCount = engine.comboCount
            comboSb.setLength(0)
            comboSb.append('x').append(lastComboMult).append(" (").append(lastComboCount).append(')')
        }
        val comboTextColor = if (comboMult >= 2) SlushUiPalette.TEXT_ON_ACCENT else SlushUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, comboSb,
            comboChipRect.centerX, cy, SlushTypography.HUD_TAG, comboTextColor,
        )

        // Large tabular timer in center (pure ASCII, zero-GC)
        val timeColor = when {
            engine.timeRemaining <= 5.0f -> SlushUiPalette.ACCENT_DANGER
            engine.timeRemaining <= 10.0f -> SlushUiPalette.ACCENT_WARN
            else -> SlushUiPalette.TEXT_PRIMARY
        }
        val timerTenths = SlushFormatters.toNonNegativeTenths(engine.timeRemaining)
        if (timerTenths != lastTimerTenths) {
            lastTimerTenths = timerTenths
            SlushFormatters.appendTimerTenths(timerTenths, timerSb)
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, timerSb,
            hudL.TIMER_CENTER_X, cy, SlushTypography.HUD_TIMER, timeColor,
        )

        // Score & Jackpot/Tickets on right
        if (engine.score != lastScore) {
            lastScore = engine.score
            scoreSb.setLength(0)
            scoreSb.append("SCR ").append(lastScore)
        }
        GameUiPrimitives.drawRightText(
            batch, font, layout, scoreSb,
            safeRightX - hudL.SCORE_RIGHT_OFFSET, cy, SlushTypography.HUD_METRIC, SlushUiPalette.TEXT_PRIMARY,
        )

        val badgeVal = if (engine.mode == GameMode.RUSH_50) engine.progress.jackpotPool else engine.progress.tickets
        if (engine.mode != lastBadgeMode || badgeVal != lastBadgeValue) {
            lastBadgeMode = engine.mode
            lastBadgeValue = badgeVal
            badgeSb.setLength(0)
            if (engine.mode == GameMode.RUSH_50) {
                badgeSb.append("JP ")
            } else {
                badgeSb.append("TKT ")
            }
            badgeSb.append(badgeVal)
        }
        batch.draw(
            sprites.hudTicketStrip,
            safeRightX - hudL.TICKET_ICON_RIGHT_OFFSET,
            SlushWorld.HUD_BOTTOM + 14f,
            hudL.TICKET_ICON_SIZE,
            hudL.TICKET_ICON_SIZE,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, badgeSb,
            safeRightX - hudL.TICKET_TEXT_RIGHT_OFFSET, cy, SlushTypography.HUD_TAG, SlushUiPalette.ACCENT_WARN,
        )
        batch.end()
    }

    private fun drawCountdownOverlay(batch: SpriteBatch, shapes: ShapeRenderer, engine: SlushEngine) {
        val num = when {
            engine.countdownTimer > 1.6f -> "3"
            engine.countdownTimer > 0.8f -> "2"
            else -> "1"
        }
        val cd = SlushUiLayout.Countdown
        val c = cd.card
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, c.x - 2f, c.y - 2f, c.w + 4f, c.h + 4f, 18f, SlushUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawRoundedRectFilled(shapes, c.x, c.y, c.w, c.h, 16f, SlushUiPalette.SURFACE_CARD)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, sprites.arcadeFont, layout, num,
            c.centerX, cd.NUMBER_Y, SlushTypography.COUNTDOWN_NUMBER, SlushUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawCenteredText(
            batch, sprites.arcadeFont, layout, "GET READY!",
            c.centerX, cd.READY_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.TEXT_SECONDARY,
        )
        batch.end()
    }

    private fun measureButtonWithIconStartX(
        rect: HitRect,
        font: BitmapFont,
        label: String,
        scale: Float,
    ): Float {
        font.data.setScale(scale)
        layout.setText(font, label)
        val totalW = SlushTypography.BUTTON_ICON_W + SlushTypography.BUTTON_ICON_GAP + layout.width
        return rect.centerX - totalW * 0.5f
    }

    private fun drawTitleScreen(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        engine: SlushEngine,
    ) {
        val t = SlushUiLayout.Title
        val diff = engine.progress.settings.lastDifficulty

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = titleScrimColor
        shapes.rect(leftX, bottomY, worldW, worldH)

        // Header bar
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, t.headerCard.x, t.headerCard.y, t.headerCard.w, t.headerCard.h, 16f, SlushUiPalette.SURFACE_CARD,
        )
        GameUiPrimitives.drawButtonFilled(shapes, t.btnPrize, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_WARN, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, t.btnSettings, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, t.btnAbout, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        SlushUiIcons.drawSettingsGearIcon(
            shapes, t.btnSettings.centerX, t.btnSettings.centerY,
            SlushUiPalette.TEXT_PRIMARY, SlushUiPalette.SURFACE_ELEVATED, scale = 1.0f,
        )
        SlushUiIcons.drawInfoIcon(
            shapes, t.btnAbout.centerX, t.btnAbout.centerY,
            SlushUiPalette.TEXT_PRIMARY, SlushUiPalette.SURFACE_ELEVATED, scale = 1.0f,
        )

        // Mode Card 1: 50-CUP RUSH
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, t.rushCard.x, t.rushCard.y, t.rushCard.w, t.rushCard.h, 16f, SlushUiPalette.SURFACE_CARD,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, t.btnDiffCasual,
            if (diff == RushDifficulty.CASUAL) SlushUiPalette.ACCENT_PRIMARY else SlushUiPalette.SURFACE_ELEVATED,
            SlushUiPalette.BORDER_SUBTLE, 8f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, t.btnDiffArcade,
            if (diff == RushDifficulty.ARCADE) SlushUiPalette.ACCENT_PRIMARY else SlushUiPalette.SURFACE_ELEVATED,
            SlushUiPalette.BORDER_SUBTLE, 8f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, t.btnDiffPro,
            if (diff == RushDifficulty.DB_PRO) SlushUiPalette.ACCENT_WARN else SlushUiPalette.SURFACE_ELEVATED,
            SlushUiPalette.BORDER_SUBTLE, 8f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, t.btnPlayRush, SlushUiPalette.ACCENT_PRIMARY, null, 12f)

        // Mode Card 2: SHIFT CAMPAIGN
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, t.campaignCard.x, t.campaignCard.y, t.campaignCard.w, t.campaignCard.h, 16f, SlushUiPalette.SURFACE_CARD,
        )
        GameUiPrimitives.drawButtonFilled(shapes, t.btnPlayCampaign, SlushUiPalette.ACCENT_SUCCESS, null, 12f)

        // Mode Card 3: ENDLESS FREEZE
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, t.endlessCard.x, t.endlessCard.y, t.endlessCard.w, t.endlessCard.h, 16f, SlushUiPalette.SURFACE_CARD,
        )
        GameUiPrimitives.drawButtonFilled(shapes, t.btnPlayEndless, SlushUiPalette.ACCENT_WARN, null, 12f)
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        // Header Frosty + Title + Ticket wallet + Top buttons
        val fTex = sprites.frostyCheer
        val fh = t.FROSTY_H
        val fw = fh * (fTex.width.toFloat() / fTex.height.toFloat())
        batch.draw(fTex, t.FROSTY_X, t.FROSTY_Y, fw, fh)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "SLUSHIE DASH",
            t.TITLE_X, t.TITLE_Y, SlushTypography.SCREEN_TITLE, SlushUiPalette.ACCENT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "5-STATION ARCADE POURING",
            t.SUBTITLE_X, t.SUBTITLE_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.TEXT_SECONDARY,
        )

        batch.draw(
            sprites.hudTicketStrip,
            t.btnPrize.x + t.PRIZE_ICON_OFFSET_X,
            t.btnPrize.centerY - t.PRIZE_ICON_SIZE * 0.5f,
            t.PRIZE_ICON_SIZE,
            t.PRIZE_ICON_SIZE,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "PRIZES (${engine.progress.tickets})",
            t.btnPrize.x + t.PRIZE_TEXT_OFFSET_X, t.btnPrize.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.ACCENT_WARN,
        )

        // Card 1: 50-Cup Rush
        val rushCx = t.rushCard.centerX
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "50-CUP RUSH",
            rushCx, t.CARD_TITLE_Y, SlushTypography.CARD_TITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "JACKPOT: ${engine.progress.jackpotPool} TICKETS",
            rushCx, t.CARD_SUBTITLE_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, RushDifficulty.CASUAL.displayName,
            t.btnDiffCasual.centerX, t.btnDiffCasual.centerY, SlushTypography.DIFFICULTY_LABEL,
            if (diff == RushDifficulty.CASUAL) SlushUiPalette.TEXT_ON_ACCENT else SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, RushDifficulty.ARCADE.displayName,
            t.btnDiffArcade.centerX, t.btnDiffArcade.centerY, SlushTypography.DIFFICULTY_LABEL,
            if (diff == RushDifficulty.ARCADE) SlushUiPalette.TEXT_ON_ACCENT else SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, RushDifficulty.DB_PRO.displayName,
            t.btnDiffPro.centerX, t.btnDiffPro.centerY, SlushTypography.DIFFICULTY_LABEL,
            if (diff == RushDifficulty.DB_PRO) SlushUiPalette.TEXT_ON_ACCENT else SlushUiPalette.TEXT_PRIMARY,
        )

        val bestScore = engine.progress.rushBestScores[diff] ?: 0
        val bestTime = engine.progress.rushBestTimes[diff]?.let { SlushFormatters.formatTenthsSeconds(it) } ?: "--"
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "${diff.clockSeconds.toInt()}s CLOCK - ${diff.cleanupLockoutSeconds}s SPILL",
            rushCx, t.CARD_DETAIL1_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "BEST: $bestScore  |  FAST: $bestTime",
            rushCx, t.CARD_DETAIL2_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PLAY 50-CUP RUSH",
            t.btnPlayRush.centerX, t.btnPlayRush.centerY, SlushTypography.PRIMARY_CTA, SlushUiPalette.TEXT_ON_ACCENT,
        )

        // Card 2: Shift Campaign
        val campCx = t.campaignCard.centerX
        val totalStars = engine.progress.shiftStars.sum()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SHIFT CAMPAIGN",
            campCx, t.CARD_TITLE_Y, SlushTypography.CARD_TITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "4 VENUES - 12 SHIFTS",
            campCx, t.CARD_SUBTITLE_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.ACCENT_SUCCESS,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "$totalStars / 36 STARS",
            campCx, t.CARD_METRIC_Y, SlushTypography.CARD_HIGHLIGHT, SlushUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "DOUBLE SWIRL CUPS",
            campCx, t.CARD_DETAIL1_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "& VIP GOLDEN CUPS",
            campCx, t.CARD_DETAIL2_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SELECT SHIFT",
            t.btnPlayCampaign.centerX, t.btnPlayCampaign.centerY, SlushTypography.PRIMARY_CTA, SlushUiPalette.TEXT_ON_ACCENT,
        )

        // Card 3: Endless Freeze
        val endCx = t.endlessCard.centerX
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ENDLESS FREEZE",
            endCx, t.CARD_TITLE_Y, SlushTypography.CARD_TITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "30s + TIME PER SERVE",
            endCx, t.CARD_SUBTITLE_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "BEST: ${engine.progress.endlessBestScore}",
            endCx, t.CARD_METRIC_Y, SlushTypography.CARD_HIGHLIGHT, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MOST CUPS: ${engine.progress.endlessBestCups}",
            endCx, t.CARD_DETAIL1_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SPEED RAMPS EVERY 15",
            endCx, t.CARD_DETAIL2_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PLAY ENDLESS",
            t.btnPlayEndless.centerX, t.btnPlayEndless.centerY, SlushTypography.PRIMARY_CTA, SlushUiPalette.TEXT_ON_ACCENT,
        )
        batch.end()
    }

    private fun drawShiftSelect(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        engine: SlushEngine,
    ) {
        val sh = SlushUiLayout.ShiftSelect
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, sh.card, SlushUiPalette.ACCENT_SUCCESS)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in ModeAndShiftCatalog.SHIFTS.indices) {
            val stars = engine.progress.shiftStars.getOrElse(i) { 0 }
            val border = if (stars > 0) SlushUiPalette.ACCENT_SUCCESS else SlushUiPalette.BORDER_SUBTLE
            GameUiPrimitives.drawButtonFilled(shapes, sh.shiftCards[i], SlushUiPalette.SURFACE_ELEVATED, border, 10f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, sh.btnBack, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_PRIMARY, 10f)
        val backStartX = measureButtonWithIconStartX(sh.btnBack, sprites.arcadeFont, "BACK", SlushTypography.BUTTON_LABEL)
        SlushUiIcons.drawBackArrowIcon(
            shapes, backStartX + SlushTypography.BUTTON_ICON_W * 0.5f, sh.btnBack.centerY,
            SlushUiPalette.TEXT_PRIMARY, scale = 0.90f,
        )
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "SHIFT CAMPAIGN (12 SHIFTS)",
            sh.TITLE_X, sh.TITLE_Y, SlushTypography.MODAL_TITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "BACK",
            backStartX + SlushTypography.BUTTON_ICON_W + SlushTypography.BUTTON_ICON_GAP,
            sh.btnBack.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.TEXT_PRIMARY,
        )

        for (i in ModeAndShiftCatalog.SHIFTS.indices) {
            val spec = ModeAndShiftCatalog.SHIFTS[i]
            val r = sh.shiftCards[i]
            val stars = engine.progress.shiftStars.getOrElse(i) { 0 }
            val starStr = "*".repeat(stars) + "-".repeat(3 - stars)
            val tags = buildString {
                append("${spec.activeStations.size}N ${spec.cupQuota}C")
                if (spec.swirlChance > 0f) append(" SWIRL")
                if (spec.vipChance > 0f) append(" VIP")
            }
            GameUiPrimitives.drawLeftText(
                batch, font, layout, "S${spec.shiftNumber} ${spec.title}",
                r.x + sh.TEXT_PAD_X, r.top - sh.TITLE_OFFSET_FROM_TOP, SlushTypography.BODY_SUBTITLE, SlushUiPalette.TEXT_PRIMARY,
            )
            GameUiPrimitives.drawLeftText(
                batch, font, layout, tags,
                r.x + sh.TEXT_PAD_X, r.y + sh.BOTTOM_ROW_OFFSET_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.TEXT_SECONDARY,
            )
            GameUiPrimitives.drawRightText(
                batch, font, layout, starStr,
                r.right - sh.TEXT_PAD_X, r.y + sh.BOTTOM_ROW_OFFSET_Y, SlushTypography.SHIFT_STARS,
                if (stars > 0) SlushUiPalette.ACCENT_WARN else SlushUiPalette.TEXT_SECONDARY,
            )
        }
        batch.end()
    }

    private fun drawPrizeCounter(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        engine: SlushEngine,
    ) {
        val pr = SlushUiLayout.PrizeCounter
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, pr.card, SlushUiPalette.ACCENT_WARN)

        val p = engine.progress
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in PrizeCatalog.ITEMS.indices) {
            val item = PrizeCatalog.ITEMS[i]
            val unlocked = item.id in p.unlockedPrizes
            val equipped = item.id == p.equippedCupStyle || item.id == p.equippedCounterTrim || item.id == p.equippedFrostyHat
            val bg = if (equipped) SlushUiPalette.SURFACE_HUD else SlushUiPalette.SURFACE_ELEVATED
            val border = when {
                equipped -> SlushUiPalette.ACCENT_SUCCESS
                unlocked -> SlushUiPalette.ACCENT_PRIMARY
                p.tickets >= item.costTickets -> SlushUiPalette.ACCENT_WARN
                else -> SlushUiPalette.BORDER_SUBTLE
            }
            GameUiPrimitives.drawButtonFilled(shapes, pr.prizeCards[i], bg, border, 10f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, pr.btnBack, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_PRIMARY, 10f)
        val backStartX = measureButtonWithIconStartX(pr.btnBack, sprites.arcadeFont, "BACK", SlushTypography.BUTTON_LABEL)
        SlushUiIcons.drawBackArrowIcon(
            shapes, backStartX + SlushTypography.BUTTON_ICON_W * 0.5f, pr.btnBack.centerY,
            SlushUiPalette.TEXT_PRIMARY, scale = 0.90f,
        )
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "OFFLINE PRIZE COUNTER",
            pr.TITLE_X, pr.TITLE_Y, SlushTypography.MODAL_TITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        batch.draw(sprites.hudTicketStrip, pr.TICKET_ICON_X, pr.TICKET_ICON_Y, pr.TICKET_ICON_SIZE, pr.TICKET_ICON_SIZE)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "TICKETS: ${p.tickets}",
            pr.TICKET_TEXT_X, pr.TITLE_Y, SlushTypography.CARD_HIGHLIGHT, SlushUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "BACK",
            backStartX + SlushTypography.BUTTON_ICON_W + SlushTypography.BUTTON_ICON_GAP,
            pr.btnBack.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.TEXT_PRIMARY,
        )

        for (c in 0 until 3) {
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, prizeColTitles[c],
                pr.colHeaderCenterX(c), pr.COL_HEADER_Y, SlushTypography.SECTION_HEADER, SlushUiPalette.ACCENT_PRIMARY,
            )
        }

        for (i in PrizeCatalog.ITEMS.indices) {
            val item = PrizeCatalog.ITEMS[i]
            val r = pr.prizeCards[i]
            val unlocked = item.id in p.unlockedPrizes
            val equipped = item.id == p.equippedCupStyle || item.id == p.equippedCounterTrim || item.id == p.equippedFrostyHat
            val statusStr = when {
                equipped -> "EQUIPPED"
                unlocked -> "TAP TO EQUIP"
                p.tickets >= item.costTickets -> "UNLOCK: ${item.costTickets} TKT"
                else -> "NEED ${item.costTickets} TKT"
            }
            val statusCol = when {
                equipped -> SlushUiPalette.ACCENT_SUCCESS
                unlocked -> SlushUiPalette.ACCENT_PRIMARY
                p.tickets >= item.costTickets -> SlushUiPalette.ACCENT_WARN
                else -> SlushUiPalette.TEXT_SECONDARY
            }
            GameUiPrimitives.drawLeftText(
                batch, font, layout, item.name,
                r.x + pr.TEXT_PAD_X, r.y + pr.NAME_OFFSET_Y, SlushTypography.PRIZE_ITEM_NAME, SlushUiPalette.TEXT_PRIMARY,
            )
            GameUiPrimitives.drawLeftText(
                batch, font, layout, item.description,
                r.x + pr.TEXT_PAD_X, r.y + pr.DESC_OFFSET_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.TEXT_SECONDARY,
            )
            GameUiPrimitives.drawLeftText(
                batch, font, layout, statusStr,
                r.x + pr.TEXT_PAD_X, r.y + pr.STATUS_OFFSET_Y, SlushTypography.CAPTION_TAG, statusCol,
            )
        }
        batch.end()
    }

    private fun drawPauseModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val p = SlushUiLayout.Pause
        val font = sprites.arcadeFont
        val iconAndGap = SlushTypography.BUTTON_ICON_W + SlushTypography.BUTTON_ICON_GAP
        val restartStartX = measureButtonWithIconStartX(p.btnRestart, font, "RESTART RUN", SlushTypography.BUTTON_LABEL)
        val settingsStartX = measureButtonWithIconStartX(p.btnSettings, font, "SETTINGS", SlushTypography.BUTTON_LABEL)
        val menuStartX = measureButtonWithIconStartX(p.btnMenu, font, "MAIN MENU", SlushTypography.BUTTON_LABEL)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, p.card, SlushUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, p.btnResume, SlushUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, p.btnRestart, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, p.btnSettings, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, p.btnMenu, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 12f)

        SlushUiIcons.drawRestartIcon(
            shapes, restartStartX + SlushTypography.BUTTON_ICON_W * 0.5f, p.btnRestart.centerY,
            SlushUiPalette.ACCENT_WARN, scale = 0.94f,
        )
        SlushUiIcons.drawSettingsGearIcon(
            shapes, settingsStartX + SlushTypography.BUTTON_ICON_W * 0.5f, p.btnSettings.centerY,
            SlushUiPalette.TEXT_PRIMARY, SlushUiPalette.SURFACE_ELEVATED, scale = 0.90f,
        )
        SlushUiIcons.drawHomeIcon(
            shapes, menuStartX + SlushTypography.BUTTON_ICON_W * 0.5f, p.btnMenu.centerY,
            SlushUiPalette.TEXT_PRIMARY, SlushUiPalette.SURFACE_ELEVATED, scale = 0.92f,
        )
        shapes.end()

        val cx = p.card.centerX
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PAUSED",
            cx, p.TITLE_Y, SlushTypography.SCREEN_TITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RESUME",
            p.btnResume.centerX, p.btnResume.centerY, SlushTypography.PRIMARY_CTA, SlushUiPalette.TEXT_ON_ACCENT,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "RESTART RUN",
            restartStartX + iconAndGap, p.btnRestart.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "SETTINGS",
            settingsStartX + iconAndGap, p.btnSettings.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "MAIN MENU",
            menuStartX + iconAndGap, p.btnMenu.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    private fun drawResultsModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        engine: SlushEngine,
    ) {
        val summary = engine.lastSummary ?: return
        val accent = when (summary.outcomePhase) {
            GamePhase.JACKPOT_WIN -> SlushUiPalette.ACCENT_WARN
            GamePhase.SHIFT_COMPLETE -> SlushUiPalette.ACCENT_SUCCESS
            else -> SlushUiPalette.ACCENT_PRIMARY
        }
        val r = SlushUiLayout.Results
        val font = sprites.arcadeFont
        val iconAndGap = SlushTypography.BUTTON_ICON_W + SlushTypography.BUTTON_ICON_GAP
        val prizeStartX = measureButtonWithIconStartX(r.btnPrize, font, "PRIZE COUNTER", SlushTypography.BUTTON_LABEL)
        val menuStartX = measureButtonWithIconStartX(r.btnMenu, font, "MAIN MENU", SlushTypography.BUTTON_LABEL)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, r.card, accent)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, r.btnPrimary, accent, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, r.btnPrize, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_WARN, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, r.btnMenu, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 12f)

        SlushUiIcons.drawStarIcon(
            shapes, prizeStartX + SlushTypography.BUTTON_ICON_W * 0.5f, r.btnPrize.centerY,
            SlushUiPalette.ACCENT_WARN, scale = 0.90f,
        )
        SlushUiIcons.drawHomeIcon(
            shapes, menuStartX + SlushTypography.BUTTON_ICON_W * 0.5f, r.btnMenu.centerY,
            SlushUiPalette.TEXT_PRIMARY, SlushUiPalette.SURFACE_ELEVATED, scale = 0.90f,
        )
        shapes.end()

        val cx = r.card.centerX
        batch.begin()
        val headline = when (summary.outcomePhase) {
            GamePhase.JACKPOT_WIN -> "JACKPOT WIN!"
            GamePhase.SHIFT_COMPLETE -> "SHIFT ${summary.shiftIndex + 1} COMPLETE!"
            else -> "TIME UP!"
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, headline,
            cx, r.HEADLINE_Y, SlushTypography.MODAL_TITLE, accent,
        )

        val subLine = when {
            summary.outcomePhase == GamePhase.SHIFT_COMPLETE ->
                "STARS EARNED: ${"*".repeat(summary.starsEarned)}${"-".repeat(3 - summary.starsEarned)}"
            summary.isNewBest -> "NEW PERSONAL BEST!"
            else -> summary.mode.displayName
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, subLine,
            cx, r.SUBTITLE_Y, SlushTypography.SECTION_HEADER, SlushUiPalette.ACCENT_WARN,
        )

        val perfPct = if (summary.cupsServed > 0) (summary.perfectCount * 100) / summary.cupsServed else 0
        val cupsVal = if (summary.cupQuota > 0) "${summary.cupsServed} / ${summary.cupQuota}" else "${summary.cupsServed}"

        GameUiPrimitives.drawLeftText(
            batch, font, layout, "CUPS SERVED: $cupsVal",
            r.LEFT_STAT_X, r.STAT_ROW1_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "PERFECT: $perfPct%",
            r.LEFT_STAT_X, r.STAT_ROW2_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "SPILLS: ${summary.spillCount}",
            r.LEFT_STAT_X, r.STAT_ROW3_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "PEAK COMBO: ${summary.peakCombo}",
            r.RIGHT_STAT_X, r.STAT_ROW1_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "SCORE: ${summary.score}",
            r.RIGHT_STAT_X, r.STAT_ROW2_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "TICKETS: +${summary.ticketsEarned}",
            r.RIGHT_STAT_X, r.STAT_ROW3_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.ACCENT_WARN,
        )

        val jpNote = when {
            summary.jackpotAwarded > 0 -> "JACKPOT +${summary.jackpotAwarded} PAID! POOL RESET TO 250"
            summary.mode == GameMode.RUSH_50 -> "NEXT JACKPOT POOL: ${summary.jackpotPoolAfter} TICKETS (+10)"
            else -> "TOTAL WALLET: ${engine.progress.tickets} TICKETS"
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, jpNote,
            cx, r.JACKPOT_NOTE_Y, SlushTypography.CAPTION_TAG, SlushUiPalette.ACCENT_PRIMARY,
        )

        val primaryLabel = if (summary.outcomePhase == GamePhase.SHIFT_COMPLETE && summary.shiftIndex < 11) {
            "NEXT SHIFT"
        } else {
            "PLAY AGAIN"
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, primaryLabel,
            r.btnPrimary.centerX, r.btnPrimary.centerY, SlushTypography.PRIMARY_CTA, SlushUiPalette.TEXT_ON_ACCENT,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "PRIZE COUNTER",
            prizeStartX + iconAndGap, r.btnPrize.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "MAIN MENU",
            menuStartX + iconAndGap, r.btnMenu.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    private fun drawSettingsModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        engine: SlushEngine,
    ) {
        val s = engine.progress.settings
        val l = SlushUiLayout.Settings
        val font = sprites.arcadeFont
        val iconAndGap = SlushTypography.BUTTON_ICON_W + SlushTypography.BUTTON_ICON_GAP

        val musicLabel = "MUSIC: ${if (s.musicEnabled) "ON" else "OFF"}"
        val sfxLabel = "SFX: ${if (s.soundEnabled) "ON" else "OFF"}"
        val hapticsLabel = "HAPTICS: ${if (s.hapticsEnabled) "ON" else "OFF"}"
        val cbLabel = "COLORBLIND: ${if (s.colorblindEmblems) "ON" else "OFF"}"
        val rmLabel = "REDUCED MOTION: ${if (s.reducedMotion) "ON" else "OFF"}"
        val swirlLabel = "SWIRL IN RUSH: ${if (s.swirlInArcade) "ON" else "OFF"}"

        val musicStartX = measureButtonWithIconStartX(l.btnMusic, font, musicLabel, SlushTypography.TOGGLE_LABEL)
        val sfxStartX = measureButtonWithIconStartX(l.btnSound, font, sfxLabel, SlushTypography.TOGGLE_LABEL)
        val hapticsStartX = measureButtonWithIconStartX(l.btnHaptics, font, hapticsLabel, SlushTypography.TOGGLE_LABEL)
        val cbStartX = measureButtonWithIconStartX(l.btnColorblind, font, cbLabel, SlushTypography.TOGGLE_LABEL)
        val rmStartX = measureButtonWithIconStartX(l.btnReducedMotion, font, rmLabel, SlushTypography.TOGGLE_LABEL)
        val swirlStartX = measureButtonWithIconStartX(l.btnSwirlArcade, font, swirlLabel, SlushTypography.TOGGLE_LABEL)
        val aboutStartX = measureButtonWithIconStartX(l.btnAbout, font, "ABOUT SLUSHIE DASH", SlushTypography.BUTTON_LABEL)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, l.card, SlushUiPalette.ACCENT_PRIMARY)

        fun toggleBg(on: Boolean): Color = if (on) SlushUiPalette.ACCENT_PRIMARY else SlushUiPalette.SURFACE_ELEVATED
        fun toggleFg(on: Boolean): Color = if (on) SlushUiPalette.TEXT_ON_ACCENT else SlushUiPalette.TEXT_PRIMARY

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, l.btnCloseTop, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        SlushUiIcons.drawCloseIcon(shapes, l.btnCloseTop.centerX, l.btnCloseTop.centerY, SlushUiPalette.TEXT_PRIMARY, scale = 1.0f)

        GameUiPrimitives.drawButtonFilled(shapes, l.btnMusic, toggleBg(s.musicEnabled), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.btnSound, toggleBg(s.soundEnabled), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.btnHaptics, toggleBg(s.hapticsEnabled), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.btnColorblind, toggleBg(s.colorblindEmblems), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.btnReducedMotion, toggleBg(s.reducedMotion), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.btnSwirlArcade, toggleBg(s.swirlInArcade), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.btnReset, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_DANGER, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.btnAbout, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.btnClose, SlushUiPalette.ACCENT_PRIMARY, null, 12f)

        val halfIcon = SlushTypography.BUTTON_ICON_W * 0.5f
        SlushUiIcons.drawMusicNoteIcon(shapes, musicStartX + halfIcon, l.btnMusic.centerY, toggleFg(s.musicEnabled), muted = !s.musicEnabled, scale = 0.92f)
        SlushUiIcons.drawSpeakerIcon(shapes, sfxStartX + halfIcon, l.btnSound.centerY, toggleFg(s.soundEnabled), muted = !s.soundEnabled, scale = 0.92f)
        SlushUiIcons.drawHapticsIcon(shapes, hapticsStartX + halfIcon, l.btnHaptics.centerY, toggleFg(s.hapticsEnabled), toggleBg(s.hapticsEnabled), muted = !s.hapticsEnabled, scale = 0.92f)
        SlushUiIcons.drawEyeIcon(shapes, cbStartX + halfIcon, l.btnColorblind.centerY, toggleFg(s.colorblindEmblems), toggleBg(s.colorblindEmblems), active = s.colorblindEmblems, scale = 0.92f)
        SlushUiIcons.drawMotionIcon(shapes, rmStartX + halfIcon, l.btnReducedMotion.centerY, toggleFg(s.reducedMotion), reduced = s.reducedMotion, scale = 0.92f)
        SlushUiIcons.drawSwirlIcon(shapes, swirlStartX + halfIcon, l.btnSwirlArcade.centerY, toggleFg(s.swirlInArcade), toggleBg(s.swirlInArcade), active = s.swirlInArcade, scale = 0.92f)
        SlushUiIcons.drawInfoIcon(shapes, aboutStartX + halfIcon, l.btnAbout.centerY, SlushUiPalette.ACCENT_PRIMARY, SlushUiPalette.SURFACE_ELEVATED, scale = 0.94f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SETTINGS",
            l.card.centerX, l.TITLE_Y, SlushTypography.MODAL_TITLE, SlushUiPalette.TEXT_PRIMARY,
        )

        GameUiPrimitives.drawLeftText(
            batch, font, layout, "AUDIO & FEEDBACK",
            l.HEADER_X, l.AUDIO_HEADER_Y, SlushTypography.SECTION_HEADER, SlushUiPalette.ACCENT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(batch, font, layout, musicLabel, musicStartX + iconAndGap, l.btnMusic.centerY, SlushTypography.TOGGLE_LABEL, toggleFg(s.musicEnabled))
        GameUiPrimitives.drawLeftText(batch, font, layout, sfxLabel, sfxStartX + iconAndGap, l.btnSound.centerY, SlushTypography.TOGGLE_LABEL, toggleFg(s.soundEnabled))
        GameUiPrimitives.drawLeftText(batch, font, layout, hapticsLabel, hapticsStartX + iconAndGap, l.btnHaptics.centerY, SlushTypography.TOGGLE_LABEL, toggleFg(s.hapticsEnabled))

        GameUiPrimitives.drawLeftText(
            batch, font, layout, "ACCESSIBILITY & GAMEPLAY",
            l.HEADER_X, l.A11Y_HEADER_Y, SlushTypography.SECTION_HEADER, SlushUiPalette.ACCENT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(batch, font, layout, cbLabel, cbStartX + iconAndGap, l.btnColorblind.centerY, SlushTypography.TOGGLE_LABEL, toggleFg(s.colorblindEmblems))
        GameUiPrimitives.drawLeftText(batch, font, layout, rmLabel, rmStartX + iconAndGap, l.btnReducedMotion.centerY, SlushTypography.TOGGLE_LABEL, toggleFg(s.reducedMotion))
        GameUiPrimitives.drawLeftText(batch, font, layout, swirlLabel, swirlStartX + iconAndGap, l.btnSwirlArcade.centerY, SlushTypography.TOGGLE_LABEL, toggleFg(s.swirlInArcade))

        GameUiPrimitives.drawLeftText(
            batch, font, layout, "DATA & SUPPORT",
            l.HEADER_X, l.DATA_HEADER_Y, SlushTypography.SECTION_HEADER, SlushUiPalette.ACCENT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RESET PROGRESS",
            l.btnReset.centerX, l.btnReset.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.ACCENT_DANGER,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "ABOUT SLUSHIE DASH",
            aboutStartX + iconAndGap, l.btnAbout.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "DONE",
            l.btnClose.centerX, l.btnClose.centerY, SlushTypography.PRIMARY_CTA, SlushUiPalette.TEXT_ON_ACCENT,
        )
        batch.end()
    }

    private fun drawAboutModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val a = SlushUiLayout.About
        val pill = a.trustPill
        val font = sprites.arcadeFont
        val iconAndGap = SlushTypography.BUTTON_ICON_W + SlushTypography.BUTTON_ICON_GAP
        val privacyStartX = measureButtonWithIconStartX(a.btnPrivacy, font, "PRIVACY POLICY", SlushTypography.BUTTON_LABEL)
        val rateStartX = measureButtonWithIconStartX(a.btnRate, font, "RATE ON PLAY", SlushTypography.BUTTON_LABEL)
        val backStartX = measureButtonWithIconStartX(a.btnBack, font, "BACK", SlushTypography.PRIMARY_CTA)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, a.card, SlushUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, a.btnCloseTop, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        SlushUiIcons.drawCloseIcon(shapes, a.btnCloseTop.centerX, a.btnCloseTop.centerY, SlushUiPalette.TEXT_PRIMARY, scale = 1.0f)

        GameUiPrimitives.drawRoundedRectFilled(shapes, pill.x, pill.y, pill.w, pill.h, 16f, SlushUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, a.btnPrivacy, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, a.btnRate, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, a.btnBack, SlushUiPalette.ACCENT_PRIMARY, null, 12f)

        val halfIcon = SlushTypography.BUTTON_ICON_W * 0.5f
        SlushUiIcons.drawShieldIcon(shapes, privacyStartX + halfIcon, a.btnPrivacy.centerY, SlushUiPalette.TEXT_PRIMARY, SlushUiPalette.SURFACE_ELEVATED, scale = 0.94f)
        SlushUiIcons.drawStarIcon(shapes, rateStartX + halfIcon, a.btnRate.centerY, SlushUiPalette.ACCENT_WARN, scale = 0.94f)
        SlushUiIcons.drawBackArrowIcon(shapes, backStartX + halfIcon, a.btnBack.centerY, SlushUiPalette.TEXT_ON_ACCENT, scale = 0.94f)
        shapes.end()

        val cx = a.card.centerX
        batch.begin()
        val logoTex = sprites.happyPuppyLogo
        val lh = a.LOGO_H
        val lw = lh * (logoTex.width.toFloat() / logoTex.height.toFloat())
        batch.draw(logoTex, cx - lw * 0.5f, a.LOGO_BOTTOM_Y, lw, lh)

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SLUSHIE DASH",
            cx, a.APP_NAME_Y, SlushTypography.ABOUT_APP_NAME, SlushUiPalette.ACCENT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "Version ${buildInfo.versionName} (${buildInfo.versionCode})",
            cx, a.VERSION_Y, SlushTypography.ABOUT_VERSION, SlushUiPalette.TEXT_PRIMARY,
        )

        val trustText = "Offline - Ad-free - No data collected"
        val baseTrustScale = SlushTypography.ABOUT_TRUST
        val maxTrustW = pill.w - 24f
        font.data.setScale(baseTrustScale)
        layout.setText(font, trustText)
        val trustScale = if (layout.width > maxTrustW && layout.width > 0f) {
            baseTrustScale * (maxTrustW / layout.width)
        } else {
            baseTrustScale
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, trustText,
            pill.centerX, pill.centerY, trustScale, SlushUiPalette.ACCENT_SUCCESS,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MIT License - Happy Puppy Apps (guyguy2)",
            cx, a.FOOTER_Y, SlushTypography.ABOUT_FOOTER, SlushUiPalette.TEXT_SECONDARY,
        )

        GameUiPrimitives.drawLeftText(
            batch, font, layout, "PRIVACY POLICY",
            privacyStartX + iconAndGap, a.btnPrivacy.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "RATE ON PLAY",
            rateStartX + iconAndGap, a.btnRate.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "BACK",
            backStartX + iconAndGap, a.btnBack.centerY, SlushTypography.PRIMARY_CTA, SlushUiPalette.TEXT_ON_ACCENT,
        )
        batch.end()
    }

    private fun drawConfirmResetModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val c = SlushUiLayout.ConfirmReset
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, c.card, SlushUiPalette.ACCENT_DANGER)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, c.btnCancel, SlushUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, c.btnConfirm, SlushUiPalette.ACCENT_DANGER, null, 12f)
        shapes.end()

        val font = sprites.arcadeFont
        val cx = c.card.centerX
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RESET ALL PROGRESS?",
            cx, c.TITLE_Y, SlushTypography.CONFIRM_TITLE, SlushUiPalette.ACCENT_DANGER,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "Clears high scores, shift stars,",
            cx, c.BODY1_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "tickets, and unlocked prizes.",
            cx, c.BODY2_Y, SlushTypography.BODY_SUBTITLE, SlushUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "CANCEL",
            c.btnCancel.centerX, c.btnCancel.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.TEXT_ON_ACCENT,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RESET",
            c.btnConfirm.centerX, c.btnConfirm.centerY, SlushTypography.BUTTON_LABEL, SlushUiPalette.TEXT_ON_ACCENT,
        )
        batch.end()
    }

    private fun drawStartupIntro(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        splash: StartupSplashController,
    ) {
        val sp = SlushUiLayout.Splash
        val bar = sp.progressBar
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        splashBackdropColor.a = splash.backdropAlpha
        shapes.color = splashBackdropColor
        shapes.rect(leftX, bottomY, worldW, worldH)
        val cAlpha = splash.contentAlpha
        if (cAlpha > 0.01f) {
            splashBarBgColor.a = cAlpha
            shapes.color = splashBarBgColor
            shapes.rect(bar.x, bar.y, bar.w, bar.h)
            splashBarFillColor.a = cAlpha
            shapes.color = splashBarFillColor
            shapes.rect(bar.x, bar.y, bar.w * splash.progress, bar.h)
        }
        shapes.end()

        if (cAlpha > 0.01f) {
            val font = sprites.arcadeFont
            val cx = SlushWorld.WORLD_W * 0.5f
            batch.begin()
            batch.setColor(1f, 1f, 1f, cAlpha)
            val logo = sprites.happyPuppyLogo
            val lh = sp.LOGO_BASE_H * splash.contentScale
            val lw = lh * (logo.width.toFloat() / logo.height.toFloat())
            batch.draw(logo, cx - lw * 0.5f, sp.LOGO_BOTTOM_Y, lw, lh)
            batch.setColor(1f, 1f, 1f, 1f)

            splashPrimaryColor.a = cAlpha
            splashSecondaryColor.a = cAlpha
            splashAccentColor.a = cAlpha
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "HAPPY PUPPY APPS PRESENTS",
                cx, sp.PRESENTS_Y, SlushTypography.SECTION_HEADER, splashSecondaryColor,
            )
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "SLUSHIE DASH",
                cx, sp.TITLE_Y, SlushTypography.SPLASH_TITLE, splashAccentColor,
            )
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "TAP TO SKIP",
                cx, sp.SKIP_Y, SlushTypography.BODY_SUBTITLE, splashPrimaryColor,
            )
            batch.end()
        }
    }
}
