package com.happypuppy.slushiedash.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.happypuppy.slushiedash.sim.GamePhase
import com.happypuppy.slushiedash.sim.SettingsData
import com.happypuppy.slushiedash.sim.SimEvent

/**
 * Dynamic audio, pour-loop pitch modulation, reactive Final-10s music,
 * cooldown-throttled SFX pool, haptics, and reduced-motion screen shake controller.
 */
class SlushAudioController {
    private val titleMusic: Music = loadMusic("music/slush_title.wav", looping = true)
    private val rushMainMusic: Music = loadMusic("music/slush_rush_main.wav", looping = true)
    private val rushFinal10Music: Music = loadMusic("music/slush_rush_final10.wav", looping = true)
    private val jackpotFanfare: Music = loadMusic("music/slush_jackpot_fanfare.wav", looping = false)

    private val pourLoopSound: Sound = loadSound("sfx/slush_pour_loop.wav")
    private var pourLoopId: Long = -1L

    private val sfxLeverPull: Sound = loadSound("sfx/lever_pull.wav")
    private val sfxLeverRelease: Sound = loadSound("sfx/lever_release.wav")
    private val sfxCupSlideIn: Sound = loadSound("sfx/cup_slide_in.wav")
    private val sfxFillZoneCue: Sound = loadSound("sfx/fill_zone_cue.wav")
    private val sfxUnderfillBump: Sound = loadSound("sfx/underfill_bump.wav")
    private val sfxEmptyDripWarn: Sound = loadSound("sfx/empty_drip_warn.wav")
    private val sfxCupServed: Sound = loadSound("sfx/cup_served.wav")
    private val sfxPerfectDomeChime: Sound = loadSound("sfx/perfect_dome_chime.wav")
    private val sfxComboTierUp: Sound = loadSound("sfx/combo_tier_up.wav")
    private val sfxSwirlZip: Sound = loadSound("sfx/swirl_zip.wav")
    private val sfxVipCupChime: Sound = loadSound("sfx/vip_cup_chime.wav")
    private val sfxLaneReadyDing: Sound = loadSound("sfx/lane_ready_ding.wav")
    private val sfxTicketClatter: Sound = loadSound("sfx/ticket_clatter.wav")
    private val sfxOverflowSplat: Sound = loadSound("sfx/overflow_splat.wav")
    private val sfxSpongeWipe: Sound = loadSound("sfx/sponge_wipe.wav")
    private val sfxCountdownBeep: Sound = loadSound("sfx/countdown_beep.wav")
    private val sfxCountdownGo: Sound = loadSound("sfx/countdown_go.wav")
    private val sfxClockUrgentTick: Sound = loadSound("sfx/clock_urgent_tick.wav")
    private val sfxShiftComplete: Sound = loadSound("sfx/shift_complete.wav")
    private val sfxUiClick: Sound = loadSound("sfx/ui_click.wav")

    private val lastPlayMs = HashMap<String, Long>(24)
    private var currentMusic: Music? = null
    private var lastPhase: GamePhase = GamePhase.INTRO
    private var elapsedMs: Long = 0L

    var shakeIntensity: Float = 0f
        private set

    fun update(
        dt: Float,
        phase: GamePhase,
        timeRemaining: Float,
        activePourCount: Int,
        maxActiveFillRatio: Float,
        settings: SettingsData,
        effectiveReducedMotion: Boolean,
        events: List<SimEvent>,
    ) {
        elapsedMs += (dt * 1000f).toLong().coerceAtLeast(1L)

        // Decay trauma screen shake
        if (shakeIntensity > 0f) {
            shakeIntensity = (shakeIntensity - dt * 2.4f).coerceAtLeast(0f)
        }
        if (effectiveReducedMotion) {
            shakeIntensity = 0f
        }

        // Update reactive music track
        updateMusic(phase, timeRemaining, settings.musicEnabled)

        // Update continuous slush pour loop + pitch bend
        val shouldPour = phase == GamePhase.PLAYING && activePourCount > 0 && settings.soundEnabled
        if (shouldPour) {
            val pitch = (0.94f + maxActiveFillRatio.coerceIn(0f, 1.15f) * 0.21f).coerceIn(0.94f, 1.18f)
            if (pourLoopId == -1L) {
                pourLoopId = pourLoopSound.loop(0.72f, pitch, 0f)
            } else {
                pourLoopSound.setPitch(pourLoopId, pitch)
            }
        } else {
            stopPourLoop()
        }

        // Dispatch simulation events
        for (ev in events) {
            handleEvent(ev, settings, effectiveReducedMotion)
        }
        lastPhase = phase
    }

    private fun handleEvent(
        ev: SimEvent,
        settings: SettingsData,
        effectiveReducedMotion: Boolean,
    ) {
        when (ev) {
            is SimEvent.LeverPull -> if (settings.soundEnabled) playThrottled("lever_pull", sfxLeverPull, 0.65f)
            is SimEvent.LeverRelease -> if (settings.soundEnabled) playThrottled("lever_rel", sfxLeverRelease, 0.55f)
            is SimEvent.CupEnter -> {
                if (settings.soundEnabled) {
                    playThrottled("cup_enter", sfxCupSlideIn, 0.55f)
                    if (ev.isVip) {
                        playThrottled("vip_chime", sfxVipCupChime, 0.85f)
                    } else {
                        playThrottled("lane_ding", sfxLaneReadyDing, 0.35f)
                    }
                }
            }
            is SimEvent.EnterTargetZone -> if (settings.soundEnabled) playThrottled("zone_cue", sfxFillZoneCue, 0.85f)
            is SimEvent.Underfill -> if (settings.soundEnabled) playThrottled("underfill", sfxUnderfillBump, 0.72f)
            is SimEvent.EmptyDripWarn -> {
                if (settings.soundEnabled) playThrottled("empty_warn", sfxEmptyDripWarn, 0.72f)
                vibrate(settings.hapticsEnabled, 28)
            }
            is SimEvent.CupServed -> {
                if (settings.soundEnabled) {
                    if (ev.perfect) {
                        playThrottled("perfect", sfxPerfectDomeChime, 0.90f)
                    } else {
                        playThrottled("served", sfxCupServed, 0.80f)
                    }
                }
                vibrate(settings.hapticsEnabled, if (ev.perfect) 24 else 14)
            }
            is SimEvent.ComboTierUp -> if (settings.soundEnabled) playThrottled("combo", sfxComboTierUp, 0.85f)
            is SimEvent.SwirlTransfer -> if (settings.soundEnabled) playThrottled("swirl", sfxSwirlZip, 0.85f)
            is SimEvent.OverflowSpill -> {
                if (settings.soundEnabled) playThrottled("splat", sfxOverflowSplat, 0.95f)
                vibrate(settings.hapticsEnabled, 65)
                if (!effectiveReducedMotion) {
                    shakeIntensity = 1.0f
                }
            }
            is SimEvent.SpongeWipe -> if (settings.soundEnabled) playThrottled("wipe", sfxSpongeWipe, 0.60f)
            is SimEvent.CountdownTick -> if (settings.soundEnabled) playThrottled("cd_beep", sfxCountdownBeep, 0.78f)
            is SimEvent.CountdownGo -> {
                if (settings.soundEnabled) playThrottled("cd_go", sfxCountdownGo, 0.88f)
                vibrate(settings.hapticsEnabled, 30)
            }
            is SimEvent.ClockUrgentTick -> if (settings.soundEnabled) playThrottled("urgent", sfxClockUrgentTick, 0.65f)
            is SimEvent.ShiftComplete -> {
                if (settings.soundEnabled) {
                    playThrottled("shift_done", sfxShiftComplete, 0.90f)
                    playThrottled("tickets", sfxTicketClatter, 0.75f)
                }
                vibrate(settings.hapticsEnabled, 40)
            }
            is SimEvent.JackpotWin -> {
                if (settings.soundEnabled) playThrottled("tickets", sfxTicketClatter, 0.90f)
                vibrate(settings.hapticsEnabled, 70)
            }
            is SimEvent.TimeUp -> {
                if (settings.soundEnabled && ev.ticketsEarned > 0) {
                    playThrottled("tickets", sfxTicketClatter, 0.70f)
                }
            }
        }
    }

    fun playUiClick(soundEnabled: Boolean) {
        if (soundEnabled) {
            playThrottled("ui_click", sfxUiClick, 0.65f)
        }
    }

    fun playTicketPurchase(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (soundEnabled) {
            playThrottled("tickets", sfxTicketClatter, 0.85f)
        }
        vibrate(hapticsEnabled, 22)
    }

    private fun updateMusic(phase: GamePhase, timeRemaining: Float, musicEnabled: Boolean) {
        if (!musicEnabled || phase == GamePhase.INTRO) {
            stopAllMusic()
            return
        }
        val desired: Music? = when (phase) {
            GamePhase.INTRO -> null
            GamePhase.READY,
            GamePhase.SHIFT_SELECT,
            GamePhase.PRIZE_COUNTER,
            GamePhase.COUNTDOWN -> titleMusic
            GamePhase.PLAYING -> if (timeRemaining <= 10.0f) rushFinal10Music else rushMainMusic
            GamePhase.PAUSED -> currentMusic // pause music cleanly instead of switching
            GamePhase.JACKPOT_WIN,
            GamePhase.SHIFT_COMPLETE -> jackpotFanfare
            GamePhase.TIME_UP -> titleMusic
        }

        if (phase == GamePhase.PAUSED) {
            if (currentMusic?.isPlaying == true) currentMusic?.pause()
            return
        }

        if (desired !== currentMusic) {
            currentMusic?.stop()
            currentMusic = desired
            if (desired != null) {
                desired.volume = 0.55f
                desired.play()
            }
        } else if (desired != null && !desired.isPlaying && lastPhase == GamePhase.PAUSED) {
            desired.play()
        }
    }

    fun stopLoopsAndPauseMusic() {
        stopPourLoop()
        if (currentMusic?.isPlaying == true) {
            currentMusic?.pause()
        }
    }

    private fun stopPourLoop() {
        if (pourLoopId != -1L) {
            pourLoopSound.stop(pourLoopId)
            pourLoopId = -1L
        }
    }

    private fun stopAllMusic() {
        currentMusic?.stop()
        currentMusic = null
    }

    private fun playThrottled(key: String, sound: Sound, volume: Float) {
        val last = lastPlayMs[key] ?: -1000L
        if (elapsedMs - last < SFX_COOLDOWN_MS) return
        lastPlayMs[key] = elapsedMs
        sound.play(volume)
    }

    private fun vibrate(enabled: Boolean, ms: Int) {
        if (!enabled) return
        try {
            Gdx.input.vibrate(ms)
        } catch (_: Exception) {
            // Device without vibrator
        }
    }

    private fun loadMusic(path: String, looping: Boolean): Music =
        Gdx.audio.newMusic(Gdx.files.internal(path)).apply {
            isLooping = looping
            volume = 0.55f
        }

    private fun loadSound(path: String): Sound =
        Gdx.audio.newSound(Gdx.files.internal(path))

    fun dispose() {
        stopPourLoop()
        stopAllMusic()
        titleMusic.dispose()
        rushMainMusic.dispose()
        rushFinal10Music.dispose()
        jackpotFanfare.dispose()
        pourLoopSound.dispose()
        sfxLeverPull.dispose()
        sfxLeverRelease.dispose()
        sfxCupSlideIn.dispose()
        sfxFillZoneCue.dispose()
        sfxUnderfillBump.dispose()
        sfxEmptyDripWarn.dispose()
        sfxCupServed.dispose()
        sfxPerfectDomeChime.dispose()
        sfxComboTierUp.dispose()
        sfxSwirlZip.dispose()
        sfxVipCupChime.dispose()
        sfxLaneReadyDing.dispose()
        sfxTicketClatter.dispose()
        sfxOverflowSplat.dispose()
        sfxSpongeWipe.dispose()
        sfxCountdownBeep.dispose()
        sfxCountdownGo.dispose()
        sfxClockUrgentTick.dispose()
        sfxShiftComplete.dispose()
        sfxUiClick.dispose()
    }

    companion object {
        private const val SFX_COOLDOWN_MS = 45L
    }
}
