package com.happypuppy.slushiedash.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiLaneAndSwirlTest {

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
    fun simultaneousFiveLanePourAndIndependentRelease() {
        val engine = newPlayingEngine(RushDifficulty.CASUAL)
        clearAllStations(engine)
        for (i in 0 until 5) {
            engine.spawnTestOrder(i, CupSize.MEDIUM)
        }

        // Hold all 5 lanes simultaneously
        for (i in 0 until 5) {
            engine.setStationHeld(i, true)
        }
        assertEquals(5, engine.activePourCount)

        advanceFixed(engine, 0.88f)
        // Release lanes 0, 2, 4 while keeping 1, 3 pouring briefly
        engine.setStationHeld(0, false)
        engine.setStationHeld(2, false)
        engine.setStationHeld(4, false)
        assertEquals(2, engine.activePourCount)

        advanceFixed(engine, 0.05f)
        engine.setStationHeld(1, false)
        engine.setStationHeld(3, false)
        advanceFixed(engine, 0.15f)

        assertEquals(5, engine.cupsServed)
        assertEquals(0, engine.spillCount)
    }

    @Test
    fun emptyLaneGracePreventsPunishingBriefTap() {
        val engine = newPlayingEngine(RushDifficulty.ARCADE)
        clearAllStations(engine)

        engine.setStationHeld(0, true)
        advanceFixed(engine, 0.08f) // < 0.12s grace
        engine.setStationHeld(0, false)
        advanceFixed(engine, 0.05f)

        assertEquals(StationState.IDLE, engine.stations[0].state)
    }

    @Test
    fun emptyLaneHoldPastGraceTriggersDripWarnLockout() {
        val engine = newPlayingEngine(RushDifficulty.ARCADE)
        clearAllStations(engine)

        engine.setStationHeld(3, true)
        advanceFixed(engine, 0.18f) // > 0.12s grace
        engine.setStationHeld(3, false)

        assertEquals(StationState.EMPTY_DRIP_WARN, engine.stations[3].state)
        advanceFixed(engine, 0.50f)
        assertEquals(StationState.IDLE, engine.stations[3].state)
    }

    @Test
    fun swirlStageZeroMidpointTriggersRailTransferToStationB() {
        val engine = newPlayingEngine(RushDifficulty.ARCADE)
        clearAllStations(engine)
        engine.spawnTestOrder(0, CupSize.MEDIUM, secondaryFlavor = FlavorId.GLACIER_BLUE)

        // Stage 0 target is [0.44, 0.56]; MEDIUM fillRate 0.95 -> ~0.50s reaches ~0.475 + 0.0475 drip = ~0.52
        engine.setStationHeld(0, true)
        advanceFixed(engine, 0.48f)
        engine.setStationHeld(0, false)
        advanceFixed(engine, 0.08f)

        assertEquals(StationState.IDLE, engine.stations[0].state)
        assertEquals(StationState.SWIRL_TRANSFER, engine.stations[1].state)
        assertEquals(FlavorId.CRIMSON_BERRY, engine.stations[1].bottomLayerFlavor)
        assertTrue(engine.stations[1].bottomLayerFill in 0.44f..0.56f)

        // Complete 0.22s zip animation
        advanceFixed(engine, 0.25f)
        assertEquals(StationState.WAITING, engine.stations[1].state)
        assertEquals(1, engine.stations[1].order?.swirlStage)
    }

    @Test
    fun swirlStageZeroOverfillCausesSpillCleanup() {
        val engine = newPlayingEngine(RushDifficulty.ARCADE)
        clearAllStations(engine)
        engine.spawnTestOrder(0, CupSize.SMALL, secondaryFlavor = FlavorId.ZESTY_LIME)

        engine.setStationHeld(0, true)
        advanceFixed(engine, 0.45f) // 0.45 * 1.54 = 0.693 > 0.56
        engine.setStationHeld(0, false)

        assertEquals(StationState.CLEANUP_LOCKED, engine.stations[0].state)
        assertEquals(1, engine.spillCount)
    }

    @Test
    fun swirlStageOneCompletionAwardsSwirlBaseScore250() {
        val engine = newPlayingEngine(RushDifficulty.CASUAL)
        clearAllStations(engine)
        engine.spawnTestOrder(0, CupSize.MEDIUM, secondaryFlavor = FlavorId.ZESTY_LIME)

        // Pour stage 0 cleanly
        engine.setStationHeld(0, true)
        advanceFixed(engine, 0.50f)
        engine.setStationHeld(0, false)
        advanceFixed(engine, 0.30f) // finish drip + transfer to station 2

        assertEquals(StationState.WAITING, engine.stations[2].state)
        val startFill = engine.stations[2].fillLevel
        val targetMid = 0.83f // in CASUAL band, outside bullseye 0.86..0.92
        val neededDelta = targetMid - startFill
        val holdTime = neededDelta / CupSize.MEDIUM.fillRate

        engine.setStationHeld(2, true)
        advanceFixed(engine, holdTime)
        engine.setStationHeld(2, false)
        advanceFixed(engine, 0.05f)

        assertEquals(1, engine.cupsServed)
        assertTrue(engine.score >= SlushWorld.SWIRL_BASE_SCORE)
    }

    @Test
    fun orderDirectorRampsConcurrentStationsInLateRush() {
        val director = OrderDirector(SplitMix64(42L))
        assertEquals(2, director.computeDesiredConcurrent(GameMode.RUSH_50, null, 0, 50))
        assertEquals(3, director.computeDesiredConcurrent(GameMode.RUSH_50, null, 20, 50))
        assertEquals(4, director.computeDesiredConcurrent(GameMode.RUSH_50, null, 38, 50))
    }

    @Test
    fun releaseAllStationsClearsAllHeldLevers() {
        val engine = newPlayingEngine(RushDifficulty.ARCADE)
        clearAllStations(engine)
        for (i in 0 until 5) {
            engine.spawnTestOrder(i, CupSize.LARGE)
            engine.setStationHeld(i, true)
        }
        assertEquals(5, engine.activePourCount)
        engine.releaseAllStations()
        assertTrue(engine.stations.none { it.leverHeld })
    }
}
