package com.happypuppy.slushiedash.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PourPhysicsAndAccuracyTest {

    private fun newPlayingEngine(difficulty: RushDifficulty = RushDifficulty.ARCADE): SlushEngine {
        return SlushEngine(startInReady = true).apply {
            startRush(difficulty)
            skipCountdownForPlay()
        }
    }

    private fun clearAllStations(engine: SlushEngine) {
        for (slot in engine.stations) {
            slot.clearCupAndResetIdle()
        }
    }

    private fun advanceFixed(engine: SlushEngine, seconds: Float) {
        val steps = (seconds / SlushWorld.FIXED_STEP).toInt().coerceAtLeast(1)
        repeat(steps) { engine.update(SlushWorld.FIXED_STEP) }
    }

    @Test
    fun cupSizesHaveExpectedFillRatesAndBaseScores() {
        assertEquals(0.65f, CupSize.SMALL.fillDuration, 0.001f)
        assertEquals(1.54f, CupSize.SMALL.fillRate, 0.001f)
        assertEquals(100, CupSize.SMALL.baseScore)

        assertEquals(1.05f, CupSize.MEDIUM.fillDuration, 0.001f)
        assertEquals(0.95f, CupSize.MEDIUM.fillRate, 0.001f)
        assertEquals(125, CupSize.MEDIUM.baseScore)

        assertEquals(1.45f, CupSize.LARGE.fillDuration, 0.001f)
        assertEquals(0.69f, CupSize.LARGE.fillRate, 0.001f)
        assertEquals(150, CupSize.LARGE.baseScore)

        assertEquals(1.80f, CupSize.MEGA.fillDuration, 0.001f)
        assertEquals(0.555f, CupSize.MEGA.fillRate, 0.001f)
        assertEquals(200, CupSize.MEGA.baseScore)
    }

    @Test
    fun activeHoldOverflowTriggersImmediatelyWithoutWaitingForRelease() {
        val engine = newPlayingEngine(RushDifficulty.ARCADE)
        clearAllStations(engine)
        engine.spawnTestOrder(0, CupSize.SMALL)

        engine.setStationHeld(0, true)
        advanceFixed(engine, 0.75f) // 0.75 * 1.54 = 1.155 > 1.00

        assertEquals(StationState.CLEANUP_LOCKED, engine.stations[0].state)
        assertEquals(1, engine.spillCount)
        assertEquals(0, engine.comboCount)
    }

    @Test
    fun dripInertiaVariesByDifficultyPreset() {
        val casual = newPlayingEngine(RushDifficulty.CASUAL)
        val pro = newPlayingEngine(RushDifficulty.DB_PRO)
        clearAllStations(casual)
        clearAllStations(pro)
        casual.spawnTestOrder(0, CupSize.MEDIUM)
        pro.spawnTestOrder(0, CupSize.MEDIUM)

        casual.setStationHeld(0, true)
        pro.setStationHeld(0, true)
        advanceFixed(casual, 0.80f)
        advanceFixed(pro, 0.80f)

        val casualFillBeforeRelease = casual.stations[0].fillLevel
        val proFillBeforeRelease = pro.stations[0].fillLevel

        casual.setStationHeld(0, false)
        pro.setStationHeld(0, false)
        advanceFixed(casual, 0.15f)
        advanceFixed(pro, 0.15f)

        val casualGain = casual.stations[0].fillLevel - casualFillBeforeRelease
        val proGain = pro.stations[0].fillLevel - proFillBeforeRelease
        assertTrue("DB_PRO drip tail ($proGain) should exceed CASUAL ($casualGain)", proGain > casualGain)
    }

    @Test
    fun underfillLeavesCupWaitingAndAllowsFollowUpTopOff() {
        val engine = newPlayingEngine(RushDifficulty.ARCADE)
        clearAllStations(engine)
        engine.spawnTestOrder(1, CupSize.MEDIUM)

        // Pour ~55% and release
        engine.setStationHeld(1, true)
        advanceFixed(engine, 0.55f)
        engine.setStationHeld(1, false)
        advanceFixed(engine, 0.10f)

        assertEquals(StationState.WAITING, engine.stations[1].state)
        assertTrue(engine.stations[1].underfillPulseTimer > 0f)
        assertEquals(0, engine.cupsServed)

        val events = mutableListOf<SimEvent>()
        engine.drainEvents(events)
        assertTrue(events.any { it is SimEvent.Underfill && it.station == 1 })

        // Top off into target zone
        engine.setStationHeld(1, true)
        advanceFixed(engine, 0.35f)
        engine.setStationHeld(1, false)
        advanceFixed(engine, 0.10f)

        assertEquals(1, engine.cupsServed)
    }

    @Test
    fun bullseyePerfectAwardsDoubleBaseScoreVsGood() {
        val goodEngine = newPlayingEngine(RushDifficulty.CASUAL)
        clearAllStations(goodEngine)
        goodEngine.spawnTestOrder(0, CupSize.MEDIUM) // targetMin ~0.78, bullseye 0.86..0.92
        goodEngine.setStationHeld(0, true)
        advanceFixed(goodEngine, 0.84f) // 0.84 * 0.95 = 0.798 + 0.02*0.95 = 0.817 -> GOOD
        goodEngine.setStationHeld(0, false)
        advanceFixed(goodEngine, 0.05f)
        assertEquals(1, goodEngine.cupsServed)
        assertEquals(0, goodEngine.perfectCount)
        assertEquals(125, goodEngine.score)

        val perfEngine = newPlayingEngine(RushDifficulty.CASUAL)
        clearAllStations(perfEngine)
        perfEngine.spawnTestOrder(0, CupSize.MEDIUM)
        perfEngine.setStationHeld(0, true)
        advanceFixed(perfEngine, 0.92f) // 0.92 * 0.95 = 0.874 + 0.019 = 0.893 -> PERFECT
        perfEngine.setStationHeld(0, false)
        advanceFixed(perfEngine, 0.05f)
        assertEquals(1, perfEngine.cupsServed)
        assertEquals(1, perfEngine.perfectCount)
        assertEquals(250, perfEngine.score)
    }

    @Test
    fun dripInertiaCanPushNearRimCupIntoOverflow() {
        val engine = newPlayingEngine(RushDifficulty.DB_PRO) // 0.07s drip inertia
        clearAllStations(engine)
        engine.spawnTestOrder(2, CupSize.SMALL) // fillRate 1.54 -> 0.07s drip adds ~0.108

        engine.setStationHeld(2, true)
        advanceFixed(engine, 0.61f) // ~0.94 fill while held
        assertEquals(StationState.POURING, engine.stations[2].state)

        engine.setStationHeld(2, false)
        advanceFixed(engine, 0.12f) // drip settles over 1.00

        assertEquals(StationState.CLEANUP_LOCKED, engine.stations[2].state)
        assertEquals(1, engine.spillCount)
    }

    @Test
    fun frostComboScalesAtFiveTenAndTwenty() {
        assertEquals(1, SlushEngine.comboMultiplierFor(0))
        assertEquals(1, SlushEngine.comboMultiplierFor(4))
        assertEquals(2, SlushEngine.comboMultiplierFor(5))
        assertEquals(2, SlushEngine.comboMultiplierFor(9))
        assertEquals(3, SlushEngine.comboMultiplierFor(10))
        assertEquals(3, SlushEngine.comboMultiplierFor(19))
        assertEquals(4, SlushEngine.comboMultiplierFor(20))
        assertEquals(4, SlushEngine.comboMultiplierFor(35))
    }

    @Test
    fun spillResetsComboAndRespectsCleanupLockoutDuration() {
        val engine = newPlayingEngine(RushDifficulty.ARCADE) // 1.60s cleanup
        clearAllStations(engine)
        engine.spawnTestOrder(0, CupSize.SMALL)

        // First serve one clean cup
        engine.setStationHeld(0, true)
        advanceFixed(engine, 0.55f)
        engine.setStationHeld(0, false)
        advanceFixed(engine, 0.30f)
        assertEquals(1, engine.comboCount)

        // Now overflow station 1
        engine.spawnTestOrder(1, CupSize.SMALL)
        engine.setStationHeld(1, true)
        advanceFixed(engine, 0.80f)
        engine.setStationHeld(1, false)

        assertEquals(0, engine.comboCount)
        assertEquals(StationState.CLEANUP_LOCKED, engine.stations[1].state)

        advanceFixed(engine, 1.00f)
        assertEquals(StationState.CLEANUP_LOCKED, engine.stations[1].state)

        advanceFixed(engine, 0.70f)
        assertEquals(StationState.IDLE, engine.stations[1].state)
    }

    @Test
    fun dbProSpillSplashesAdjacentStations() {
        val engine = newPlayingEngine(RushDifficulty.DB_PRO)
        clearAllStations(engine)
        engine.spawnTestOrder(2, CupSize.SMALL)

        engine.setStationHeld(2, true)
        advanceFixed(engine, 0.80f)
        engine.setStationHeld(2, false)

        assertEquals(StationState.CLEANUP_LOCKED, engine.stations[2].state)
        assertTrue(engine.stations[1].splashStunTimer > 0.4f)
        assertTrue(engine.stations[3].splashStunTimer > 0.4f)
        assertEquals(0f, engine.stations[0].splashStunTimer, 0.001f)
    }

    @Test
    fun enterTargetZoneEventFiresOncePerPourIntoZone() {
        val engine = newPlayingEngine(RushDifficulty.CASUAL)
        clearAllStations(engine)
        engine.spawnTestOrder(0, CupSize.MEDIUM)
        val events = mutableListOf<SimEvent>()
        engine.drainEvents(events)

        engine.setStationHeld(0, true)
        advanceFixed(engine, 0.90f)
        engine.drainEvents(events)

        val zoneEvents = events.filterIsInstance<SimEvent.EnterTargetZone>()
        assertEquals(1, zoneEvents.size)
        assertEquals(0, zoneEvents[0].station)
    }
}
