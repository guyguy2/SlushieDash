package com.happypuppy.slushiedash

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.slushiedash.audio.SlushAudioController
import com.happypuppy.slushiedash.data.GameRepository
import com.happypuppy.slushiedash.input.SlushInputController
import com.happypuppy.slushiedash.render.CounterBackdropRenderer
import com.happypuppy.slushiedash.render.SlushSprites
import com.happypuppy.slushiedash.render.StationAndCupRenderer
import com.happypuppy.slushiedash.sim.GameMode
import com.happypuppy.slushiedash.sim.GamePhase
import com.happypuppy.slushiedash.sim.ModeAndShiftCatalog
import com.happypuppy.slushiedash.sim.SimEvent
import com.happypuppy.slushiedash.sim.SlushEngine
import com.happypuppy.slushiedash.sim.SlushWorld
import com.happypuppy.slushiedash.sim.VenueId
import com.happypuppy.slushiedash.ui.AppBuildInfo
import com.happypuppy.slushiedash.ui.HudAction
import com.happypuppy.slushiedash.ui.ModalOverlay
import com.happypuppy.slushiedash.ui.PixelInsets
import com.happypuppy.slushiedash.ui.SlushHudAndModals
import com.happypuppy.slushiedash.ui.StartupSplashController
import com.happypuppy.slushiedash.ui.WorldSafeInsets

/**
 * Thin libGDX ApplicationAdapter wiring ExtendViewport(960f, 540f),
 * pure-Kotlin SlushEngine, 5-station renderers, pointer-isolated input,
 * dynamic audio, Option A UI, and lifecycle auto-pause.
 */
class SlushieDashGdxGame(
    private val buildInfo: AppBuildInfo = AppBuildInfo(),
    private val safeInsetsProvider: () -> PixelInsets = { PixelInsets.ZERO },
    private val onRateApp: () -> Unit = {},
    private val onPrivacyPolicy: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
) : ApplicationAdapter() {

    private lateinit var viewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private lateinit var sprites: SlushSprites
    private lateinit var backdropRenderer: CounterBackdropRenderer
    private lateinit var stationRenderer: StationAndCupRenderer
    private lateinit var inputController: SlushInputController
    private lateinit var audioController: SlushAudioController
    private lateinit var hud: SlushHudAndModals
    private lateinit var repository: GameRepository
    private lateinit var engine: SlushEngine

    private val splashController = StartupSplashController()
    private val frameEvents = ArrayList<SimEvent>(32)

    private var animTime: Float = 0f
    private var notifiedFirstFrame = false
    private var lastPersistedPhase: GamePhase = GamePhase.INTRO
    private var lastPixelInsets: PixelInsets = PixelInsets.ZERO
    private var lastInsetScreenW: Int = -1
    private var lastInsetScreenH: Int = -1
    private var lastInsetWorldW: Float = -1f
    private var lastInsetWorldH: Float = -1f
    private var cachedWorldSafeInsets: WorldSafeInsets = WorldSafeInsets.ZERO

    override fun create() {
        viewport = ExtendViewport(SlushWorld.WORLD_W, SlushWorld.WORLD_H)
        batch = SpriteBatch()
        shapes = ShapeRenderer()
        sprites = SlushSprites()
        backdropRenderer = CounterBackdropRenderer(sprites)
        stationRenderer = StationAndCupRenderer(sprites)
        inputController = SlushInputController()
        audioController = SlushAudioController()
        hud = SlushHudAndModals(sprites, buildInfo)
        repository = GameRepository()

        engine = SlushEngine(initialProgress = repository.loadProgress())

        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                val safeInsets = currentWorldSafeInsets()
                val action = hud.handleTouchDown(viewport, screenX, screenY, engine, splashController.isActive, safeInsets)
                if (action != null) {
                    applyHudAction(action)
                    return true
                }
                if (!splashController.isActive && !hud.isBlockingGameplayInput && engine.phase == GamePhase.PLAYING) {
                    return inputController.onTouchDown(viewport, screenX, screenY, pointer, engine)
                }
                return hud.isBlockingGameplayInput
            }

            override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
                if (!splashController.isActive && !hud.isBlockingGameplayInput && engine.phase == GamePhase.PLAYING) {
                    return inputController.onTouchDragged(viewport, screenX, screenY, pointer, engine)
                }
                return false
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                inputController.onTouchUp(pointer, engine)
                return false
            }

            override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                inputController.onTouchCancelled(pointer, engine)
                return false
            }

            override fun keyDown(keycode: Int): Boolean {
                if (splashController.isActive) {
                    if (keycode == Input.Keys.SPACE || keycode == Input.Keys.ENTER || keycode == Input.Keys.ESCAPE) {
                        applyHudAction(HudAction.SkipIntro)
                        return true
                    }
                    return true
                }
                if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE || keycode == Input.Keys.P) {
                    if (hud.modalOverlay != ModalOverlay.NONE) {
                        hud.closeOverlay()
                        return true
                    }
                    when (engine.phase) {
                        GamePhase.PLAYING, GamePhase.COUNTDOWN -> {
                            engine.pauseGame()
                            inputController.clearAll(engine)
                            audioController.stopLoopsAndPauseMusic()
                            return true
                        }
                        GamePhase.PAUSED -> {
                            engine.resumeGame()
                            return true
                        }
                        GamePhase.SHIFT_SELECT, GamePhase.PRIZE_COUNTER -> {
                            engine.returnToMenu()
                            return true
                        }
                        else -> {}
                    }
                }
                if (!hud.isBlockingGameplayInput && engine.phase == GamePhase.PLAYING) {
                    return inputController.onKeyDown(keycode, engine)
                }
                return false
            }

            override fun keyUp(keycode: Int): Boolean {
                if (!hud.isBlockingGameplayInput && engine.phase == GamePhase.PLAYING) {
                    return inputController.onKeyUp(keycode, engine)
                }
                return false
            }
        }
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    override fun render() {
        val rawDt = Gdx.graphics.deltaTime.coerceIn(0f, SlushWorld.MAX_DT)
        val effectiveReducedMotion = engine.progress.settings.reducedMotion || buildInfo.currentSystemReducedMotion()
        animTime += rawDt

        if (splashController.isActive) {
            splashController.step(rawDt, effectiveReducedMotion)
            if ((!splashController.isActive || splashController.isRevealingUnderlying) && engine.phase == GamePhase.INTRO) {
                engine.finishIntro()
            }
        } else if (engine.phase == GamePhase.INTRO) {
            engine.finishIntro()
        }

        if (!splashController.isActive && hud.modalOverlay == ModalOverlay.NONE) {
            engine.update(rawDt)
        }

        // Persist run results once when entering an end-of-run phase
        if (engine.phase != lastPersistedPhase) {
            if (engine.phase == GamePhase.JACKPOT_WIN ||
                engine.phase == GamePhase.SHIFT_COMPLETE ||
                engine.phase == GamePhase.TIME_UP
            ) {
                repository.saveProgress(engine.progress)
                inputController.clearAll(engine)
            }
            lastPersistedPhase = engine.phase
        }

        frameEvents.clear()
        engine.drainEvents(frameEvents)

        stationRenderer.updateVfx(rawDt, frameEvents, effectiveReducedMotion)
        audioController.update(
            dt = rawDt,
            phase = engine.phase,
            timeRemaining = engine.timeRemaining,
            activePourCount = engine.activePourCount,
            maxActiveFillRatio = engine.maxActiveFillRatio,
            settings = engine.progress.settings,
            effectiveReducedMotion = effectiveReducedMotion,
            events = frameEvents,
        )

        // Camera shake
        val baseCamX = SlushWorld.WORLD_W * 0.5f
        val baseCamY = SlushWorld.WORLD_H * 0.5f
        val shake = audioController.shakeIntensity
        if (shake > 0.01f && !effectiveReducedMotion) {
            val mag = shake * 7f
            viewport.camera.position.set(
                baseCamX + MathUtils.random(-mag, mag),
                baseCamY + MathUtils.random(-mag, mag),
                0f,
            )
        } else {
            viewport.camera.position.set(baseCamX, baseCamY, 0f)
        }
        viewport.apply()

        Gdx.gl.glClearColor(0.043f, 0.063f, 0.125f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        batch.projectionMatrix = viewport.camera.combined
        shapes.projectionMatrix = viewport.camera.combined

        val leftX = viewport.camera.position.x - viewport.worldWidth * 0.5f
        val bottomY = viewport.camera.position.y - viewport.worldHeight * 0.5f
        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight
        val rightX = leftX + worldW

        val activeVenue = resolveVenue()

        // 1. Backdrop sprite pass
        batch.begin()
        backdropRenderer.drawBackdrop(batch, activeVenue, leftX, bottomY, worldW, worldH)
        batch.end()

        // 2. Counter architecture geometry pass
        backdropRenderer.drawCounterArchitecture(shapes, engine, leftX, worldW, animTime)

        // 3. Customers & Frosty Mascot sprite pass
        batch.begin()
        backdropRenderer.drawCustomersAndMascot(batch, engine, leftX, rightX, animTime, effectiveReducedMotion)
        batch.end()
        backdropRenderer.drawMascotHatOverlay(shapes, engine, leftX, rightX, animTime, effectiveReducedMotion)

        // 4. Stations, tanks, rising slush, target bands, lever pads & particles
        stationRenderer.drawShapesPass(shapes, engine, animTime, effectiveReducedMotion)
        batch.begin()
        stationRenderer.drawSpritesAndTextPass(batch, engine, animTime, effectiveReducedMotion)
        batch.end()

        // 5. Option A HUD, modals & startup intro
        hud.draw(batch, shapes, viewport, engine, splashController, currentWorldSafeInsets())

        if (!notifiedFirstFrame) {
            notifiedFirstFrame = true
            onFirstFrameRendered()
        }
    }

    private fun currentWorldSafeInsets(): WorldSafeInsets {
        val px = safeInsetsProvider()
        val sw = viewport.screenWidth
        val sh = viewport.screenHeight
        val ww = viewport.worldWidth
        val wh = viewport.worldHeight
        if (px != lastPixelInsets ||
            sw != lastInsetScreenW ||
            sh != lastInsetScreenH ||
            ww != lastInsetWorldW ||
            wh != lastInsetWorldH
        ) {
            lastPixelInsets = px
            lastInsetScreenW = sw
            lastInsetScreenH = sh
            lastInsetWorldW = ww
            lastInsetWorldH = wh
            cachedWorldSafeInsets = WorldSafeInsets.fromPixels(px, sw, sh, ww, wh)
        }
        return cachedWorldSafeInsets
    }

    private fun resolveVenue(): VenueId = when (engine.mode) {
        GameMode.SHIFT_CAMPAIGN -> ModeAndShiftCatalog.shift(engine.selectedShiftIndex).venue
        GameMode.ENDLESS_FREEZE -> VenueId.GLACIER_ARENA
        GameMode.RUSH_50 -> VenueId.NEON_ARCADE
    }

    private fun applyHudAction(action: HudAction) {
        val snd = engine.progress.settings.soundEnabled
        when (action) {
            HudAction.SkipIntro -> {
                splashController.skip()
                if (engine.phase == GamePhase.INTRO) engine.finishIntro()
            }
            is HudAction.SelectDifficulty -> {
                audioController.playUiClick(snd)
                engine.selectDifficulty(action.difficulty)
                repository.saveProgress(engine.progress)
            }
            HudAction.StartRush -> {
                audioController.playUiClick(snd)
                stationRenderer.resetVfx()
                engine.startRush(engine.progress.settings.lastDifficulty)
            }
            HudAction.OpenShiftSelect -> {
                audioController.playUiClick(snd)
                engine.openShiftSelect()
            }
            HudAction.StartEndless -> {
                audioController.playUiClick(snd)
                stationRenderer.resetVfx()
                engine.startEndless()
            }
            HudAction.OpenPrizeCounter -> {
                audioController.playUiClick(snd)
                engine.openPrizeCounter()
            }
            is HudAction.StartShift -> {
                audioController.playUiClick(snd)
                stationRenderer.resetVfx()
                engine.startShift(action.shiftIndex)
            }
            is HudAction.PurchaseOrEquipPrize -> {
                if (engine.purchaseOrEquipPrize(action.itemId)) {
                    audioController.playTicketPurchase(snd, engine.progress.settings.hapticsEnabled)
                    repository.saveProgress(engine.progress)
                } else {
                    audioController.playUiClick(snd)
                }
            }
            HudAction.PauseGame -> {
                audioController.playUiClick(snd)
                engine.pauseGame()
                inputController.clearAll(engine)
                audioController.stopLoopsAndPauseMusic()
            }
            HudAction.ResumeGame -> {
                audioController.playUiClick(snd)
                engine.resumeGame()
            }
            HudAction.RestartGame -> {
                audioController.playUiClick(snd)
                stationRenderer.resetVfx()
                inputController.clearAll(engine)
                engine.restartCurrentRun()
            }
            HudAction.NextShift -> {
                audioController.playUiClick(snd)
                stationRenderer.resetVfx()
                inputController.clearAll(engine)
                engine.startShift((engine.selectedShiftIndex + 1).coerceAtMost(11))
            }
            HudAction.ReturnToMenu -> {
                audioController.playUiClick(snd)
                inputController.clearAll(engine)
                engine.returnToMenu()
            }
            HudAction.OpenSettings -> {
                audioController.playUiClick(snd)
                hud.openSettings()
            }
            HudAction.OpenAbout -> {
                audioController.playUiClick(snd)
                hud.openAbout()
            }
            HudAction.CloseOverlay -> {
                audioController.playUiClick(snd)
                hud.closeOverlay()
            }
            HudAction.ToggleSound -> {
                val cur = engine.progress.settings
                val updated = cur.copy(soundEnabled = !cur.soundEnabled)
                engine.updateSettings(updated)
                repository.saveProgress(engine.progress)
                audioController.playUiClick(updated.soundEnabled)
            }
            HudAction.ToggleMusic -> {
                audioController.playUiClick(snd)
                val cur = engine.progress.settings
                engine.updateSettings(cur.copy(musicEnabled = !cur.musicEnabled))
                repository.saveProgress(engine.progress)
            }
            HudAction.ToggleHaptics -> {
                audioController.playUiClick(snd)
                val cur = engine.progress.settings
                engine.updateSettings(cur.copy(hapticsEnabled = !cur.hapticsEnabled))
                repository.saveProgress(engine.progress)
            }
            HudAction.ToggleColorblind -> {
                audioController.playUiClick(snd)
                val cur = engine.progress.settings
                engine.updateSettings(cur.copy(colorblindEmblems = !cur.colorblindEmblems))
                repository.saveProgress(engine.progress)
            }
            HudAction.ToggleReducedMotion -> {
                audioController.playUiClick(snd)
                val cur = engine.progress.settings
                engine.updateSettings(cur.copy(reducedMotion = !cur.reducedMotion))
                repository.saveProgress(engine.progress)
            }
            HudAction.ToggleSwirlInArcade -> {
                audioController.playUiClick(snd)
                val cur = engine.progress.settings
                engine.updateSettings(cur.copy(swirlInArcade = !cur.swirlInArcade))
                repository.saveProgress(engine.progress)
            }
            HudAction.PromptResetProgress -> {
                audioController.playUiClick(snd)
                hud.promptResetConfirmation()
            }
            HudAction.ConfirmResetProgress -> {
                audioController.playUiClick(snd)
                engine.resetAllProgress()
                repository.saveProgress(engine.progress)
                hud.closeOverlay()
            }
            HudAction.CancelResetProgress -> {
                audioController.playUiClick(snd)
                hud.closeOverlay()
            }
            HudAction.OpenPrivacyPolicy -> {
                audioController.playUiClick(snd)
                onPrivacyPolicy()
            }
            HudAction.OpenRateApp -> {
                audioController.playUiClick(snd)
                onRateApp()
            }
        }
    }

    override fun pause() {
        if (::engine.isInitialized &&
            (engine.phase == GamePhase.PLAYING || engine.phase == GamePhase.COUNTDOWN)
        ) {
            engine.pauseGame()
        }
        if (::inputController.isInitialized && ::engine.isInitialized) {
            inputController.clearAll(engine)
        }
        if (::audioController.isInitialized) {
            audioController.stopLoopsAndPauseMusic()
        }
        if (::repository.isInitialized && ::engine.isInitialized) {
            repository.saveProgress(engine.progress)
        }
    }

    override fun dispose() {
        if (::batch.isInitialized) batch.dispose()
        if (::shapes.isInitialized) shapes.dispose()
        if (::sprites.isInitialized) sprites.dispose()
        if (::audioController.isInitialized) audioController.dispose()
    }
}
