package com.happypuppy.slushiedash.data

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences
import com.happypuppy.slushiedash.sim.PersistedProgress
import com.happypuppy.slushiedash.sim.SettingsData
import com.happypuppy.slushiedash.sim.SlushSaveCodec

/**
 * Corruption-safe local Preferences persistence backed by SlushSaveCodec.
 */
class GameRepository {
    private val prefs: Preferences by lazy {
        Gdx.app.getPreferences(PREFS_NAME)
    }

    fun loadProgress(): PersistedProgress =
        try {
            val raw = prefs.getString(KEY_SAVE_DATA, "")
            SlushSaveCodec.decode(raw)
        } catch (_: Exception) {
            PersistedProgress()
        }

    fun saveProgress(progress: PersistedProgress) {
        try {
            prefs.putString(KEY_SAVE_DATA, SlushSaveCodec.encode(progress))
            prefs.flush()
        } catch (_: Exception) {
            // Ignore storage write errors gracefully
        }
    }

    fun saveSettings(current: PersistedProgress, settings: SettingsData): PersistedProgress {
        val updated = current.copy(settings = settings)
        saveProgress(updated)
        return updated
    }

    companion object {
        private const val PREFS_NAME = "slushie_dash_prefs"
        private const val KEY_SAVE_DATA = "save_v1"
    }
}
