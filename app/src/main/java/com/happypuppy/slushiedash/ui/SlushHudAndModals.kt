package com.happypuppy.slushiedash.ui

import com.badlogic.gdx.graphics.Color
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

    // Reusable hit rects (zero per-frame allocation)
    private val cardRect = HitRect()
    private val btnPause = HitRect()

    // Title (READY) buttons
    private val btnMenuPrize = HitRect()
    private val btnMenuSettings = HitRect()
    private val btnMenuAbout = HitRect()
    private val btnDiffCasual = HitRect()
    private val btnDiffArcade = HitRect()
    private val btnDiffPro = HitRect()
    private val btnPlayRush = HitRect()
    private val btnPlayCampaign = HitRect()
    private val btnPlayEndless = HitRect()

    // Shift Select buttons
    private val btnShiftCards = Array(12) { HitRect() }
    private val btnShiftBack = HitRect()

    // Prize Counter buttons
    private val btnPrizeCards = Array(PrizeCatalog.ITEMS.size) { HitRect() }
    private val btnPrizeBack = HitRect()

    // Pause buttons
    private val btnPauseResume = HitRect()
    private val btnPauseRestart = HitRect()
    private val btnPauseSettings = HitRect()
    private val btnPauseMenu = HitRect()

    // Results buttons
    private val btnResPrimary = HitRect()
    private val btnResPrize = HitRect()
    private val btnResMenu = HitRect()

    // Settings buttons
    private val btnSetMusic = HitRect()
    private val btnSetSound = HitRect()
    private val btnSetHaptics = HitRect()
    private val btnSetColorblind = HitRect()
    private val btnSetReducedMotion = HitRect()
    private val btnSetSwirlArcade = HitRect()
    private val btnSetReset = HitRect()
    private val btnSetAbout = HitRect()
    private val btnSetClose = HitRect()

    // About buttons
    private val btnAboutPrivacy = HitRect()
    private val btnAboutRate = HitRect()
    private val btnAboutBack = HitRect()

    // Confirm Reset buttons
    private val btnResetCancel = HitRect()
    private val btnResetConfirm = HitRect()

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
    ): HudAction? {
        if (splashActive) return HudAction.SkipIntro

        touchVec.set(screenX.toFloat(), screenY.toFloat())
        viewport.unproject(touchVec)
        val wx = touchVec.x
        val wy = touchVec.y

        val leftX = viewport.camera.position.x - viewport.worldWidth * 0.5f
        val rightX = leftX + viewport.worldWidth
        computeButtonRects(leftX, rightX, viewport.worldWidth, viewport.worldHeight)

        // Modal overlays consume all pointer input cleanly
        when (modalOverlay) {
            ModalOverlay.CONFIRM_RESET -> {
                if (btnResetCancel.contains(wx, wy)) return HudAction.CancelResetProgress
                if (btnResetConfirm.contains(wx, wy)) return HudAction.ConfirmResetProgress
                return null
            }
            ModalOverlay.ABOUT -> {
                if (btnAboutPrivacy.contains(wx, wy)) return HudAction.OpenPrivacyPolicy
                if (btnAboutRate.contains(wx, wy)) return HudAction.OpenRateApp
                if (btnAboutBack.contains(wx, wy)) return HudAction.CloseOverlay
                return null
            }
            ModalOverlay.SETTINGS -> {
                if (btnSetMusic.contains(wx, wy)) return HudAction.ToggleMusic
                if (btnSetSound.contains(wx, wy)) return HudAction.ToggleSound
                if (btnSetHaptics.contains(wx, wy)) return HudAction.ToggleHaptics
                if (btnSetColorblind.contains(wx, wy)) return HudAction.ToggleColorblind
                if (btnSetReducedMotion.contains(wx, wy)) return HudAction.ToggleReducedMotion
                if (btnSetSwirlArcade.contains(wx, wy)) return HudAction.ToggleSwirlInArcade
                if (btnSetReset.contains(wx, wy)) return HudAction.PromptResetProgress
                if (btnSetAbout.contains(wx, wy)) return HudAction.OpenAbout
                if (btnSetClose.contains(wx, wy)) return HudAction.CloseOverlay
                return null
            }
            ModalOverlay.NONE -> {}
        }

        return when (engine.phase) {
            GamePhase.INTRO -> HudAction.SkipIntro
            GamePhase.READY -> {
                when {
                    btnMenuPrize.contains(wx, wy) -> HudAction.OpenPrizeCounter
                    btnMenuSettings.contains(wx, wy) -> HudAction.OpenSettings
                    btnMenuAbout.contains(wx, wy) -> HudAction.OpenAbout
                    btnDiffCasual.contains(wx, wy) -> HudAction.SelectDifficulty(RushDifficulty.CASUAL)
                    btnDiffArcade.contains(wx, wy) -> HudAction.SelectDifficulty(RushDifficulty.ARCADE)
                    btnDiffPro.contains(wx, wy) -> HudAction.SelectDifficulty(RushDifficulty.DB_PRO)
                    btnPlayRush.contains(wx, wy) -> HudAction.StartRush
                    btnPlayCampaign.contains(wx, wy) -> HudAction.OpenShiftSelect
                    btnPlayEndless.contains(wx, wy) -> HudAction.StartEndless
                    else -> null
                }
            }
            GamePhase.SHIFT_SELECT -> {
                if (btnShiftBack.contains(wx, wy)) return HudAction.ReturnToMenu
                for (i in btnShiftCards.indices) {
                    if (btnShiftCards[i].contains(wx, wy)) return HudAction.StartShift(i)
                }
                null
            }
            GamePhase.PRIZE_COUNTER -> {
                if (btnPrizeBack.contains(wx, wy)) return HudAction.ReturnToMenu
                for (i in btnPrizeCards.indices) {
                    if (btnPrizeCards[i].contains(wx, wy)) {
                        return HudAction.PurchaseOrEquipPrize(PrizeCatalog.ITEMS[i].id)
                    }
                }
                null
            }
            GamePhase.COUNTDOWN, GamePhase.PLAYING -> {
                if (btnPause.contains(wx, wy)) HudAction.PauseGame else null
            }
            GamePhase.PAUSED -> {
                when {
                    btnPauseResume.contains(wx, wy) -> HudAction.ResumeGame
                    btnPauseRestart.contains(wx, wy) -> HudAction.RestartGame
                    btnPauseSettings.contains(wx, wy) -> HudAction.OpenSettings
                    btnPauseMenu.contains(wx, wy) -> HudAction.ReturnToMenu
                    else -> null
                }
            }
            GamePhase.JACKPOT_WIN, GamePhase.SHIFT_COMPLETE, GamePhase.TIME_UP -> {
                when {
                    btnResPrimary.contains(wx, wy) -> {
                        if (engine.phase == GamePhase.SHIFT_COMPLETE && engine.selectedShiftIndex < 11) {
                            HudAction.NextShift
                        } else {
                            HudAction.RestartGame
                        }
                    }
                    btnResPrize.contains(wx, wy) -> HudAction.OpenPrizeCounter
                    btnResMenu.contains(wx, wy) -> HudAction.ReturnToMenu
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
    ) {
        val leftX = viewport.camera.position.x - viewport.worldWidth * 0.5f
        val bottomY = viewport.camera.position.y - viewport.worldHeight * 0.5f
        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight
        val rightX = leftX + worldW

        computeButtonRects(leftX, rightX, worldW, worldH)

        // Draw HUD bar during gameplay/countdown/pause
        if (engine.phase == GamePhase.PLAYING ||
            engine.phase == GamePhase.COUNTDOWN ||
            engine.phase == GamePhase.PAUSED
        ) {
            drawTopHudBar(batch, shapes, leftX, rightX, worldW, engine)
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
        engine: SlushEngine,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = SlushUiPalette.SURFACE_HUD
        shapes.rect(leftX, SlushWorld.HUD_BOTTOM, worldW, SlushWorld.HUD_H)
        shapes.color = SlushUiPalette.BORDER_SUBTLE
        shapes.rect(leftX, SlushWorld.HUD_BOTTOM, worldW, 2f)

        // Mode pill on left
        GameUiPrimitives.drawRoundedRectFilled(shapes, leftX + 14f, SlushWorld.HUD_BOTTOM + 8f, 128f, 36f, 8f, SlushUiPalette.SURFACE_ELEVATED)

        // Combo chip near center-left
        val comboMult = engine.comboMultiplier
        val comboColor = if (comboMult >= 2) SlushUiPalette.ACCENT_WARN else SlushUiPalette.SURFACE_ELEVATED
        GameUiPrimitives.drawRoundedRectFilled(shapes, 326f, SlushWorld.HUD_BOTTOM + 8f, 94f, 36f, 8f, comboColor)

        // Pause button (>= 48 u target)
        GameUiPrimitives.drawButtonFilled(shapes, btnPause, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_PRIMARY, 10f)
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        val modeTag = when (engine.mode) {
            GameMode.RUSH_50 -> engine.difficulty.displayName
            GameMode.SHIFT_CAMPAIGN -> "SHIFT ${engine.selectedShiftIndex + 1}"
            GameMode.ENDLESS_FREEZE -> "ENDLESS"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, modeTag, leftX + 78f, SlushWorld.HUD_BOTTOM + 26f, 0.36f, SlushUiPalette.ACCENT_PRIMARY)

        val cupsLabel = if (engine.cupQuota > 0) "${engine.cupsServed}/${engine.cupQuota}" else "${engine.cupsServed} CUPS"
        GameUiPrimitives.drawLeftText(batch, font, layout, cupsLabel, leftX + 154f, SlushWorld.HUD_BOTTOM + 26f, 0.44f, SlushUiPalette.TEXT_PRIMARY)

        val spillCol = if (engine.spillCount > 0) SlushUiPalette.ACCENT_DANGER else SlushUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawLeftText(batch, font, layout, "SPL ${engine.spillCount}", leftX + 242f, SlushWorld.HUD_BOTTOM + 26f, 0.36f, spillCol)

        val comboTextColor = if (comboMult >= 2) SlushUiPalette.TEXT_ON_ACCENT else SlushUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawCenteredText(batch, font, layout, "x$comboMult (${engine.comboCount})", 373f, SlushWorld.HUD_BOTTOM + 26f, 0.36f, comboTextColor)

        // Large tabular timer in center
        val timeColor = when {
            engine.timeRemaining <= 5.0f -> SlushUiPalette.ACCENT_DANGER
            engine.timeRemaining <= 10.0f -> SlushUiPalette.ACCENT_WARN
            else -> SlushUiPalette.TEXT_PRIMARY
        }
        val secs = engine.timeRemaining.coerceAtLeast(0f)
        val timeStr = String.format("%04.1fs", secs)
        GameUiPrimitives.drawCenteredText(batch, font, layout, timeStr, SlushWorld.WORLD_W * 0.5f + 20f, SlushWorld.HUD_BOTTOM + 26f, 0.56f, timeColor)

        // Score & Jackpot/Tickets on right
        GameUiPrimitives.drawRightText(batch, font, layout, "SCR ${engine.score}", rightX - 208f, SlushWorld.HUD_BOTTOM + 26f, 0.42f, SlushUiPalette.TEXT_PRIMARY)

        val badgeStr = if (engine.mode == GameMode.RUSH_50) "JP ${engine.progress.jackpotPool}" else "TKT ${engine.progress.tickets}"
        batch.draw(sprites.hudTicketStrip, rightX - 194f, SlushWorld.HUD_BOTTOM + 13f, 26f, 24f)
        GameUiPrimitives.drawLeftText(batch, font, layout, badgeStr, rightX - 164f, SlushWorld.HUD_BOTTOM + 26f, 0.36f, SlushUiPalette.ACCENT_WARN)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSE", btnPause.x + btnPause.w * 0.5f, btnPause.y + btnPause.h * 0.5f, 0.36f, SlushUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun drawCountdownOverlay(batch: SpriteBatch, shapes: ShapeRenderer, engine: SlushEngine) {
        val num = when {
            engine.countdownTimer > 1.6f -> "3"
            engine.countdownTimer > 0.8f -> "2"
            else -> "1"
        }
        cardRect.set(SlushWorld.WORLD_W * 0.5f - 90f, 220f, 180f, 100f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cardRect.x - 2f, cardRect.y - 2f, cardRect.w + 4f, cardRect.h + 4f, 18f, SlushUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cardRect.x, cardRect.y, cardRect.w, cardRect.h, 16f, SlushUiPalette.SURFACE_CARD)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.arcadeFont, layout, num, SlushWorld.WORLD_W * 0.5f, 278f, 0.92f, SlushUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.arcadeFont, layout, "GET READY!", SlushWorld.WORLD_W * 0.5f, 236f, 0.34f, SlushUiPalette.TEXT_SECONDARY)
        batch.end()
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
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = Color(0.027f, 0.043f, 0.086f, 0.64f)
        shapes.rect(leftX, bottomY, worldW, worldH)

        // Header bar
        GameUiPrimitives.drawRoundedRectFilled(shapes, 24f, 434f, 912f, 84f, 16f, SlushUiPalette.SURFACE_CARD)
        GameUiPrimitives.drawButtonFilled(shapes, btnMenuPrize, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_WARN, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnMenuSettings, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnMenuAbout, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)

        // Mode Card 1: 50-CUP RUSH
        GameUiPrimitives.drawRoundedRectFilled(shapes, 24f, 30f, 340f, 386f, 16f, SlushUiPalette.SURFACE_CARD)
        val diff = engine.difficulty
        GameUiPrimitives.drawButtonFilled(
            shapes, btnDiffCasual,
            if (diff == RushDifficulty.CASUAL) SlushUiPalette.ACCENT_PRIMARY else SlushUiPalette.SURFACE_ELEVATED,
            SlushUiPalette.BORDER_SUBTLE, 8f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, btnDiffArcade,
            if (diff == RushDifficulty.ARCADE) SlushUiPalette.ACCENT_PRIMARY else SlushUiPalette.SURFACE_ELEVATED,
            SlushUiPalette.BORDER_SUBTLE, 8f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, btnDiffPro,
            if (diff == RushDifficulty.DB_PRO) SlushUiPalette.ACCENT_WARN else SlushUiPalette.SURFACE_ELEVATED,
            SlushUiPalette.BORDER_SUBTLE, 8f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, btnPlayRush, SlushUiPalette.ACCENT_PRIMARY, null, 12f)

        // Mode Card 2: SHIFT CAMPAIGN
        GameUiPrimitives.drawRoundedRectFilled(shapes, 380f, 30f, 272f, 386f, 16f, SlushUiPalette.SURFACE_CARD)
        GameUiPrimitives.drawButtonFilled(shapes, btnPlayCampaign, SlushUiPalette.ACCENT_SUCCESS, null, 12f)

        // Mode Card 3: ENDLESS FREEZE
        GameUiPrimitives.drawRoundedRectFilled(shapes, 668f, 30f, 268f, 386f, 16f, SlushUiPalette.SURFACE_CARD)
        GameUiPrimitives.drawButtonFilled(shapes, btnPlayEndless, SlushUiPalette.ACCENT_WARN, null, 12f)
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        // Header Frosty + Title + Ticket wallet + Top buttons
        val fTex = sprites.frostyCheer
        val fh = 68f
        val fw = fh * (fTex.width.toFloat() / fTex.height.toFloat())
        batch.draw(fTex, 38f, 442f, fw, fh)
        GameUiPrimitives.drawLeftText(batch, font, layout, "SLUSHIE DASH", 118f, 488f, 0.70f, SlushUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "5-STATION ARCADE POURING", 120f, 456f, 0.34f, SlushUiPalette.TEXT_SECONDARY)

        batch.draw(sprites.hudTicketStrip, btnMenuPrize.x + 8f, btnMenuPrize.y + 11f, 26f, 26f)
        GameUiPrimitives.drawLeftText(batch, font, layout, "PRIZES (${engine.progress.tickets})", btnMenuPrize.x + 40f, btnMenuPrize.y + 24f, 0.34f, SlushUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", btnMenuSettings.x + btnMenuSettings.w * 0.5f, btnMenuSettings.y + 24f, 0.34f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABOUT", btnMenuAbout.x + btnMenuAbout.w * 0.5f, btnMenuAbout.y + 24f, 0.34f, SlushUiPalette.TEXT_PRIMARY)

        // Card 1: 50-Cup Rush
        GameUiPrimitives.drawCenteredText(batch, font, layout, "50-CUP RUSH", 194f, 388f, 0.54f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "JACKPOT: ${engine.progress.jackpotPool} TICKETS", 194f, 352f, 0.38f, SlushUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CASUAL", btnDiffCasual.x + btnDiffCasual.w * 0.5f, btnDiffCasual.y + 24f, 0.32f, if (diff == RushDifficulty.CASUAL) SlushUiPalette.TEXT_ON_ACCENT else SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ARCADE", btnDiffArcade.x + btnDiffArcade.w * 0.5f, btnDiffArcade.y + 24f, 0.32f, if (diff == RushDifficulty.ARCADE) SlushUiPalette.TEXT_ON_ACCENT else SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "D&B PRO", btnDiffPro.x + btnDiffPro.w * 0.5f, btnDiffPro.y + 24f, 0.32f, if (diff == RushDifficulty.DB_PRO) SlushUiPalette.TEXT_ON_ACCENT else SlushUiPalette.TEXT_PRIMARY)

        val bestScore = engine.progress.rushBestScores[diff] ?: 0
        val bestTime = engine.progress.rushBestTimes[diff]?.let { String.format("%.1fs", it) } ?: "--"
        GameUiPrimitives.drawCenteredText(batch, font, layout, "${diff.clockSeconds.toInt()}s CLOCK - ${diff.cleanupLockoutSeconds}s SPILL", 194f, 210f, 0.32f, SlushUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEST: $bestScore  |  FAST: $bestTime", 194f, 168f, 0.34f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PLAY 50-CUP RUSH", btnPlayRush.x + btnPlayRush.w * 0.5f, btnPlayRush.y + 26f, 0.42f, SlushUiPalette.TEXT_ON_ACCENT)

        // Card 2: Shift Campaign
        val totalStars = engine.progress.shiftStars.sum()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SHIFT CAMPAIGN", 516f, 388f, 0.50f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "4 VENUES - 12 SHIFTS", 516f, 344f, 0.34f, SlushUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "$totalStars / 36 STARS", 516f, 290f, 0.44f, SlushUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DOUBLE SWIRL CUPS", 516f, 224f, 0.32f, SlushUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "& VIP GOLDEN CUPS", 516f, 192f, 0.32f, SlushUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SELECT SHIFT", btnPlayCampaign.x + btnPlayCampaign.w * 0.5f, btnPlayCampaign.y + 26f, 0.42f, SlushUiPalette.TEXT_ON_ACCENT)

        // Card 3: Endless Freeze
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ENDLESS FREEZE", 802f, 388f, 0.50f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "30s + TIME PER SERVE", 802f, 344f, 0.32f, SlushUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEST: ${engine.progress.endlessBestScore}", 802f, 290f, 0.42f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MOST CUPS: ${engine.progress.endlessBestCups}", 802f, 240f, 0.36f, SlushUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SPEED RAMPS EVERY 15", 802f, 192f, 0.30f, SlushUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PLAY ENDLESS", btnPlayEndless.x + btnPlayEndless.w * 0.5f, btnPlayEndless.y + 26f, 0.42f, SlushUiPalette.TEXT_ON_ACCENT)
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
        cardRect.set(34f, 24f, 892f, 492f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, SlushUiPalette.ACCENT_SUCCESS)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in ModeAndShiftCatalog.SHIFTS.indices) {
            val stars = engine.progress.shiftStars.getOrElse(i) { 0 }
            val border = if (stars > 0) SlushUiPalette.ACCENT_SUCCESS else SlushUiPalette.BORDER_SUBTLE
            GameUiPrimitives.drawButtonFilled(shapes, btnShiftCards[i], SlushUiPalette.SURFACE_ELEVATED, border, 10f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, btnShiftBack, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_PRIMARY, 10f)
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        GameUiPrimitives.drawLeftText(batch, font, layout, "SHIFT CAMPAIGN (12 SHIFTS)", 60f, 484f, 0.54f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BACK", btnShiftBack.x + btnShiftBack.w * 0.5f, btnShiftBack.y + 24f, 0.36f, SlushUiPalette.TEXT_PRIMARY)

        for (i in ModeAndShiftCatalog.SHIFTS.indices) {
            val spec = ModeAndShiftCatalog.SHIFTS[i]
            val r = btnShiftCards[i]
            val stars = engine.progress.shiftStars.getOrElse(i) { 0 }
            val starStr = "*".repeat(stars) + "-".repeat(3 - stars)
            val tags = buildString {
                append("${spec.activeStations.size}N ${spec.cupQuota}C")
                if (spec.swirlChance > 0f) append(" SWIRL")
                if (spec.vipChance > 0f) append(" VIP")
            }
            GameUiPrimitives.drawLeftText(batch, font, layout, "S${spec.shiftNumber} ${spec.title}", r.x + 12f, r.y + r.h - 20f, 0.32f, SlushUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawLeftText(batch, font, layout, tags, r.x + 12f, r.y + 24f, 0.28f, SlushUiPalette.TEXT_SECONDARY)
            GameUiPrimitives.drawRightText(batch, font, layout, starStr, r.x + r.w - 12f, r.y + 24f, 0.36f, if (stars > 0) SlushUiPalette.ACCENT_WARN else SlushUiPalette.TEXT_SECONDARY)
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
        cardRect.set(34f, 24f, 892f, 492f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, SlushUiPalette.ACCENT_WARN)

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
            GameUiPrimitives.drawButtonFilled(shapes, btnPrizeCards[i], bg, border, 10f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, btnPrizeBack, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_PRIMARY, 10f)
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        GameUiPrimitives.drawLeftText(batch, font, layout, "OFFLINE PRIZE COUNTER", 60f, 484f, 0.54f, SlushUiPalette.TEXT_PRIMARY)
        batch.draw(sprites.hudTicketStrip, 610f, 470f, 28f, 28f)
        GameUiPrimitives.drawLeftText(batch, font, layout, "TICKETS: ${p.tickets}", 646f, 484f, 0.42f, SlushUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BACK", btnPrizeBack.x + btnPrizeBack.w * 0.5f, btnPrizeBack.y + 24f, 0.36f, SlushUiPalette.TEXT_PRIMARY)

        val colTitles = arrayOf(PrizeSlot.CUP_STYLE.label, PrizeSlot.COUNTER_TRIM.label, PrizeSlot.FROSTY_HAT.label)
        for (c in 0 until 3) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, colTitles[c], 192f + c * 288f, 444f, 0.36f, SlushUiPalette.ACCENT_PRIMARY)
        }

        for (i in PrizeCatalog.ITEMS.indices) {
            val item = PrizeCatalog.ITEMS[i]
            val r = btnPrizeCards[i]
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
            GameUiPrimitives.drawLeftText(batch, font, layout, item.name, r.x + 14f, r.y + r.h - 22f, 0.38f, SlushUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawLeftText(batch, font, layout, item.description, r.x + 14f, r.y + 44f, 0.28f, SlushUiPalette.TEXT_SECONDARY)
            GameUiPrimitives.drawLeftText(batch, font, layout, statusStr, r.x + 14f, r.y + 18f, 0.32f, statusCol)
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
        cardRect.set(270f, 82f, 420f, 376f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, SlushUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btnPauseResume, SlushUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btnPauseRestart, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btnPauseSettings, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btnPauseMenu, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 12f)
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSED", 480f, 418f, 0.62f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", 480f, btnPauseResume.y + 26f, 0.42f, SlushUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESTART RUN", 480f, btnPauseRestart.y + 24f, 0.38f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", 480f, btnPauseSettings.y + 24f, 0.38f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MAIN MENU", 480f, btnPauseMenu.y + 24f, 0.38f, SlushUiPalette.TEXT_PRIMARY)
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
        cardRect.set(220f, 52f, 520f, 436f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, accent)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btnResPrimary, accent, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btnResPrize, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_WARN, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btnResMenu, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 12f)
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        val headline = when (summary.outcomePhase) {
            GamePhase.JACKPOT_WIN -> "JACKPOT WIN!"
            GamePhase.SHIFT_COMPLETE -> "SHIFT ${summary.shiftIndex + 1} COMPLETE!"
            else -> "TIME UP!"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, headline, 480f, 452f, 0.60f, accent)

        val subLine = when {
            summary.outcomePhase == GamePhase.SHIFT_COMPLETE ->
                "STARS EARNED: ${"*".repeat(summary.starsEarned)}${"-".repeat(3 - summary.starsEarned)}"
            summary.isNewBest -> "NEW PERSONAL BEST!"
            else -> summary.mode.displayName
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, subLine, 480f, 412f, 0.38f, SlushUiPalette.ACCENT_WARN)

        val perfPct = if (summary.cupsServed > 0) (summary.perfectCount * 100) / summary.cupsServed else 0
        val cupsVal = if (summary.cupQuota > 0) "${summary.cupsServed} / ${summary.cupQuota}" else "${summary.cupsServed}"

        GameUiPrimitives.drawLeftText(batch, font, layout, "CUPS SERVED: $cupsVal", 252f, 358f, 0.38f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "PERFECT: $perfPct%", 252f, 322f, 0.38f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "SPILLS: ${summary.spillCount}", 252f, 286f, 0.38f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "PEAK COMBO: ${summary.peakCombo}", 506f, 358f, 0.38f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "SCORE: ${summary.score}", 506f, 322f, 0.38f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "TICKETS: +${summary.ticketsEarned}", 506f, 286f, 0.38f, SlushUiPalette.ACCENT_WARN)

        val jpNote = when {
            summary.jackpotAwarded > 0 -> "JACKPOT +${summary.jackpotAwarded} PAID! POOL RESET TO 250"
            summary.mode == GameMode.RUSH_50 -> "NEXT JACKPOT POOL: ${summary.jackpotPoolAfter} TICKETS (+10)"
            else -> "TOTAL WALLET: ${engine.progress.tickets} TICKETS"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, jpNote, 480f, 240f, 0.34f, SlushUiPalette.ACCENT_PRIMARY)

        val primaryLabel = if (summary.outcomePhase == GamePhase.SHIFT_COMPLETE && summary.shiftIndex < 11) {
            "NEXT SHIFT"
        } else {
            "PLAY AGAIN"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, primaryLabel, 480f, btnResPrimary.y + 26f, 0.42f, SlushUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PRIZE COUNTER", btnResPrize.x + btnResPrize.w * 0.5f, btnResPrize.y + 24f, 0.34f, SlushUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MAIN MENU", btnResMenu.x + btnResMenu.w * 0.5f, btnResMenu.y + 24f, 0.34f, SlushUiPalette.TEXT_PRIMARY)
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
        cardRect.set(130f, 42f, 700f, 456f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, SlushUiPalette.ACCENT_PRIMARY)

        fun toggleBg(on: Boolean): Color = if (on) SlushUiPalette.ACCENT_PRIMARY else SlushUiPalette.SURFACE_ELEVATED
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btnSetMusic, toggleBg(s.musicEnabled), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnSetSound, toggleBg(s.soundEnabled), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnSetHaptics, toggleBg(s.hapticsEnabled), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnSetColorblind, toggleBg(s.colorblindEmblems), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnSetReducedMotion, toggleBg(s.reducedMotion), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnSetSwirlArcade, toggleBg(s.swirlInArcade), SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnSetReset, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.ACCENT_DANGER, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnSetAbout, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnSetClose, SlushUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", 480f, 466f, 0.56f, SlushUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawLeftText(batch, font, layout, "AUDIO & FEEDBACK", 164f, 420f, 0.34f, SlushUiPalette.ACCENT_PRIMARY)
        drawToggleLabel(batch, font, btnSetMusic, "MUSIC", s.musicEnabled)
        drawToggleLabel(batch, font, btnSetSound, "SFX", s.soundEnabled)
        drawToggleLabel(batch, font, btnSetHaptics, "HAPTICS", s.hapticsEnabled)

        GameUiPrimitives.drawLeftText(batch, font, layout, "ACCESSIBILITY & GAMEPLAY", 164f, 314f, 0.34f, SlushUiPalette.ACCENT_PRIMARY)
        drawToggleLabel(batch, font, btnSetColorblind, "COLORBLIND EMBLEMS", s.colorblindEmblems)
        drawToggleLabel(batch, font, btnSetReducedMotion, "REDUCED MOTION", s.reducedMotion)
        drawToggleLabel(batch, font, btnSetSwirlArcade, "SWIRL IN RUSH", s.swirlInArcade)

        GameUiPrimitives.drawLeftText(batch, font, layout, "DATA & SUPPORT", 164f, 208f, 0.34f, SlushUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET PROGRESS", btnSetReset.x + btnSetReset.w * 0.5f, btnSetReset.y + 24f, 0.34f, SlushUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABOUT SLUSHIE DASH", btnSetAbout.x + btnSetAbout.w * 0.5f, btnSetAbout.y + 24f, 0.34f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", btnSetClose.x + btnSetClose.w * 0.5f, btnSetClose.y + 24f, 0.40f, SlushUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun drawToggleLabel(batch: SpriteBatch, font: com.badlogic.gdx.graphics.g2d.BitmapFont, r: HitRect, title: String, on: Boolean) {
        val textCol = if (on) SlushUiPalette.TEXT_ON_ACCENT else SlushUiPalette.TEXT_PRIMARY
        val label = "$title: ${if (on) "ON" else "OFF"}"
        GameUiPrimitives.drawCenteredText(batch, font, layout, label, r.x + r.w * 0.5f, r.y + r.h * 0.5f, 0.32f, textCol)
    }

    private fun drawAboutModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        cardRect.set(220f, 68f, 520f, 404f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, SlushUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, 480f - 150f, 252f, 300f, 28f, 14f, SlushUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, btnAboutPrivacy, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnAboutRate, SlushUiPalette.SURFACE_ELEVATED, SlushUiPalette.BORDER_SUBTLE, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, btnAboutBack, SlushUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        val logoTex = sprites.happyPuppyLogo
        val lh = 74f
        val lw = lh * (logoTex.width.toFloat() / logoTex.height.toFloat())
        batch.draw(logoTex, 480f - lw * 0.5f, 366f, lw, lh)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "SLUSHIE DASH", 480f, 334f, 0.54f, SlushUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Version ${buildInfo.versionName} (${buildInfo.versionCode})", 480f, 298f, 0.36f, SlushUiPalette.TEXT_PRIMARY)
        val trustText = "Offline - Ad-free - No data collected"
        val baseTrustScale = 0.34f
        font.data.setScale(baseTrustScale)
        layout.setText(font, trustText)
        val trustScale = if (layout.width > 276f && layout.width > 0f) baseTrustScale * (276f / layout.width) else baseTrustScale
        GameUiPrimitives.drawCenteredText(batch, font, layout, trustText, 480f, 266f, trustScale, SlushUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MIT License - Happy Puppy Apps (guyguy2)", 480f, 236f, 0.30f, SlushUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "PRIVACY POLICY", btnAboutPrivacy.x + btnAboutPrivacy.w * 0.5f, btnAboutPrivacy.y + 24f, 0.34f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RATE ON PLAY", btnAboutRate.x + btnAboutRate.w * 0.5f, btnAboutRate.y + 24f, 0.34f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BACK", btnAboutBack.x + btnAboutBack.w * 0.5f, btnAboutBack.y + 24f, 0.40f, SlushUiPalette.TEXT_ON_ACCENT)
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
        cardRect.set(250f, 150f, 460f, 240f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, SlushUiPalette.ACCENT_DANGER)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btnResetCancel, SlushUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btnResetConfirm, SlushUiPalette.ACCENT_DANGER, null, 12f)
        shapes.end()

        val font = sprites.arcadeFont
        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET ALL PROGRESS?", 480f, 344f, 0.48f, SlushUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Clears high scores, shift stars,", 480f, 300f, 0.34f, SlushUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "tickets, and unlocked prizes.", 480f, 272f, 0.34f, SlushUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", btnResetCancel.x + btnResetCancel.w * 0.5f, btnResetCancel.y + 24f, 0.38f, SlushUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET", btnResetConfirm.x + btnResetConfirm.w * 0.5f, btnResetConfirm.y + 24f, 0.38f, SlushUiPalette.TEXT_ON_ACCENT)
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
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = Color(0.043f, 0.063f, 0.125f, splash.backdropAlpha)
        shapes.rect(leftX, bottomY, worldW, worldH)
        val cAlpha = splash.contentAlpha
        if (cAlpha > 0.01f) {
            shapes.color = Color(0.11f, 0.16f, 0.28f, cAlpha)
            shapes.rect(320f, 118f, 320f, 8f)
            shapes.color = Color(0.133f, 0.827f, 0.933f, cAlpha)
            shapes.rect(320f, 118f, 320f * splash.progress, 8f)
        }
        shapes.end()

        if (cAlpha > 0.01f) {
            val font = sprites.arcadeFont
            batch.begin()
            batch.setColor(1f, 1f, 1f, cAlpha)
            val logo = sprites.happyPuppyLogo
            val lh = 136f * splash.contentScale
            val lw = lh * (logo.width.toFloat() / logo.height.toFloat())
            batch.draw(logo, 480f - lw * 0.5f, 286f, lw, lh)
            batch.setColor(1f, 1f, 1f, 1f)

            val pCol = Color(0.97f, 0.98f, 0.99f, cAlpha)
            val sCol = Color(0.58f, 0.64f, 0.72f, cAlpha)
            val aCol = Color(0.13f, 0.83f, 0.93f, cAlpha)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "HAPPY PUPPY APPS PRESENTS", 480f, 250f, 0.36f, sCol)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "SLUSHIE DASH", 480f, 198f, 0.84f, aCol)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "TAP TO SKIP", 480f, 88f, 0.32f, pCol)
            batch.end()
        }
    }

    private fun computeButtonRects(leftX: Float, rightX: Float, worldW: Float, worldH: Float) {
        // HUD Pause (>= 48 u)
        btnPause.set(rightX - 96f, SlushWorld.HUD_BOTTOM + 2f, 84f, 48f)

        // Title header actions
        btnMenuPrize.set(538f, 452f, 166f, 48f)
        btnMenuSettings.set(714f, 452f, 112f, 48f)
        btnMenuAbout.set(834f, 452f, 88f, 48f)

        // Mode 1: Rush difficulties & CTA
        btnDiffCasual.set(42f, 258f, 96f, 48f)
        btnDiffArcade.set(146f, 258f, 96f, 48f)
        btnDiffPro.set(250f, 258f, 96f, 48f)
        btnPlayRush.set(44f, 52f, 300f, 54f)

        // Mode 2 & 3 CTAs
        btnPlayCampaign.set(400f, 52f, 232f, 54f)
        btnPlayEndless.set(686f, 52f, 232f, 54f)

        // Shift Select 3 cols x 4 rows (or 4 cols x 3 rows)
        for (i in 0 until 12) {
            val col = i % 3
            val row = i / 3
            val x = 60f + col * 284f
            val y = 368f - row * 94f
            btnShiftCards[i].set(x, y, 272f, 82f)
        }
        btnShiftBack.set(788f, 458f, 116f, 48f)

        // Prize Counter 3 cols x 3 rows
        for (i in PrizeCatalog.ITEMS.indices) {
            val col = i / 3
            val row = i % 3
            val x = 60f + col * 288f
            val y = 326f - row * 116f
            btnPrizeCards[i].set(x, y, 264f, 102f)
        }
        btnPrizeBack.set(788f, 458f, 116f, 48f)

        // Pause
        btnPauseResume.set(320f, 314f, 320f, 52f)
        btnPauseRestart.set(320f, 252f, 320f, 48f)
        btnPauseSettings.set(320f, 194f, 320f, 48f)
        btnPauseMenu.set(320f, 136f, 320f, 48f)

        // Results
        btnResPrimary.set(260f, 132f, 440f, 52f)
        btnResPrize.set(260f, 70f, 212f, 48f)
        btnResMenu.set(488f, 70f, 212f, 48f)

        // Settings
        btnSetMusic.set(164f, 350f, 200f, 48f)
        btnSetSound.set(380f, 350f, 200f, 48f)
        btnSetHaptics.set(596f, 350f, 200f, 48f)
        btnSetColorblind.set(164f, 244f, 200f, 48f)
        btnSetReducedMotion.set(380f, 244f, 200f, 48f)
        btnSetSwirlArcade.set(596f, 244f, 200f, 48f)
        btnSetReset.set(164f, 138f, 306f, 48f)
        btnSetAbout.set(490f, 138f, 306f, 48f)
        btnSetClose.set(350f, 64f, 260f, 48f)

        // About
        btnAboutPrivacy.set(256f, 152f, 216f, 48f)
        btnAboutRate.set(488f, 152f, 216f, 48f)
        btnAboutBack.set(360f, 86f, 240f, 48f)

        // Confirm Reset (Cancel safe default on left)
        btnResetCancel.set(286f, 174f, 184f, 48f)
        btnResetConfirm.set(490f, 174f, 184f, 48f)
    }
}
