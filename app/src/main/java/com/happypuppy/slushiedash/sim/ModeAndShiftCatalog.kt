package com.happypuppy.slushiedash.sim

/**
 * Catalog of 50-Cup Rush presets, 12-Shift Campaign across 4 venues, and Endless Freeze pacing.
 */
data class ShiftSpec(
    val index: Int, // 0..11
    val shiftNumber: Int, // 1..12
    val venue: VenueId,
    val title: String,
    val activeStations: List<Int>,
    val cupQuota: Int,
    val clockSeconds: Float,
    val allowedSizes: List<CupSize>,
    val flowMultiplier: Float,
    val difficultyPreset: RushDifficulty,
    val swirlChance: Float,
    val vipChance: Float,
    val minConcurrent: Int,
    val maxConcurrent: Int,
)

object ModeAndShiftCatalog {
    const val RUSH_CUP_QUOTA = 50

    val SHIFTS: List<ShiftSpec> = listOf(
        // Venue 1: Boardwalk Slush Stand (Shifts 1-3)
        ShiftSpec(
            index = 0,
            shiftNumber = 1,
            venue = VenueId.BOARDWALK,
            title = "Morning Pier",
            activeStations = listOf(1, 2, 3),
            cupQuota = 15,
            clockSeconds = 36f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM),
            flowMultiplier = 1.00f,
            difficultyPreset = RushDifficulty.CASUAL,
            swirlChance = 0f,
            vipChance = 0f,
            minConcurrent = 2,
            maxConcurrent = 2,
        ),
        ShiftSpec(
            index = 1,
            shiftNumber = 2,
            venue = VenueId.BOARDWALK,
            title = "Sunlit Boardwalk",
            activeStations = listOf(0, 1, 2, 3),
            cupQuota = 22,
            clockSeconds = 40f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM),
            flowMultiplier = 1.00f,
            difficultyPreset = RushDifficulty.CASUAL,
            swirlChance = 0f,
            vipChance = 0f,
            minConcurrent = 2,
            maxConcurrent = 3,
        ),
        ShiftSpec(
            index = 2,
            shiftNumber = 3,
            venue = VenueId.BOARDWALK,
            title = "Pier Sunset Rush",
            activeStations = listOf(0, 1, 2, 3, 4),
            cupQuota = 30,
            clockSeconds = 45f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM),
            flowMultiplier = 1.00f,
            difficultyPreset = RushDifficulty.ARCADE,
            swirlChance = 0f,
            vipChance = 0.08f,
            minConcurrent = 2,
            maxConcurrent = 3,
        ),

        // Venue 2: Neon Arcade Counter (Shifts 4-6)
        ShiftSpec(
            index = 3,
            shiftNumber = 4,
            venue = VenueId.NEON_ARCADE,
            title = "Token Matinee",
            activeStations = listOf(0, 1, 2, 3, 4),
            cupQuota = 30,
            clockSeconds = 44f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE),
            flowMultiplier = 1.02f,
            difficultyPreset = RushDifficulty.ARCADE,
            swirlChance = 0f,
            vipChance = 0.08f,
            minConcurrent = 2,
            maxConcurrent = 3,
        ),
        ShiftSpec(
            index = 4,
            shiftNumber = 5,
            venue = VenueId.NEON_ARCADE,
            title = "Quarter Blitz",
            activeStations = listOf(0, 1, 2, 3, 4),
            cupQuota = 35,
            clockSeconds = 45f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE),
            flowMultiplier = 1.05f,
            difficultyPreset = RushDifficulty.ARCADE,
            swirlChance = 0f,
            vipChance = 0.10f,
            minConcurrent = 2,
            maxConcurrent = 4,
        ),
        ShiftSpec(
            index = 5,
            shiftNumber = 6,
            venue = VenueId.NEON_ARCADE,
            title = "High Score Fever",
            activeStations = listOf(0, 1, 2, 3, 4),
            cupQuota = 40,
            clockSeconds = 46f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE),
            flowMultiplier = 1.06f,
            difficultyPreset = RushDifficulty.ARCADE,
            swirlChance = 0f,
            vipChance = 0.12f,
            minConcurrent = 3,
            maxConcurrent = 4,
        ),

        // Venue 3: Stadium Concession Blitz (Shifts 7-9)
        ShiftSpec(
            index = 6,
            shiftNumber = 7,
            venue = VenueId.STADIUM_BLITZ,
            title = "Halftime Swirl",
            activeStations = listOf(0, 1, 2, 3, 4),
            cupQuota = 35,
            clockSeconds = 48f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE),
            flowMultiplier = 1.06f,
            difficultyPreset = RushDifficulty.ARCADE,
            swirlChance = 0.22f,
            vipChance = 0.12f,
            minConcurrent = 2,
            maxConcurrent = 3,
        ),
        ShiftSpec(
            index = 7,
            shiftNumber = 8,
            venue = VenueId.STADIUM_BLITZ,
            title = "Seventh Inning",
            activeStations = listOf(0, 1, 2, 3, 4),
            cupQuota = 42,
            clockSeconds = 50f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE),
            flowMultiplier = 1.08f,
            difficultyPreset = RushDifficulty.ARCADE,
            swirlChance = 0.26f,
            vipChance = 0.14f,
            minConcurrent = 2,
            maxConcurrent = 4,
        ),
        ShiftSpec(
            index = 8,
            shiftNumber = 9,
            venue = VenueId.STADIUM_BLITZ,
            title = "Overtime Stand",
            activeStations = listOf(0, 1, 2, 3, 4),
            cupQuota = 45,
            clockSeconds = 52f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE),
            flowMultiplier = 1.10f,
            difficultyPreset = RushDifficulty.ARCADE,
            swirlChance = 0.30f,
            vipChance = 0.16f,
            minConcurrent = 3,
            maxConcurrent = 4,
        ),

        // Venue 4: Glacier Championship Arena (Shifts 10-12)
        ShiftSpec(
            index = 9,
            shiftNumber = 10,
            venue = VenueId.GLACIER_ARENA,
            title = "Frost Surge",
            activeStations = listOf(0, 1, 2, 3, 4),
            cupQuota = 45,
            clockSeconds = 50f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE, CupSize.MEGA),
            flowMultiplier = 1.15f,
            difficultyPreset = RushDifficulty.ARCADE,
            swirlChance = 0.28f,
            vipChance = 0.15f,
            minConcurrent = 3,
            maxConcurrent = 4,
        ),
        ShiftSpec(
            index = 10,
            shiftNumber = 11,
            venue = VenueId.GLACIER_ARENA,
            title = "Semifinal Freeze",
            activeStations = listOf(0, 1, 2, 3, 4),
            cupQuota = 48,
            clockSeconds = 49f,
            allowedSizes = listOf(CupSize.MEDIUM, CupSize.LARGE, CupSize.MEGA),
            flowMultiplier = 1.15f,
            difficultyPreset = RushDifficulty.DB_PRO,
            swirlChance = 0.30f,
            vipChance = 0.16f,
            minConcurrent = 3,
            maxConcurrent = 4,
        ),
        ShiftSpec(
            index = 11,
            shiftNumber = 12,
            venue = VenueId.GLACIER_ARENA,
            title = "Championship Finals",
            activeStations = listOf(0, 1, 2, 3, 4),
            cupQuota = 50,
            clockSeconds = 48f,
            allowedSizes = listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE, CupSize.MEGA),
            flowMultiplier = 1.15f,
            difficultyPreset = RushDifficulty.DB_PRO,
            swirlChance = 0.32f,
            vipChance = 0.18f,
            minConcurrent = 3,
            maxConcurrent = 4,
        ),
    )

    fun shift(index: Int): ShiftSpec = SHIFTS[index.coerceIn(0, SHIFTS.lastIndex)]

    fun computeStars(
        cupsServed: Int,
        cupQuota: Int,
        spillCount: Int,
        perfectCount: Int,
        timeRemaining: Float,
    ): Int {
        if (cupsServed < cupQuota) return 0
        val perfectRatio = if (cupsServed > 0) perfectCount.toFloat() / cupsServed else 0f
        if (spillCount == 0 && (perfectRatio >= 0.55f || timeRemaining >= 7.0f)) {
            return 3
        }
        if (spillCount <= 2 && (perfectRatio >= 0.40f || timeRemaining >= 4.0f)) {
            return 2
        }
        return 1
    }
}

object EndlessConfig {
    const val START_TIME = 30.0f
    const val MAX_TIME = 45.0f
    const val GOOD_TIME_BONUS = 0.55f
    const val PERFECT_TIME_BONUS = 0.85f
    const val VIP_TIME_BONUS = 2.5f
    const val RAMP_EVERY_CUPS = 15
    const val FLOW_STEP_PER_TIER = 0.06f
    const val MAX_FLOW_MULTIPLIER = 1.45f
}
