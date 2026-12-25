package com.happypuppy.slushiedash

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.slushiedash.audio.MusicCommand
import com.happypuppy.slushiedash.audio.MusicPlaybackState
import com.happypuppy.slushiedash.audio.MusicTrackId
import com.happypuppy.slushiedash.input.SlushInputController
import com.happypuppy.slushiedash.render.FrostyMascotLayout
import com.happypuppy.slushiedash.render.StationCleanupLayout
import com.happypuppy.slushiedash.sim.CupSize
import com.happypuppy.slushiedash.sim.FlavorId
import com.happypuppy.slushiedash.sim.GamePhase
import com.happypuppy.slushiedash.sim.RushDifficulty
import com.happypuppy.slushiedash.sim.SlushEngine
import com.happypuppy.slushiedash.sim.SlushWorld
import com.happypuppy.slushiedash.sim.StationState
import com.happypuppy.slushiedash.ui.AppBuildInfo
import com.happypuppy.slushiedash.ui.HitRect
import com.happypuppy.slushiedash.ui.PixelInsets
import com.happypuppy.slushiedash.ui.SlushFormatters
import com.happypuppy.slushiedash.ui.SlushUiLayout
import com.happypuppy.slushiedash.ui.WorldSafeInsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class AuditP1FixesTest {

    // --- F2: External background pause resumes titleMusic on menu/results without replaying finished fanfare ---

    @Test
    fun musicPlaybackStateResumesTitleMusicAfterExternalBackgroundPauseOnMenuAndResults() {
        val phases = listOf(
            GamePhase.READY,
            GamePhase.SHIFT_SELECT,
            GamePhase.PRIZE_COUNTER,
            GamePhase.TIME_UP,
        )
        for (phase in phases) {
            val state = MusicPlaybackState()
            val start = state.update(phase, timeRemaining = 45f, musicEnabled = true, isCurrentPlaying = false)
            assertEquals("Expected TITLE start on $phase", MusicCommand.SwitchAndPlay(MusicTrackId.TITLE), start)

            // App backgrounded while title music is actively playing
            assertTrue("External pause should mark playing track", state.onExternalPause(isCurrentPlaying = true))
            assertTrue(state.pausedExternally)

            // App returns to foreground on same phase with track paused (isCurrentPlaying = false)
            val resume = state.update(phase, timeRemaining = 45f, musicEnabled = true, isCurrentPlaying = false)
            assertEquals("Expected TITLE resume on $phase", MusicCommand.ResumeCurrent(MusicTrackId.TITLE), resume)
            assertFalse(state.pausedExternally)
        }
    }

    @Test
    fun musicPlaybackStateDoesNotReplayCompletedOneShotFanfareAfterBackgrounding() {
        val state = MusicPlaybackState()
        val start = state.update(GamePhase.JACKPOT_WIN, timeRemaining = 12f, musicEnabled = true, isCurrentPlaying = false)
        assertEquals(MusicCommand.SwitchAndPlay(MusicTrackId.JACKPOT_FANFARE), start)

        // Fanfare finishes naturally (isCurrentPlaying = false) before user backgrounds app
        assertFalse(state.onExternalPause(isCurrentPlaying = false))
        assertFalse(state.pausedExternally)

        val onReturn = state.update(GamePhase.JACKPOT_WIN, timeRemaining = 12f, musicEnabled = true, isCurrentPlaying = false)
        assertEquals("Completed fanfare must not replay on foreground return", MusicCommand.None, onReturn)
    }

    // --- F3: Cached reduced-motion provider updates cleanly without IPC per call ---

    @Test
    fun appBuildInfoReadsCachedReducedMotionFlag() {
        var cached = false
        val info = AppBuildInfo(
            versionName = "1.0.4",
            versionCode = 5L,
            systemReducedMotion = cached,
            systemReducedMotionProvider = { cached },
        )
        assertFalse(info.currentSystemReducedMotion())
        cached = true
        assertTrue(info.currentSystemReducedMotion())
    }

    // --- F5: Locale-independent pure-ASCII formatting compatible with arcade_ui.fnt ---

    @Test
    fun formattersEmitPureAsciiDigitsUnderArabicAndGermanLocales() {
        val fnt = listOf(
            File("src/main/assets/fonts/arcade_ui.fnt"),
            File("app/src/main/assets/fonts/arcade_ui.fnt"),
        ).firstOrNull { it.exists() } ?: error("arcade_ui.fnt not found")
        val supportedChars = fnt.readLines()
            .filter { it.startsWith("char ") }
            .mapNotNull { line ->
                Regex("id=(\\d+)").find(line)?.groupValues?.get(1)?.toIntOrNull()?.toChar()
            }
            .toSet()

        val previousLocale = Locale.getDefault()
        try {
            for (locale in listOf(Locale.forLanguageTag("ar-EG"), Locale.GERMANY, Locale.US)) {
                Locale.setDefault(locale)
                val sb = StringBuilder(10)

                SlushFormatters.appendTimerTenths(SlushFormatters.toNonNegativeTenths(55.0f), sb)
                assertEquals("55.0s", sb.toString())

                SlushFormatters.appendTimerTenths(SlushFormatters.toNonNegativeTenths(9.5f), sb)
                assertEquals("09.5s", sb.toString())

                SlushFormatters.appendTimerTenths(SlushFormatters.toNonNegativeTenths(0.0f), sb)
                assertEquals("00.0s", sb.toString())

                SlushFormatters.appendTimerTenths(SlushFormatters.toNonNegativeTenths(9.96f), sb)
                assertEquals("10.0s", sb.toString())

                val bestTime = SlushFormatters.formatTenthsSeconds(38.0f)
                assertEquals("38.0s", bestTime)

                val bonus = SlushFormatters.formatTimeBonus(2.5f)
                assertEquals("+2.5s", bonus)

                for (s in listOf(sb.toString(), bestTime, bonus)) {
                    for (ch in s) {
                        assertTrue("Char '$ch' (U+${ch.code.toString(16)}) missing from arcade_ui.fnt under $locale", ch in supportedChars)
                    }
                }
            }
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    // --- F9: Display cutout & gesture safe-area insets shift HUD bounds inward ---

    @Test
    fun safeAreaInsetsConvertPixelsAndShiftHudControlsInward() {
        // Pixel 10 landscape: 2424x1080 -> ExtendViewport world is 1212x540 (leftX = -126, rightX = 1086)
        val px = PixelInsets(left = 128, top = 0, right = 72, bottom = 0)
        val world = WorldSafeInsets.fromPixels(
            insets = px,
            screenWidthPx = 2424,
            screenHeightPx = 1080,
            worldWidth = 1212f,
            worldHeight = 540f,
        )
        assertEquals(64f, world.left, 0.01f)
        assertEquals(36f, world.right, 0.01f)

        val leftX = -126f
        val rightX = 1086f
        val rawMode = SlushUiLayout.Hud.modePillRect(leftX)
        val safeMode = SlushUiLayout.Hud.modePillRect(leftX, safeInsets = world)
        assertEquals(rawMode.x + 64f, safeMode.x, 0.01f)
        assertTrue("Mode pill must clear left display cutout", safeMode.x >= leftX + world.left)

        val rawPause = SlushUiLayout.Hud.pauseButtonRect(rightX)
        val safePause = SlushUiLayout.Hud.pauseButtonRect(rightX, safeInsets = world)
        assertEquals(rawPause.x - 36f, safePause.x, 0.01f)
        assertTrue("Pause button must clear right edge gesture inset", safePause.right <= rightX - world.right)
    }

    // --- F11: Colorblind station pad labels retain 1..5 station index for SWIRL->N ---

    @Test
    fun colorblindStationPadLabelsPreserveStationIndices() {
        for (i in FlavorId.entries.indices) {
            val label = SlushFormatters.colorblindStationPadLabel(i, FlavorId.entries[i])
            assertTrue("Label '$label' must start with 1-based station index '${i + 1} '", label.startsWith("${i + 1} "))
            assertTrue("Label '$label' must include flavor short label", label.contains(FlavorId.entries[i].shortLabel))
        }
    }

    // --- F12: touchCancelled releases held station lever cleanly into DRIP_SETTLING ---

    @Test
    fun touchCancelledReleasesLeverAndEntersDripSettling() {
        val engine = SlushEngine(startInReady = true)
        engine.startRush(RushDifficulty.ARCADE)
        engine.skipCountdownForPlay()
        for (s in engine.stations) s.clearCupAndResetIdle()
        engine.spawnTestOrder(stationIndex = 2, cupSize = CupSize.LARGE)

        val controller = SlushInputController()
        // Identity world-space viewport stub (screen coords map 1:1 to world coords)
        val viewport = object : Viewport() {
            override fun unproject(screenCoords: Vector2): Vector2 = screenCoords
        }

        val cx = SlushWorld.stationCenterX(2).toInt()
        val cy = 80
        assertTrue(controller.onTouchDown(viewport, cx, cy, pointer = 0, engine = engine))
        assertTrue(engine.stations[2].leverHeld)
        assertEquals(StationState.POURING, engine.stations[2].state)

        // Advance partway through pour, then cancel the touch pointer (e.g. edge gesture / notification shade)
        repeat(20) { engine.update(SlushWorld.FIXED_STEP) }
        controller.onTouchCancelled(pointer = 0, engine = engine)

        assertFalse("Lever must release on touchCancelled", engine.stations[2].leverHeld)
        assertEquals(StationState.DRIP_SETTLING, engine.stations[2].state)

        // Advancing further must NOT overflow because lever was released
        repeat(60) { engine.update(SlushWorld.FIXED_STEP) }
        assertFalse(engine.stations[2].state == StationState.CLEANUP_LOCKED)
    }

    // --- F15: Frosty mascot never overlaps Station 4 on 16:9/4:3/3:2 and hats align on widescreen ---

    @Test
    fun frostyMascotOmitsOnNarrowViewportsAndAlignsHatsAcrossAllSpriteAspects() {
        // 16:9 (leftX=0), 4:3 (leftX=0), 3:2 (leftX=0) all have wingSpace = 0 < 68
        val narrow = FrostyMascotLayout.computePlayCounterBounds(
            leftX = 0f,
            texWidth = 98,
            texHeight = 96,
            animTime = 1.0f,
            reducedMotion = false,
        )
        assertNull("Frosty must not draw over Station 4 on 16:9/4:3/3:2 screens", narrow)

        // Widescreen viewports (Pixel 10 leftX=-126, threshold leftX=-68)
        val spriteDims = listOf(78 to 96, 81 to 96, 98 to 96)
        val station4MegaBullseye = HitRect(780f, 150f, 136f, 200f)
        for (leftX in listOf(-126f, -68f)) {
            for ((w, h) in spriteDims) {
                val bounds = FrostyMascotLayout.computePlayCounterBounds(
                    leftX = leftX,
                    texWidth = w,
                    texHeight = h,
                    animTime = 0.5f,
                    reducedMotion = true,
                )
                assertNotNull("Frosty should draw on widescreen leftX=$leftX", bounds)
                bounds!!
                assertTrue(
                    "Frosty $bounds must stay left of Station 0 (${SlushWorld.STATION_START_X})",
                    bounds.right <= SlushWorld.STATION_START_X,
                )
                val overlapsStation4 = bounds.x < station4MegaBullseye.right && bounds.right > station4MegaBullseye.x
                assertFalse("Frosty must never intersect Station 4", overlapsStation4)
                assertEquals(
                    "Hat centerX must match sprite centerX exactly for ${w}x$h",
                    bounds.x + bounds.w * 0.5f,
                    FrostyMascotLayout.hatCenterX(bounds),
                    0.0001f,
                )
            }
        }
    }

    // --- F16: fxSlushSplat never obscures CLEANUP_LOCKED progress bar ---

    @Test
    fun spillSplatSitsCleanlyBelowCleanupProgressBarAndSponge() {
        assertTrue(
            "Splat top (${StationCleanupLayout.SPLAT_TOP}) must not overlap cleanup progress bar (${StationCleanupLayout.PROGRESS_BAR_Y})",
            StationCleanupLayout.SPLAT_TOP <= StationCleanupLayout.PROGRESS_BAR_Y,
        )
        assertTrue(
            "Cleanup progress bar top (${StationCleanupLayout.PROGRESS_BAR_TOP}) must stay below sponge (${StationCleanupLayout.SPONGE_Y})",
            StationCleanupLayout.PROGRESS_BAR_TOP <= StationCleanupLayout.SPONGE_Y,
        )
    }
}
