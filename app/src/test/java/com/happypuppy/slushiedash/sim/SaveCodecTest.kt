package com.happypuppy.slushiedash.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveCodecTest {

    @Test
    fun roundTripPreservesAllProgressAndSettingsFields() {
        val original = PersistedProgress(
            rushBestScores = mapOf(
                RushDifficulty.CASUAL to 14500,
                RushDifficulty.ARCADE to 19200,
                RushDifficulty.DB_PRO to 23100,
            ),
            rushBestTimes = mapOf(
                RushDifficulty.CASUAL to 29.4f,
                RushDifficulty.ARCADE to 36.2f,
            ),
            endlessBestScore = 44500,
            endlessBestCups = 82,
            shiftStars = listOf(3, 3, 2, 3, 2, 1, 3, 2, 1, 0, 0, 0),
            tickets = 640,
            jackpotPool = 380,
            unlockedPrizes = PrizeCatalog.DEFAULT_UNLOCKED_IDS + setOf("cup_neon_stripes", "hat_captain_cap"),
            equippedCupStyle = "cup_neon_stripes",
            equippedCounterTrim = PrizeCatalog.DEFAULT_TRIM_ID,
            equippedFrostyHat = "hat_captain_cap",
            settings = SettingsData(
                soundEnabled = false,
                musicEnabled = true,
                hapticsEnabled = false,
                colorblindEmblems = true,
                reducedMotion = true,
                lastDifficulty = RushDifficulty.DB_PRO,
                swirlInArcade = true,
            ),
        )

        val encoded = SlushSaveCodec.encode(original)
        val decoded = SlushSaveCodec.decode(encoded)

        assertEquals(original.rushBestScores, decoded.rushBestScores)
        assertEquals(original.rushBestTimes[RushDifficulty.CASUAL] ?: 0f, decoded.rushBestTimes[RushDifficulty.CASUAL] ?: 0f, 0.001f)
        assertEquals(original.endlessBestScore, decoded.endlessBestScore)
        assertEquals(original.endlessBestCups, decoded.endlessBestCups)
        assertEquals(original.shiftStars, decoded.shiftStars)
        assertEquals(original.tickets, decoded.tickets)
        assertEquals(original.jackpotPool, decoded.jackpotPool)
        assertEquals(original.unlockedPrizes, decoded.unlockedPrizes)
        assertEquals(original.equippedCupStyle, decoded.equippedCupStyle)
        assertEquals(original.equippedFrostyHat, decoded.equippedFrostyHat)
        assertEquals(original.settings, decoded.settings)
    }

    @Test
    fun emptyAndNullStringsReturnSafeDefaults() {
        val fromNull = SlushSaveCodec.decode(null)
        val fromBlank = SlushSaveCodec.decode("   \n  ")
        assertEquals(PersistedProgress(), fromNull)
        assertEquals(PersistedProgress(), fromBlank)
    }

    @Test
    fun corruptGarbageStringDoesNotThrowAndFallsBackSafely() {
        val decoded = SlushSaveCodec.decode("@@@CORRUPT!!!\n===broken\ntickets=not_a_number\nlast_diff=BOGUS")
        assertEquals(0, decoded.tickets)
        assertEquals(250, decoded.jackpotPool)
        assertEquals(RushDifficulty.ARCADE, decoded.settings.lastDifficulty)
        assertEquals(12, decoded.shiftStars.size)
    }

    @Test
    fun outOfRangeValuesAreClampedSafely() {
        val raw = """
            tickets=-500
            jackpot=9999
            shift_stars=9,-2,3,5
        """.trimIndent()
        val decoded = SlushSaveCodec.decode(raw)
        assertEquals(0, decoded.tickets)
        assertEquals(500, decoded.jackpotPool)
        assertEquals(3, decoded.shiftStars[0])
        assertEquals(0, decoded.shiftStars[1])
        assertEquals(3, decoded.shiftStars[2])
        assertEquals(3, decoded.shiftStars[3])
        assertEquals(12, decoded.shiftStars.size)
    }

    @Test
    fun lockedOrUnknownEquippedItemFallsBackToDefault() {
        val raw = """
            unlocked=cup_classic
            eq_cup=cup_frost_crystal
            eq_trim=nonexistent_trim
            eq_hat=hat_jackpot_crown
        """.trimIndent()
        val decoded = SlushSaveCodec.decode(raw)
        assertEquals(PrizeCatalog.DEFAULT_CUP_ID, decoded.equippedCupStyle)
        assertEquals(PrizeCatalog.DEFAULT_TRIM_ID, decoded.equippedCounterTrim)
        assertEquals(PrizeCatalog.DEFAULT_HAT_ID, decoded.equippedFrostyHat)
    }

    @Test
    fun booleansSupportZeroOneAndTrueFalseTokens() {
        val raw = "sound=0\nmusic=false\nhaptics=1\ncolorblind=true"
        val decoded = SlushSaveCodec.decode(raw)
        assertFalse(decoded.settings.soundEnabled)
        assertFalse(decoded.settings.musicEnabled)
        assertTrue(decoded.settings.hapticsEnabled)
        assertTrue(decoded.settings.colorblindEmblems)
    }

    @Test
    fun proDifficultyUsesCleanDisplayNameWhilePreservingLegacyDbProSaveKey() {
        assertEquals("PRO", RushDifficulty.DB_PRO.displayName)
        assertFalse(RushDifficulty.DB_PRO.displayName.contains("D&B"))

        val legacyRaw = """
            last_diff=DB_PRO
            rush_score_DB_PRO=19850
            rush_time_DB_PRO=33.4
        """.trimIndent()
        val decoded = SlushSaveCodec.decode(legacyRaw)
        assertEquals(RushDifficulty.DB_PRO, decoded.settings.lastDifficulty)
        assertEquals(19850, decoded.rushBestScores[RushDifficulty.DB_PRO])
        assertEquals(33.4f, decoded.rushBestTimes[RushDifficulty.DB_PRO] ?: 0f, 0.001f)
    }
}
