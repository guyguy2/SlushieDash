package com.happypuppy.slushiedash.sim

/**
 * Controls wave pacing, concurrent cup occupancy (2 early -> 3-4 late),
 * Double-Layer Swirl assignments, and VIP Golden Cup spawns.
 */
internal class OrderDirector(private val rng: SplitMix64) {
    private var nextOrderId: Long = 1L
    private var spawnCooldown: Float = 0f

    fun reset() {
        nextOrderId = 1L
        spawnCooldown = 0f
    }

    fun stepSpawning(
        dt: Float,
        stations: Array<StationSlot>,
        mode: GameMode,
        difficulty: RushDifficulty,
        shiftSpec: ShiftSpec?,
        swirlInArcade: Boolean,
        cupsServed: Int,
        cupQuota: Int,
        events: MutableList<SimEvent>,
    ) {
        if (spawnCooldown > 0f) {
            spawnCooldown = (spawnCooldown - dt).coerceAtLeast(0f)
        }

        val activeCount = stations.count { it.enabled && it.order != null }
        val inFlightOrServed = activeCount
        val remainingQuota = if (cupQuota > 0) (cupQuota - cupsServed) else Int.MAX_VALUE
        if (remainingQuota <= inFlightOrServed) return

        val desiredConcurrent = computeDesiredConcurrent(mode, shiftSpec, cupsServed, cupQuota)
            .coerceAtMost(remainingQuota)

        if (activeCount < desiredConcurrent && spawnCooldown <= 0f) {
            val spawned = spawnOneOrder(stations, mode, difficulty, shiftSpec, swirlInArcade, cupsServed, events)
            if (spawned) {
                spawnCooldown = if (activeCount == 0) 0.05f else 0.20f
            }
        }
    }

    fun computeDesiredConcurrent(
        mode: GameMode,
        shiftSpec: ShiftSpec?,
        cupsServed: Int,
        cupQuota: Int,
    ): Int {
        return when (mode) {
            GameMode.RUSH_50 -> when {
                cupsServed >= 35 -> 4
                cupsServed >= 16 -> 3
                else -> 2
            }
            GameMode.SHIFT_CAMPAIGN -> {
                val spec = shiftSpec ?: ModeAndShiftCatalog.shift(0)
                val progress = if (cupQuota > 0) cupsServed.toFloat() / cupQuota else 0f
                when {
                    progress >= 0.65f -> spec.maxConcurrent
                    progress >= 0.30f -> ((spec.minConcurrent + spec.maxConcurrent + 1) / 2).coerceAtMost(spec.maxConcurrent)
                    else -> spec.minConcurrent
                }
            }
            GameMode.ENDLESS_FREEZE -> {
                val tier = cupsServed / EndlessConfig.RAMP_EVERY_CUPS
                (2 + tier).coerceIn(2, 4)
            }
        }
    }

    fun findSwirlDestination(
        stations: Array<StationSlot>,
        fromStation: Int,
        preferredFlavor: FlavorId?,
    ): Int? {
        if (preferredFlavor != null) {
            val prefIdx = preferredFlavor.stationIndex
            val s = stations[prefIdx]
            if (prefIdx != fromStation && s.enabled && s.state == StationState.IDLE) {
                return prefIdx
            }
        }
        val candidates = ArrayList<Int>(SlushWorld.STATION_COUNT)
        for (slot in stations) {
            if (slot.stationIndex != fromStation && slot.enabled && slot.state == StationState.IDLE) {
                candidates.add(slot.stationIndex)
            }
        }
        if (candidates.isEmpty()) return null
        return candidates[rng.nextInt(candidates.size)]
    }

    private fun spawnOneOrder(
        stations: Array<StationSlot>,
        mode: GameMode,
        difficulty: RushDifficulty,
        shiftSpec: ShiftSpec?,
        swirlInArcade: Boolean,
        cupsServed: Int,
        events: MutableList<SimEvent>,
    ): Boolean {
        val idleEnabled = ArrayList<StationSlot>(SlushWorld.STATION_COUNT)
        for (slot in stations) {
            if (slot.enabled && slot.state == StationState.IDLE) {
                idleEnabled.add(slot)
            }
        }
        if (idleEnabled.isEmpty()) return false

        val chosen = idleEnabled[rng.nextInt(idleEnabled.size)]
        val cupSize = pickCupSize(mode, shiftSpec, cupsServed)
        val swirlChance = when (mode) {
            GameMode.SHIFT_CAMPAIGN -> shiftSpec?.swirlChance ?: 0f
            GameMode.RUSH_50 -> if (swirlInArcade) 0.16f else 0f
            GameMode.ENDLESS_FREEZE -> if (cupsServed >= 10) 0.18f else 0f
        }
        val vipChance = when (mode) {
            GameMode.SHIFT_CAMPAIGN -> shiftSpec?.vipChance ?: 0f
            GameMode.RUSH_50 -> 0f
            GameMode.ENDLESS_FREEZE -> 0.14f
        }

        val canSwirl = idleEnabled.size >= 2 && rng.nextFloat() < swirlChance
        val secondaryFlavor = if (canSwirl) {
            val others = idleEnabled.filter { it.stationIndex != chosen.stationIndex }
            if (others.isNotEmpty()) others[rng.nextInt(others.size)].flavor else null
        } else {
            null
        }
        val isSwirl = secondaryFlavor != null
        val isVip = !isSwirl && rng.nextFloat() < vipChance

        val band = PourAndSpillSystem.computeTargetBand(cupSize, difficulty, isSwirlFirstLayer = isSwirl)
        val order = OrderSpec(
            id = nextOrderId++,
            cupSize = cupSize,
            primaryFlavor = chosen.flavor,
            secondaryFlavor = secondaryFlavor,
            isVip = isVip,
            swirlStage = 0,
            targetMin = band[0],
            targetMax = band[1],
            bullseyeMin = band[2],
            bullseyeMax = band[3],
            customerSpriteIndex = rng.nextInt(4),
        )

        chosen.order = order
        chosen.state = StationState.CUP_ENTERING
        chosen.stateTimer = 0f
        chosen.stateDuration = SlushWorld.CUP_ENTER_DURATION
        chosen.fillLevel = 0f
        chosen.bottomLayerFill = 0f
        chosen.bottomLayerFlavor = null
        chosen.dripRemaining = 0f
        chosen.dripRate = 0f
        chosen.emptyHoldTimer = 0f
        chosen.underfillPulseTimer = 0f
        chosen.enteredTargetZoneNotified = false

        events.add(SimEvent.CupEnter(chosen.stationIndex, isVip = isVip, isSwirl = isSwirl))
        return true
    }

    private fun pickCupSize(mode: GameMode, shiftSpec: ShiftSpec?, cupsServed: Int): CupSize {
        val pool = when (mode) {
            GameMode.SHIFT_CAMPAIGN -> shiftSpec?.allowedSizes ?: listOf(CupSize.SMALL, CupSize.MEDIUM)
            GameMode.RUSH_50 -> when {
                cupsServed < 15 -> listOf(CupSize.SMALL, CupSize.MEDIUM)
                cupsServed < 35 -> listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE)
                else -> listOf(CupSize.MEDIUM, CupSize.LARGE, CupSize.MEGA)
            }
            GameMode.ENDLESS_FREEZE -> when {
                cupsServed < 10 -> listOf(CupSize.SMALL, CupSize.MEDIUM)
                cupsServed < 25 -> listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE)
                else -> listOf(CupSize.SMALL, CupSize.MEDIUM, CupSize.LARGE, CupSize.MEGA)
            }
        }
        return pool[rng.nextInt(pool.size)]
    }
}
