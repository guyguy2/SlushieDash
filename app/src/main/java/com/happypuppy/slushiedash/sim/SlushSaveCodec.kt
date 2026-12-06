package com.happypuppy.slushiedash.sim

/**
 * Corruption-safe pure-Kotlin save codec for Slushie Dash progress & settings.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
object SlushSaveCodec {

    fun encode(progress: PersistedProgress): String {
        val sb = StringBuilder(512)
        sb.append("v=1\n")
        sb.append("tickets=").append(progress.tickets.coerceAtLeast(0)).append('\n')
        sb.append("jackpot=").append(progress.jackpotPool.coerceIn(SlushWorld.INITIAL_JACKPOT, SlushWorld.MAX_JACKPOT)).append('\n')
        sb.append("endless_score=").append(progress.endlessBestScore.coerceAtLeast(0)).append('\n')
        sb.append("endless_cups=").append(progress.endlessBestCups.coerceAtLeast(0)).append('\n')

        for (diff in RushDifficulty.entries) {
            val bestScore = (progress.rushBestScores[diff] ?: 0).coerceAtLeast(0)
            sb.append("rush_score_").append(diff.name).append('=').append(bestScore).append('\n')
            val bestTime = progress.rushBestTimes[diff]
            if (bestTime != null && bestTime > 0f && !bestTime.isNaN() && !bestTime.isInfinite()) {
                sb.append("rush_time_").append(diff.name).append('=').append(bestTime).append('\n')
            }
        }

        val starsStr = (0 until 12).joinToString(",") { idx ->
            progress.shiftStars.getOrElse(idx) { 0 }.coerceIn(0, 3).toString()
        }
        sb.append("shift_stars=").append(starsStr).append('\n')

        val unlocked = (progress.unlockedPrizes + PrizeCatalog.DEFAULT_UNLOCKED_IDS)
            .filter { PrizeCatalog.byId(it) != null }
            .sorted()
            .joinToString(",")
        sb.append("unlocked=").append(unlocked).append('\n')
        sb.append("eq_cup=").append(progress.equippedCupStyle).append('\n')
        sb.append("eq_trim=").append(progress.equippedCounterTrim).append('\n')
        sb.append("eq_hat=").append(progress.equippedFrostyHat).append('\n')

        val s = progress.settings
        sb.append("sound=").append(s.soundEnabled).append('\n')
        sb.append("music=").append(s.musicEnabled).append('\n')
        sb.append("haptics=").append(s.hapticsEnabled).append('\n')
        sb.append("colorblind=").append(s.colorblindEmblems).append('\n')
        sb.append("reduced_motion=").append(s.reducedMotion).append('\n')
        sb.append("last_diff=").append(s.lastDifficulty.name).append('\n')
        sb.append("swirl_arcade=").append(s.swirlInArcade).append('\n')
        return sb.toString()
    }

    fun decode(raw: String?): PersistedProgress {
        if (raw.isNullOrBlank()) return PersistedProgress()
        return try {
            val map = HashMap<String, String>(32)
            for (line in raw.lineSequence()) {
                val eq = line.indexOf('=')
                if (eq > 0 && eq < line.length - 1) {
                    val k = line.substring(0, eq).trim()
                    val v = line.substring(eq + 1).trim()
                    if (k.isNotEmpty()) map[k] = v
                }
            }
            if (map.isEmpty()) return PersistedProgress()

            val tickets = (map["tickets"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
            val jackpot = (map["jackpot"]?.toIntOrNull() ?: SlushWorld.INITIAL_JACKPOT)
                .coerceIn(SlushWorld.INITIAL_JACKPOT, SlushWorld.MAX_JACKPOT)
            val endlessScore = (map["endless_score"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
            val endlessCups = (map["endless_cups"]?.toIntOrNull() ?: 0).coerceAtLeast(0)

            val rushScores = HashMap<RushDifficulty, Int>()
            val rushTimes = HashMap<RushDifficulty, Float>()
            for (diff in RushDifficulty.entries) {
                map["rush_score_${diff.name}"]?.toIntOrNull()?.let { sc ->
                    if (sc > 0) rushScores[diff] = sc
                }
                map["rush_time_${diff.name}"]?.toFloatOrNull()?.let { tm ->
                    if (tm > 0f && tm.isFinite()) rushTimes[diff] = tm
                }
            }

            val rawStars = map["shift_stars"]?.split(',') ?: emptyList()
            val shiftStars = List(12) { idx ->
                (rawStars.getOrNull(idx)?.toIntOrNull() ?: 0).coerceIn(0, 3)
            }

            val parsedUnlocked = map["unlocked"]
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { PrizeCatalog.byId(it) != null }
                ?.toSet()
                ?: emptySet()
            val unlocked = parsedUnlocked + PrizeCatalog.DEFAULT_UNLOCKED_IDS

            fun validEquipped(key: String, slot: PrizeSlot, fallback: String): String {
                val candidate = map[key] ?: return fallback
                val item = PrizeCatalog.byId(candidate) ?: return fallback
                return if (item.slot == slot && candidate in unlocked) candidate else fallback
            }

            val eqCup = validEquipped("eq_cup", PrizeSlot.CUP_STYLE, PrizeCatalog.DEFAULT_CUP_ID)
            val eqTrim = validEquipped("eq_trim", PrizeSlot.COUNTER_TRIM, PrizeCatalog.DEFAULT_TRIM_ID)
            val eqHat = validEquipped("eq_hat", PrizeSlot.FROSTY_HAT, PrizeCatalog.DEFAULT_HAT_ID)

            val lastDiff = map["last_diff"]?.let { name ->
                RushDifficulty.entries.firstOrNull { it.name == name }
            } ?: RushDifficulty.ARCADE

            val settings = SettingsData(
                soundEnabled = parseBool(map["sound"], true),
                musicEnabled = parseBool(map["music"], true),
                hapticsEnabled = parseBool(map["haptics"], true),
                colorblindEmblems = parseBool(map["colorblind"], false),
                reducedMotion = parseBool(map["reduced_motion"], false),
                lastDifficulty = lastDiff,
                swirlInArcade = parseBool(map["swirl_arcade"], false),
            )

            PersistedProgress(
                rushBestScores = rushScores,
                rushBestTimes = rushTimes,
                endlessBestScore = endlessScore,
                endlessBestCups = endlessCups,
                shiftStars = shiftStars,
                tickets = tickets,
                jackpotPool = jackpot,
                unlockedPrizes = unlocked,
                equippedCupStyle = eqCup,
                equippedCounterTrim = eqTrim,
                equippedFrostyHat = eqHat,
                settings = settings,
            )
        } catch (_: Exception) {
            PersistedProgress()
        }
    }

    private fun parseBool(value: String?, default: Boolean): Boolean = when (value?.lowercase()) {
        "true", "1" -> true
        "false", "0" -> false
        else -> default
    }
}
