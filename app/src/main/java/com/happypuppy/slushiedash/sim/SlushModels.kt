package com.happypuppy.slushiedash.sim

/**
 * Virtual world layout constants (ExtendViewport 960x540, Y-up) and simulation timing.
 */
object SlushWorld {
    const val WORLD_W = 960f
    const val WORLD_H = 540f
    const val HUD_H = 52f
    const val HUD_BOTTOM = WORLD_H - HUD_H // 488f

    const val STATION_COUNT = 5
    const val STATION_WIDTH = 176f
    const val STATION_GAP = 8f
    const val STATION_STRIDE = STATION_WIDTH + STATION_GAP // 184f
    const val STATION_START_X = 24f // 24..200, 208..384, 392..568, 576..752, 760..936

    // Strict 3-band unobstructed counter vertical separation
    const val TANK_BOTTOM = 356f
    const val TANK_TOP = 478f
    const val CUP_BOTTOM = 146f
    const val CUP_TOP = 344f
    const val HANDLE_BOTTOM = 14f
    const val HANDLE_TOP = 130f

    // Input hit region (below HUD, covers Pull-Handle Pads and Cup Columns)
    const val INPUT_MIN_Y = 8f
    const val INPUT_MAX_Y = 352f

    const val FIXED_STEP = 1f / 60f
    const val MAX_DT = 0.05f
    const val MAX_SUBSTEPS = 4

    const val CUP_ENTER_DURATION = 0.18f
    const val SERVED_ANIM_DURATION = 0.20f
    const val SWIRL_TRANSFER_DURATION = 0.22f
    const val EMPTY_DRIP_GRACE = 0.12f
    const val EMPTY_DRIP_WARN_DURATION = 0.45f
    const val UNDERFILL_PULSE_DURATION = 1.20f
    const val COUNTDOWN_DURATION = 2.40f

    const val INITIAL_JACKPOT = 250
    const val JACKPOT_STEP = 10
    const val MAX_JACKPOT = 500
    const val SWIRL_BASE_SCORE = 250
    const val VIP_SCORE_MULTIPLIER = 3
    const val VIP_CLOCK_BONUS = 2.5f

    fun stationLeft(index: Int): Float = STATION_START_X + index * STATION_STRIDE
    fun stationRight(index: Int): Float = stationLeft(index) + STATION_WIDTH
    fun stationCenterX(index: Int): Float = stationLeft(index) + STATION_WIDTH * 0.5f
}

/**
 * 5 chroma-key safe slush flavors mapped 1:1 to stations 0..4 (zero pink/magenta).
 */
enum class FlavorId(
    val stationIndex: Int,
    val primaryHex: Int,
    val highlightHex: Int,
    val emblemName: String,
    val shortLabel: String,
) {
    CRIMSON_BERRY(0, 0xD91E36, 0xFF4D4D, "Cherry Pair", "CHERRY"),
    GLACIER_BLUE(1, 0x0EA5E9, 0x38BDF8, "Frost Star", "BLUE RAZZ"),
    ZESTY_LIME(2, 0x22C55E, 0x4ADE80, "Leaf", "LIME"),
    TANGERINE_ZING(3, 0xF97316, 0xFB923C, "Citrus Slice", "ORANGE"),
    SUNNY_MANGO(4, 0xEAB308, 0xFACC15, "Sunburst", "MANGO"),
    ;

    companion object {
        fun forStation(index: Int): FlavorId = entries[index.coerceIn(0, entries.size - 1)]
    }
}

enum class CupSize(
    val displayName: String,
    val fillDuration: Float,
    val fillRate: Float,
    val baseMin: Float,
    val baseMax: Float,
    val bullseyeMin: Float,
    val bullseyeMax: Float,
    val baseScore: Int,
) {
    SMALL("SMALL", 0.65f, 1.54f, 0.80f, 0.96f, 0.85f, 0.91f, 100),
    MEDIUM("MEDIUM", 1.05f, 0.95f, 0.82f, 0.96f, 0.86f, 0.92f, 125),
    LARGE("LARGE", 1.45f, 0.69f, 0.84f, 0.96f, 0.875f, 0.925f, 150),
    MEGA("MEGA", 1.80f, 0.555f, 0.85f, 0.96f, 0.88f, 0.93f, 200),
}

enum class RushDifficulty(
    val displayName: String,
    val clockSeconds: Float,
    val targetZoneWidth: Float,
    val dripInertiaSeconds: Float,
    val cleanupLockoutSeconds: Float,
    val adjacentSplashStunSeconds: Float,
) {
    CASUAL("CASUAL", 55.0f, 0.18f, 0.02f, 1.20f, 0f),
    ARCADE("ARCADE", 45.0f, 0.14f, 0.05f, 1.60f, 0f),
    DB_PRO("D&B PRO", 38.0f, 0.11f, 0.07f, 2.00f, 0.60f),
}

enum class GameMode(val displayName: String) {
    RUSH_50("50-CUP RUSH"),
    SHIFT_CAMPAIGN("SHIFT CAMPAIGN"),
    ENDLESS_FREEZE("ENDLESS FREEZE"),
}

enum class VenueId(val displayName: String, val spriteName: String) {
    BOARDWALK("Boardwalk Slush Stand", "bg_boardwalk"),
    NEON_ARCADE("Neon Arcade Counter", "bg_neon_arcade"),
    STADIUM_BLITZ("Stadium Concession Blitz", "bg_stadium_blitz"),
    GLACIER_ARENA("Glacier Championship Arena", "bg_glacier_arena"),
}

enum class StationState {
    IDLE,
    CUP_ENTERING,
    WAITING,
    POURING,
    DRIP_SETTLING,
    SERVED_ANIM,
    SWIRL_TRANSFER,
    CLEANUP_LOCKED,
    EMPTY_DRIP_WARN,
}

enum class GamePhase {
    INTRO,
    READY,
    SHIFT_SELECT,
    PRIZE_COUNTER,
    COUNTDOWN,
    PLAYING,
    PAUSED,
    SHIFT_COMPLETE,
    JACKPOT_WIN,
    TIME_UP,
}

data class OrderSpec(
    val id: Long,
    val cupSize: CupSize,
    val primaryFlavor: FlavorId,
    val secondaryFlavor: FlavorId? = null,
    val isVip: Boolean = false,
    val swirlStage: Int = 0, // 0 = regular or first layer; 1 = second layer after transfer
    val targetMin: Float = cupSize.baseMin,
    val targetMax: Float = cupSize.baseMax,
    val bullseyeMin: Float = cupSize.bullseyeMin,
    val bullseyeMax: Float = cupSize.bullseyeMax,
    val customerSpriteIndex: Int = 0,
) {
    val isSwirl: Boolean get() = secondaryFlavor != null
}

data class StationSlot(
    val stationIndex: Int,
    val flavor: FlavorId = FlavorId.forStation(stationIndex),
    var enabled: Boolean = true,
    var state: StationState = StationState.IDLE,
    var stateTimer: Float = 0f,
    var stateDuration: Float = 0f,
    var order: OrderSpec? = null,
    var fillLevel: Float = 0f,
    var bottomLayerFill: Float = 0f,
    var bottomLayerFlavor: FlavorId? = null,
    var dripRemaining: Float = 0f,
    var dripRate: Float = 0f,
    var emptyHoldTimer: Float = 0f,
    var underfillPulseTimer: Float = 0f,
    var leverHeld: Boolean = false,
    var leverVisualPull: Float = 0f,
    var splashStunTimer: Float = 0f,
    var swirlFromStation: Int = stationIndex,
    var swirlToStation: Int = stationIndex,
    var swirlProgress: Float = 0f,
    var enteredTargetZoneNotified: Boolean = false,
    var lastServedPerfect: Boolean = false,
    var lastServedPoints: Int = 0,
) {
    fun clearCupAndResetIdle() {
        state = StationState.IDLE
        stateTimer = 0f
        stateDuration = 0f
        order = null
        fillLevel = 0f
        bottomLayerFill = 0f
        bottomLayerFlavor = null
        dripRemaining = 0f
        dripRate = 0f
        emptyHoldTimer = 0f
        underfillPulseTimer = 0f
        swirlFromStation = stationIndex
        swirlToStation = stationIndex
        swirlProgress = 0f
        enteredTargetZoneNotified = false
    }
}

sealed interface SimEvent {
    data class LeverPull(val station: Int) : SimEvent
    data class LeverRelease(val station: Int) : SimEvent
    data class CupEnter(val station: Int, val isVip: Boolean, val isSwirl: Boolean) : SimEvent
    data class EnterTargetZone(val station: Int) : SimEvent
    data class Underfill(val station: Int) : SimEvent
    data class EmptyDripWarn(val station: Int) : SimEvent
    data class CupServed(
        val station: Int,
        val perfect: Boolean,
        val isVip: Boolean,
        val isSwirl: Boolean,
        val points: Int,
        val combo: Int,
        val timeBonus: Float,
    ) : SimEvent

    data class ComboTierUp(val multiplier: Int) : SimEvent
    data class SwirlTransfer(val fromStation: Int, val toStation: Int) : SimEvent
    data class OverflowSpill(val station: Int, val splashNeighbors: Boolean) : SimEvent
    data class SpongeWipe(val station: Int) : SimEvent
    data class CountdownTick(val number: Int) : SimEvent
    data object CountdownGo : SimEvent
    data class ClockUrgentTick(val secondsLeft: Int) : SimEvent
    data class ShiftComplete(val shiftNumber: Int, val stars: Int, val ticketsEarned: Int) : SimEvent
    data class JackpotWin(val ticketsEarned: Int, val jackpotAwarded: Int) : SimEvent
    data class TimeUp(val ticketsEarned: Int) : SimEvent
}

data class SettingsData(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val colorblindEmblems: Boolean = false,
    val reducedMotion: Boolean = false,
    val lastDifficulty: RushDifficulty = RushDifficulty.ARCADE,
    val swirlInArcade: Boolean = false,
)

data class PersistedProgress(
    val rushBestScores: Map<RushDifficulty, Int> = emptyMap(),
    val rushBestTimes: Map<RushDifficulty, Float> = emptyMap(),
    val endlessBestScore: Int = 0,
    val endlessBestCups: Int = 0,
    val shiftStars: List<Int> = List(12) { 0 },
    val tickets: Int = 0,
    val jackpotPool: Int = SlushWorld.INITIAL_JACKPOT,
    val unlockedPrizes: Set<String> = PrizeCatalog.DEFAULT_UNLOCKED_IDS,
    val equippedCupStyle: String = PrizeCatalog.DEFAULT_CUP_ID,
    val equippedCounterTrim: String = PrizeCatalog.DEFAULT_TRIM_ID,
    val equippedFrostyHat: String = PrizeCatalog.DEFAULT_HAT_ID,
    val settings: SettingsData = SettingsData(),
)

data class RunSummary(
    val mode: GameMode,
    val difficulty: RushDifficulty,
    val shiftIndex: Int,
    val cupsServed: Int,
    val cupQuota: Int,
    val perfectCount: Int,
    val spillCount: Int,
    val peakCombo: Int,
    val score: Int,
    val timeRemaining: Float,
    val ticketsEarned: Int,
    val jackpotAwarded: Int,
    val jackpotPoolAfter: Int,
    val starsEarned: Int,
    val isNewBest: Boolean,
    val outcomePhase: GamePhase,
)

/**
 * Deterministic 64-bit SplitMix PRNG for reproducible tests and wave generation.
 */
class SplitMix64(seed: Long) {
    private var state: Long = seed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float {
        val bits = (nextLong() ushr 40).toInt()
        return bits / 16777216f
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be > 0" }
        val r = (nextLong() ushr 1) % bound.toLong()
        return r.toInt()
    }
}
