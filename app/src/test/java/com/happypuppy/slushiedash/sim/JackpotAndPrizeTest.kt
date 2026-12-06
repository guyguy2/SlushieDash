package com.happypuppy.slushiedash.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JackpotAndPrizeTest {

    private fun advanceFixed(engine: SlushEngine, seconds: Float) {
        val steps = (seconds / SlushWorld.FIXED_STEP).toInt().coerceAtLeast(1)
        repeat(steps) { engine.update(SlushWorld.FIXED_STEP) }
    }

    @Test
    fun progressiveJackpotStartsAt250AndClimbsBy10PerMissedRushUpTo500Cap() {
        val engine = SlushEngine(startInReady = true)
        assertEquals(250, engine.progress.jackpotPool)

        repeat(30) { idx ->
            engine.startRush(RushDifficulty.DB_PRO)
            engine.skipCountdownForPlay()
            advanceFixed(engine, 39.0f)
            assertEquals(GamePhase.TIME_UP, engine.phase)
            val expected = (250 + (idx + 1) * 10).coerceAtMost(500)
            assertEquals(expected, engine.progress.jackpotPool)
        }
        assertEquals(500, engine.progress.jackpotPool)
    }

    @Test
    fun winningFiftyCupRushAwardsAccumulatedJackpotAndResetsTo250() {
        val startProgress = PersistedProgress(jackpotPool = 390, tickets = 40)
        val engine = SlushEngine(initialProgress = startProgress, startInReady = true)
        engine.startRush(RushDifficulty.CASUAL)
        engine.skipCountdownForPlay()

        repeat(50) {
            for (s in engine.stations) s.clearCupAndResetIdle()
            engine.spawnTestOrder(0, CupSize.SMALL)
            engine.setStationHeld(0, true)
            advanceFixed(engine, 0.56f)
            engine.setStationHeld(0, false)
            advanceFixed(engine, 0.05f)
        }

        assertEquals(GamePhase.JACKPOT_WIN, engine.phase)
        assertEquals(390, engine.lastSummary?.jackpotAwarded)
        assertEquals(250, engine.progress.jackpotPool)
        assertTrue(engine.progress.tickets >= 40 + 390)
    }

    @Test
    fun missedRushStillPaysConsolationTicketsPerCupServed() {
        val engine = SlushEngine(startInReady = true)
        engine.startRush(RushDifficulty.DB_PRO)
        engine.skipCountdownForPlay()

        // Serve 3 cups then let clock expire
        repeat(3) {
            for (s in engine.stations) s.clearCupAndResetIdle()
            engine.spawnTestOrder(0, CupSize.SMALL)
            engine.setStationHeld(0, true)
            advanceFixed(engine, 0.50f) // 0.50*1.54 + 0.07*1.54 = 0.878
            engine.setStationHeld(0, false)
            advanceFixed(engine, 0.12f) // finish 0.07s DB_PRO drip inertia
        }

        advanceFixed(engine, 39.0f)
        assertEquals(GamePhase.TIME_UP, engine.phase)
        assertEquals(3, engine.cupsServed)
        assertTrue(engine.progress.tickets >= 6)
    }

    @Test
    fun prizeCatalogHasNineItemsAcrossThreeSlotsWithExpectedCosts() {
        assertEquals(9, PrizeCatalog.ITEMS.size)
        assertEquals(3, PrizeCatalog.itemsForSlot(PrizeSlot.CUP_STYLE).size)
        assertEquals(3, PrizeCatalog.itemsForSlot(PrizeSlot.COUNTER_TRIM).size)
        assertEquals(3, PrizeCatalog.itemsForSlot(PrizeSlot.FROSTY_HAT).size)
        assertEquals(150, PrizeCatalog.byId("cup_neon_stripes")?.costTickets)
        assertEquals(350, PrizeCatalog.byId("cup_frost_crystal")?.costTickets)
        assertEquals(200, PrizeCatalog.byId("trim_synthwave_neon")?.costTickets)
        assertEquals(400, PrizeCatalog.byId("trim_glacier_ice")?.costTickets)
        assertEquals(180, PrizeCatalog.byId("hat_captain_cap")?.costTickets)
        assertEquals(500, PrizeCatalog.byId("hat_jackpot_crown")?.costTickets)
    }

    @Test
    fun purchasingPrizeDeductsTicketsUnlocksAndEquips() {
        val engine = SlushEngine(initialProgress = PersistedProgress(tickets = 250), startInReady = true)
        val ok = engine.purchaseOrEquipPrize("cup_neon_stripes")
        assertTrue(ok)
        assertEquals(100, engine.progress.tickets)
        assertTrue("cup_neon_stripes" in engine.progress.unlockedPrizes)
        assertEquals("cup_neon_stripes", engine.progress.equippedCupStyle)

        // Re-equipping classic costs 0 tickets
        assertTrue(engine.purchaseOrEquipPrize(PrizeCatalog.DEFAULT_CUP_ID))
        assertEquals(100, engine.progress.tickets)
        assertEquals(PrizeCatalog.DEFAULT_CUP_ID, engine.progress.equippedCupStyle)
    }

    @Test
    fun purchasingPrizeWithInsufficientTicketsFailsCleanly() {
        val engine = SlushEngine(initialProgress = PersistedProgress(tickets = 100), startInReady = true)
        val ok = engine.purchaseOrEquipPrize("hat_jackpot_crown")
        assertFalse(ok)
        assertEquals(100, engine.progress.tickets)
        assertFalse("hat_jackpot_crown" in engine.progress.unlockedPrizes)
        assertEquals(PrizeCatalog.DEFAULT_HAT_ID, engine.progress.equippedFrostyHat)
    }

    @Test
    fun resetAllProgressPreservesSettingsWhileClearingTicketsAndStars() {
        val initial = PersistedProgress(
            tickets = 500,
            jackpotPool = 420,
            shiftStars = listOf(3, 2, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0),
            settings = SettingsData(colorblindEmblems = true, soundEnabled = false),
        )
        val engine = SlushEngine(initialProgress = initial, startInReady = true)
        val reset = engine.resetAllProgress()
        assertEquals(0, reset.tickets)
        assertEquals(250, reset.jackpotPool)
        assertEquals(0, reset.shiftStars[0])
        assertTrue(reset.settings.colorblindEmblems)
        assertFalse(reset.settings.soundEnabled)
    }
}
