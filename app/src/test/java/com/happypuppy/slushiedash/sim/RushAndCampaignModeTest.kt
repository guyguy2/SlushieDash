package com.happypuppy.slushiedash.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RushAndCampaignModeTest {

    private fun advanceFixed(engine: SlushEngine, seconds: Float) {
        val steps = (seconds / SlushWorld.FIXED_STEP).toInt().coerceAtLeast(1)
        repeat(steps) { engine.update(SlushWorld.FIXED_STEP) }
    }

    @Test
    fun rushPresetsHaveConfiguredClocksAndParameters() {
        val engine = SlushEngine(startInReady = true)

        engine.startRush(RushDifficulty.CASUAL)
        assertEquals(55.0f, engine.timeRemaining, 0.001f)
        assertEquals(50, engine.cupQuota)

        engine.startRush(RushDifficulty.ARCADE)
        assertEquals(45.0f, engine.timeRemaining, 0.001f)

        engine.startRush(RushDifficulty.DB_PRO)
        assertEquals(38.0f, engine.timeRemaining, 0.001f)
    }

    @Test
    fun completingFiftyCupsInRushTriggersJackpotWin() {
        val engine = SlushEngine(startInReady = true)
        engine.startRush(RushDifficulty.CASUAL)
        engine.skipCountdownForPlay()

        // Rapidly serve 50 SMALL cups cleanly via deterministic injections
        repeat(50) {
            for (s in engine.stations) s.clearCupAndResetIdle()
            engine.spawnTestOrder(0, CupSize.SMALL)
            engine.setStationHeld(0, true)
            advanceFixed(engine, 0.56f) // ~0.86 fill
            engine.setStationHeld(0, false)
            advanceFixed(engine, 0.05f)
        }

        assertEquals(50, engine.cupsServed)
        assertEquals(GamePhase.JACKPOT_WIN, engine.phase)
    }

    @Test
    fun clockRunningOutTriggersTimeUp() {
        val engine = SlushEngine(startInReady = true)
        engine.startRush(RushDifficulty.DB_PRO)
        engine.skipCountdownForPlay()

        advanceFixed(engine, 39.0f)
        assertEquals(GamePhase.TIME_UP, engine.phase)
    }

    @Test
    fun campaignCatalogHasTwelveShiftsAcrossFourVenues() {
        assertEquals(12, ModeAndShiftCatalog.SHIFTS.size)
        val venues = ModeAndShiftCatalog.SHIFTS.map { it.venue }.distinct()
        assertEquals(4, venues.size)
        assertEquals(listOf(15, 22, 30), ModeAndShiftCatalog.SHIFTS.take(3).map { it.cupQuota })
        assertEquals(50, ModeAndShiftCatalog.SHIFTS.last().cupQuota)
        assertTrue(ModeAndShiftCatalog.SHIFTS[6].swirlChance > 0f)
        assertTrue(ModeAndShiftCatalog.SHIFTS[6].vipChance > 0f)
        assertEquals(1.15f, ModeAndShiftCatalog.SHIFTS[9].flowMultiplier, 0.001f)
    }

    @Test
    fun earlyShiftsDisableInactiveNozzles() {
        val engine = SlushEngine(startInReady = true)
        engine.startShift(0) // Shift 1: 3 nozzles [1, 2, 3]
        assertFalse(engine.stations[0].enabled)
        assertTrue(engine.stations[1].enabled)
        assertTrue(engine.stations[2].enabled)
        assertTrue(engine.stations[3].enabled)
        assertFalse(engine.stations[4].enabled)

        engine.startShift(1) // Shift 2: 4 nozzles [0, 1, 2, 3]
        assertTrue(engine.stations[0].enabled)
        assertFalse(engine.stations[4].enabled)

        engine.startShift(2) // Shift 3: all 5
        assertTrue(engine.stations.all { it.enabled })
    }

    @Test
    fun campaignStarRatingComputationMatchesThresholds() {
        assertEquals(0, ModeAndShiftCatalog.computeStars(10, 15, 0, 10, 5f))
        assertEquals(3, ModeAndShiftCatalog.computeStars(15, 15, 0, 10, 8f))
        assertEquals(2, ModeAndShiftCatalog.computeStars(15, 15, 1, 7, 5f))
        assertEquals(1, ModeAndShiftCatalog.computeStars(15, 15, 4, 2, 1f))
    }

    @Test
    fun completingShiftTransitionsToShiftCompleteAndSavesStars() {
        val engine = SlushEngine(startInReady = true)
        engine.startShift(0) // quota 15
        engine.skipCountdownForPlay()

        repeat(15) {
            for (s in engine.stations) s.clearCupAndResetIdle()
            engine.spawnTestOrder(1, CupSize.SMALL)
            engine.setStationHeld(1, true)
            advanceFixed(engine, 0.56f)
            engine.setStationHeld(1, false)
            advanceFixed(engine, 0.05f)
        }

        assertEquals(GamePhase.SHIFT_COMPLETE, engine.phase)
        assertEquals(3, engine.progress.shiftStars[0])
    }

    @Test
    fun vipGoldenCupAwardsTripleScoreAndTimeBonus() {
        val engine = SlushEngine(startInReady = true)
        engine.startShift(6) // 48s clock
        engine.skipCountdownForPlay()
        for (s in engine.stations) s.clearCupAndResetIdle()

        val timeBefore = engine.timeRemaining
        engine.spawnTestOrder(0, CupSize.MEDIUM, isVip = true)
        engine.setStationHeld(0, true)
        advanceFixed(engine, 0.83f) // 0.83 * 0.95 * 1.06 + 0.05s drip = 0.886 -> PERFECT (125 * 2 * 3 = 750)
        engine.setStationHeld(0, false)
        advanceFixed(engine, 0.10f)

        assertEquals(1, engine.cupsServed)
        assertEquals(750, engine.score)
        assertTrue("Expected VIP +2.5s bonus", engine.timeRemaining > timeBefore + 1.0f)
    }

    @Test
    fun endlessFreezeStartsAtThirtySecondsAndAwardsTimeBonusesCappedAt45() {
        val engine = SlushEngine(startInReady = true)
        engine.startEndless()
        assertEquals(30.0f, engine.timeRemaining, 0.001f)
        engine.skipCountdownForPlay()

        for (s in engine.stations) s.clearCupAndResetIdle()
        engine.spawnTestOrder(0, CupSize.MEDIUM)
        val before = engine.timeRemaining
        engine.setStationHeld(0, true)
        advanceFixed(engine, 0.90f)
        engine.setStationHeld(0, false)
        advanceFixed(engine, 0.06f)

        // +0.85s PERFECT minus ~0.96s elapsed -> roughly before - 0.11s, clearly above before - 0.50s
        assertTrue(engine.timeRemaining > before - 0.40f)
        assertTrue(engine.timeRemaining <= EndlessConfig.MAX_TIME)
    }

    @Test
    fun endlessFreezeRampsFlowSpeedEveryFifteenCups() {
        val engine = SlushEngine(startInReady = true)
        engine.startEndless()
        engine.skipCountdownForPlay()

        repeat(15) {
            for (s in engine.stations) s.clearCupAndResetIdle()
            engine.spawnTestOrder(0, CupSize.SMALL)
            engine.setStationHeld(0, true)
            advanceFixed(engine, 0.56f)
            engine.setStationHeld(0, false)
            advanceFixed(engine, 0.06f)
        }

        assertEquals(15, engine.cupsServed)
        assertTrue("Flow multiplier should increase at 15 cups", engine.flowMultiplier > 1.0f)
    }

    @Test
    fun pauseAndResumeFreezeSimulationTimers() {
        val engine = newPlayingWithOrders()
        val timeAtPause = engine.timeRemaining
        engine.pauseGame()
        assertEquals(GamePhase.PAUSED, engine.phase)

        advanceFixed(engine, 3.0f)
        assertEquals(timeAtPause, engine.timeRemaining, 0.001f)

        engine.resumeGame()
        assertEquals(GamePhase.PLAYING, engine.phase)
    }

    @Test
    fun settingsToggleDuringShiftDoesNotCorruptDifficultyAndReturnToMenuRestoresRushPreset() {
        val engine = SlushEngine(
            initialProgress = PersistedProgress(
                settings = SettingsData(lastDifficulty = RushDifficulty.DB_PRO),
            ),
            startInReady = true,
        )
        assertEquals(RushDifficulty.DB_PRO, engine.difficulty)

        // Shift 1 uses CASUAL preset
        engine.startShift(0)
        assertEquals(RushDifficulty.CASUAL, engine.difficulty)
        engine.skipCountdownForPlay()
        engine.pauseGame()

        // Toggling Settings mid-Shift must NOT overwrite active Shift difficulty with lastDifficulty (DB_PRO)
        engine.updateSettings(engine.progress.settings.copy(soundEnabled = false))
        assertEquals(RushDifficulty.CASUAL, engine.difficulty)
        assertFalse(engine.progress.settings.soundEnabled)

        // Same check for Endless Freeze (ARCADE preset)
        engine.startEndless()
        assertEquals(RushDifficulty.ARCADE, engine.difficulty)
        engine.pauseGame()
        engine.updateSettings(engine.progress.settings.copy(musicEnabled = false))
        assertEquals(RushDifficulty.ARCADE, engine.difficulty)

        // Returning to menu must restore saved Rush difficulty preset
        engine.returnToMenu()
        assertEquals(GamePhase.READY, engine.phase)
        assertEquals(RushDifficulty.DB_PRO, engine.difficulty)
    }

    private fun newPlayingWithOrders(): SlushEngine =
        SlushEngine(startInReady = true).apply {
            startRush(RushDifficulty.ARCADE)
            skipCountdownForPlay()
        }
}
