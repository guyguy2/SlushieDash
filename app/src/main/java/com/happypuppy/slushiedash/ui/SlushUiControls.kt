package com.happypuppy.slushiedash.ui

import com.happypuppy.slushiedash.sim.SlushWorld

/**
 * Pure-Kotlin registry of Slushie Dash icon controls per common_ui/STANDARDS.md Section 2.4.
 * Zero android.* or com.badlogic.gdx.* imports so JVM tests verify touch targets, gaps,
 * non-overlap, and contentDescriptions deterministically.
 */
enum class SlushControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
}

enum class SlushControlScreen {
    HUD,
    TITLE,
    SHIFT_SELECT,
    PRIZE_COUNTER,
    PAUSE,
    RESULTS,
    SETTINGS,
    ABOUT,
}

data class SlushIconControlSpec(
    val id: String,
    val screen: SlushControlScreen,
    val contentDescription: String,
    val tier: SlushControlTier,
    val bounds: HitRect,
    val hasToggleVisualState: Boolean = false,
)

object SlushUiControls {
    const val MIN_TOUCH_TARGET: Float = SlushUiLayout.MIN_TOUCH_TARGET
    const val MIN_GAP: Float = 8f

    fun controlsForDefaultWorld(rightX: Float = SlushWorld.WORLD_W): List<SlushIconControlSpec> = listOf(
        // HUD Pause (Tier 1 icon-only bars)
        SlushIconControlSpec(
            id = "hud_pause",
            screen = SlushControlScreen.HUD,
            contentDescription = "Pause run",
            tier = SlushControlTier.ICON_ONLY,
            bounds = SlushUiLayout.Hud.pauseButtonRect(rightX),
        ),

        // Title header utility buttons
        SlushIconControlSpec(
            id = "title_prizes",
            screen = SlushControlScreen.TITLE,
            contentDescription = "Open prize counter",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Title.btnPrize,
        ),
        SlushIconControlSpec(
            id = "title_settings",
            screen = SlushControlScreen.TITLE,
            contentDescription = "Open settings",
            tier = SlushControlTier.ICON_ONLY,
            bounds = SlushUiLayout.Title.btnSettings,
        ),
        SlushIconControlSpec(
            id = "title_about",
            screen = SlushControlScreen.TITLE,
            contentDescription = "About Slushie Dash",
            tier = SlushControlTier.ICON_ONLY,
            bounds = SlushUiLayout.Title.btnAbout,
        ),

        // Shift Select & Prize Counter back controls
        SlushIconControlSpec(
            id = "shift_back",
            screen = SlushControlScreen.SHIFT_SELECT,
            contentDescription = "Back to main menu",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.ShiftSelect.btnBack,
        ),
        SlushIconControlSpec(
            id = "prize_back",
            screen = SlushControlScreen.PRIZE_COUNTER,
            contentDescription = "Back to main menu",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.PrizeCounter.btnBack,
        ),

        // Pause modal
        SlushIconControlSpec(
            id = "pause_restart",
            screen = SlushControlScreen.PAUSE,
            contentDescription = "Restart run",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Pause.btnRestart,
        ),
        SlushIconControlSpec(
            id = "pause_settings",
            screen = SlushControlScreen.PAUSE,
            contentDescription = "Open settings",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Pause.btnSettings,
        ),
        SlushIconControlSpec(
            id = "pause_menu",
            screen = SlushControlScreen.PAUSE,
            contentDescription = "Return to main menu",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Pause.btnMenu,
        ),

        // Results modal
        SlushIconControlSpec(
            id = "results_prizes",
            screen = SlushControlScreen.RESULTS,
            contentDescription = "Open prize counter",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Results.btnPrize,
        ),
        SlushIconControlSpec(
            id = "results_menu",
            screen = SlushControlScreen.RESULTS,
            contentDescription = "Return to main menu",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Results.btnMenu,
        ),

        // Settings modal
        SlushIconControlSpec(
            id = "settings_close",
            screen = SlushControlScreen.SETTINGS,
            contentDescription = "Close settings",
            tier = SlushControlTier.ICON_ONLY,
            bounds = SlushUiLayout.Settings.btnCloseTop,
        ),
        SlushIconControlSpec(
            id = "settings_music",
            screen = SlushControlScreen.SETTINGS,
            contentDescription = "Toggle music",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Settings.btnMusic,
            hasToggleVisualState = true,
        ),
        SlushIconControlSpec(
            id = "settings_sound",
            screen = SlushControlScreen.SETTINGS,
            contentDescription = "Toggle sound effects",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Settings.btnSound,
            hasToggleVisualState = true,
        ),
        SlushIconControlSpec(
            id = "settings_haptics",
            screen = SlushControlScreen.SETTINGS,
            contentDescription = "Toggle haptic feedback",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Settings.btnHaptics,
            hasToggleVisualState = true,
        ),
        SlushIconControlSpec(
            id = "settings_colorblind",
            screen = SlushControlScreen.SETTINGS,
            contentDescription = "Toggle colorblind emblems",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Settings.btnColorblind,
            hasToggleVisualState = true,
        ),
        SlushIconControlSpec(
            id = "settings_reduced_motion",
            screen = SlushControlScreen.SETTINGS,
            contentDescription = "Toggle reduced motion",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Settings.btnReducedMotion,
            hasToggleVisualState = true,
        ),
        SlushIconControlSpec(
            id = "settings_swirl_rush",
            screen = SlushControlScreen.SETTINGS,
            contentDescription = "Toggle swirl cups in rush mode",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Settings.btnSwirlArcade,
            hasToggleVisualState = true,
        ),
        SlushIconControlSpec(
            id = "settings_about",
            screen = SlushControlScreen.SETTINGS,
            contentDescription = "About Slushie Dash",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.Settings.btnAbout,
        ),

        // About modal
        SlushIconControlSpec(
            id = "about_close",
            screen = SlushControlScreen.ABOUT,
            contentDescription = "Close about modal",
            tier = SlushControlTier.ICON_ONLY,
            bounds = SlushUiLayout.About.btnCloseTop,
        ),
        SlushIconControlSpec(
            id = "about_privacy",
            screen = SlushControlScreen.ABOUT,
            contentDescription = "Open privacy policy",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.About.btnPrivacy,
        ),
        SlushIconControlSpec(
            id = "about_rate",
            screen = SlushControlScreen.ABOUT,
            contentDescription = "Rate on Google Play",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.About.btnRate,
        ),
        SlushIconControlSpec(
            id = "about_back",
            screen = SlushControlScreen.ABOUT,
            contentDescription = "Back",
            tier = SlushControlTier.ICON_AND_LABEL,
            bounds = SlushUiLayout.About.btnBack,
        ),
    )
}
