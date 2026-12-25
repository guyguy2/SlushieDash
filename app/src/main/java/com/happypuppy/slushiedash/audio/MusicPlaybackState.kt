package com.happypuppy.slushiedash.audio

import com.happypuppy.slushiedash.sim.GamePhase

/**
 * Pure-Kotlin music track routing and external-pause state machine.
 * Zero android.* or com.badlogic.gdx.* imports for deterministic JVM testing.
 */
enum class MusicTrackId {
    TITLE,
    RUSH_MAIN,
    RUSH_FINAL10,
    JACKPOT_FANFARE,
}

sealed interface MusicCommand {
    data object None : MusicCommand
    data object StopAll : MusicCommand
    data object PauseCurrent : MusicCommand
    data class SwitchAndPlay(val track: MusicTrackId) : MusicCommand
    data class ResumeCurrent(val track: MusicTrackId) : MusicCommand
}

class MusicPlaybackState {
    var currentTrack: MusicTrackId? = null
        private set
    var lastPhase: GamePhase = GamePhase.INTRO
        private set
    var pausedExternally: Boolean = false
        private set

    fun update(
        phase: GamePhase,
        timeRemaining: Float,
        musicEnabled: Boolean,
        isCurrentPlaying: Boolean,
    ): MusicCommand {
        if (!musicEnabled || phase == GamePhase.INTRO) {
            currentTrack = null
            pausedExternally = false
            lastPhase = phase
            return MusicCommand.StopAll
        }

        val desired: MusicTrackId? = when (phase) {
            GamePhase.INTRO -> null
            GamePhase.READY,
            GamePhase.SHIFT_SELECT,
            GamePhase.PRIZE_COUNTER,
            GamePhase.COUNTDOWN -> MusicTrackId.TITLE
            GamePhase.PLAYING -> if (timeRemaining <= 10.0f) MusicTrackId.RUSH_FINAL10 else MusicTrackId.RUSH_MAIN
            GamePhase.PAUSED -> currentTrack
            GamePhase.JACKPOT_WIN,
            GamePhase.SHIFT_COMPLETE -> MusicTrackId.JACKPOT_FANFARE
            GamePhase.TIME_UP -> MusicTrackId.TITLE
        }

        if (phase == GamePhase.PAUSED) {
            lastPhase = phase
            return if (currentTrack != null && isCurrentPlaying) {
                MusicCommand.PauseCurrent
            } else {
                MusicCommand.None
            }
        }

        val command: MusicCommand = if (desired != currentTrack) {
            pausedExternally = false
            currentTrack = desired
            if (desired != null) MusicCommand.SwitchAndPlay(desired) else MusicCommand.StopAll
        } else if (desired != null && !isCurrentPlaying && (lastPhase == GamePhase.PAUSED || pausedExternally)) {
            pausedExternally = false
            MusicCommand.ResumeCurrent(desired)
        } else {
            MusicCommand.None
        }

        lastPhase = phase
        return command
    }

    fun onExternalPause(isCurrentPlaying: Boolean): Boolean {
        if (currentTrack != null && isCurrentPlaying) {
            pausedExternally = true
            return true
        }
        return false
    }

    fun reset() {
        currentTrack = null
        lastPhase = GamePhase.INTRO
        pausedExternally = false
    }
}
