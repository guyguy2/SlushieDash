package com.happypuppy.slushiedash.sim

/**
 * Pure-Kotlin pour physics, drip inertia settling, target/bullseye evaluation,
 * overflow cleanup lockouts, empty-lane drip guard, and Swirl rail transfer.
 */
internal object PourAndSpillSystem {

    fun computeTargetBand(cupSize: CupSize, difficulty: RushDifficulty, isSwirlFirstLayer: Boolean): FloatArray {
        if (isSwirlFirstLayer) {
            // Midpoint band for Double-Layer Swirl bottom flavor
            return floatArrayOf(0.44f, 0.56f, 0.48f, 0.52f)
        }
        val bullseyeCenter = (cupSize.bullseyeMin + cupSize.bullseyeMax) * 0.5f
        val halfW = difficulty.targetZoneWidth * 0.5f
        val targetMax = (bullseyeCenter + halfW).coerceAtMost(0.96f)
        val targetMin = (targetMax - difficulty.targetZoneWidth).coerceAtLeast(0.74f)
        return floatArrayOf(targetMin, targetMax, cupSize.bullseyeMin, cupSize.bullseyeMax)
    }

    fun startPour(slot: StationSlot, events: MutableList<SimEvent>) {
        if (!slot.enabled || slot.splashStunTimer > 0f) return
        if (slot.state == StationState.WAITING) {
            slot.state = StationState.POURING
            slot.underfillPulseTimer = 0f
            events.add(SimEvent.LeverPull(slot.stationIndex))
        }
    }

    fun beginDripSettling(
        slot: StationSlot,
        difficulty: RushDifficulty,
        flowMultiplier: Float,
        events: MutableList<SimEvent>,
    ) {
        if (slot.state != StationState.POURING) return
        val order = slot.order ?: run {
            slot.clearCupAndResetIdle()
            return
        }
        val effectiveRate = order.cupSize.fillRate * flowMultiplier
        val inertia = difficulty.dripInertiaSeconds
        slot.state = StationState.DRIP_SETTLING
        slot.stateTimer = 0f
        slot.stateDuration = inertia
        slot.dripRate = effectiveRate
        slot.dripRemaining = effectiveRate * inertia
        events.add(SimEvent.LeverRelease(slot.stationIndex))
    }

    fun stepStation(
        slot: StationSlot,
        allStations: Array<StationSlot>,
        dt: Float,
        difficulty: RushDifficulty,
        flowMultiplier: Float,
        swirlTargetFinder: (fromStation: Int, preferredFlavor: FlavorId?) -> Int?,
        onCupServed: (slot: StationSlot, perfect: Boolean) -> Unit,
        onOverflow: (slot: StationSlot) -> Unit,
        events: MutableList<SimEvent>,
    ) {
        // Decay timers and smooth lever tilt animation
        if (slot.splashStunTimer > 0f) {
            slot.splashStunTimer = (slot.splashStunTimer - dt).coerceAtLeast(0f)
        }
        if (slot.underfillPulseTimer > 0f) {
            slot.underfillPulseTimer = (slot.underfillPulseTimer - dt).coerceAtLeast(0f)
        }
        val targetPull = if (slot.leverHeld && slot.enabled && slot.splashStunTimer <= 0f) 1f else 0f
        slot.leverVisualPull += (targetPull - slot.leverVisualPull) * (dt * 18f).coerceAtMost(1f)

        if (!slot.enabled) return

        when (slot.state) {
            StationState.IDLE -> {
                if (slot.leverHeld && slot.splashStunTimer <= 0f) {
                    slot.emptyHoldTimer += dt
                    if (slot.emptyHoldTimer >= SlushWorld.EMPTY_DRIP_GRACE) {
                        slot.state = StationState.EMPTY_DRIP_WARN
                        slot.stateTimer = 0f
                        slot.stateDuration = SlushWorld.EMPTY_DRIP_WARN_DURATION
                        slot.emptyHoldTimer = 0f
                        events.add(SimEvent.EmptyDripWarn(slot.stationIndex))
                    }
                } else {
                    slot.emptyHoldTimer = 0f
                }
            }

            StationState.CUP_ENTERING -> {
                slot.stateTimer += dt
                if (slot.stateTimer >= slot.stateDuration) {
                    slot.state = StationState.WAITING
                    slot.stateTimer = 0f
                    slot.stateDuration = 0f
                    if (slot.leverHeld && slot.splashStunTimer <= 0f) {
                        startPour(slot, events)
                    }
                }
            }

            StationState.WAITING -> {
                if (slot.leverHeld && slot.splashStunTimer <= 0f) {
                    startPour(slot, events)
                }
            }

            StationState.POURING -> {
                val order = slot.order ?: run {
                    slot.clearCupAndResetIdle()
                    return
                }
                if (slot.splashStunTimer > 0f) {
                    beginDripSettling(slot, difficulty, flowMultiplier, events)
                    return
                }
                if (!slot.leverHeld) {
                    beginDripSettling(slot, difficulty, flowMultiplier, events)
                    return
                }
                val deltaFill = order.cupSize.fillRate * flowMultiplier * dt
                slot.fillLevel += deltaFill
                if (!slot.enteredTargetZoneNotified && slot.fillLevel >= order.targetMin && slot.fillLevel <= order.targetMax) {
                    slot.enteredTargetZoneNotified = true
                    events.add(SimEvent.EnterTargetZone(slot.stationIndex))
                }
                val isFirstSwirl = order.isSwirl && order.swirlStage == 0
                val overflowLimit = if (isFirstSwirl) 0.56f else 1.00f
                if (slot.fillLevel > overflowLimit) {
                    triggerOverflow(slot, allStations, difficulty, onOverflow, events)
                }
            }

            StationState.DRIP_SETTLING -> {
                val order = slot.order ?: run {
                    slot.clearCupAndResetIdle()
                    return
                }
                if (slot.stateDuration > 0f && slot.dripRemaining > 0f) {
                    val stepFrac = (dt / slot.stateDuration).coerceAtMost(1f - slot.stateTimer / slot.stateDuration).coerceAtLeast(0f)
                    val add = slot.dripRate * slot.stateDuration * stepFrac
                    slot.fillLevel += add
                    slot.dripRemaining = (slot.dripRemaining - add).coerceAtLeast(0f)
                }
                slot.stateTimer += dt
                if (!slot.enteredTargetZoneNotified && slot.fillLevel >= order.targetMin && slot.fillLevel <= order.targetMax) {
                    slot.enteredTargetZoneNotified = true
                    events.add(SimEvent.EnterTargetZone(slot.stationIndex))
                }
                val isFirstSwirl = order.isSwirl && order.swirlStage == 0
                val overflowLimit = if (isFirstSwirl) 0.56f else 1.00f
                if (slot.fillLevel > overflowLimit) {
                    triggerOverflow(slot, allStations, difficulty, onOverflow, events)
                    return
                }
                if (slot.stateTimer >= slot.stateDuration) {
                    resolveSettledPour(slot, allStations, difficulty, swirlTargetFinder, onCupServed, onOverflow, events)
                }
            }

            StationState.SERVED_ANIM -> {
                slot.stateTimer += dt
                if (slot.stateTimer >= slot.stateDuration) {
                    slot.clearCupAndResetIdle()
                }
            }

            StationState.SWIRL_TRANSFER -> {
                slot.stateTimer += dt
                slot.swirlProgress = if (slot.stateDuration > 0f) {
                    (slot.stateTimer / slot.stateDuration).coerceIn(0f, 1f)
                } else {
                    1f
                }
                if (slot.stateTimer >= slot.stateDuration) {
                    completeSwirlTransfer(slot, allStations, difficulty, events)
                }
            }

            StationState.CLEANUP_LOCKED -> {
                slot.stateTimer += dt
                if (slot.stateTimer >= slot.stateDuration) {
                    slot.clearCupAndResetIdle()
                }
            }

            StationState.EMPTY_DRIP_WARN -> {
                slot.stateTimer += dt
                if (slot.stateTimer >= slot.stateDuration) {
                    slot.state = StationState.IDLE
                    slot.stateTimer = 0f
                    slot.stateDuration = 0f
                    slot.emptyHoldTimer = 0f
                }
            }
        }
    }

    private fun resolveSettledPour(
        slot: StationSlot,
        allStations: Array<StationSlot>,
        difficulty: RushDifficulty,
        swirlTargetFinder: (fromStation: Int, preferredFlavor: FlavorId?) -> Int?,
        onCupServed: (slot: StationSlot, perfect: Boolean) -> Unit,
        onOverflow: (slot: StationSlot) -> Unit,
        events: MutableList<SimEvent>,
    ) {
        val order = slot.order ?: run {
            slot.clearCupAndResetIdle()
            return
        }
        val isFirstSwirl = order.isSwirl && order.swirlStage == 0
        val maxAllowed = if (isFirstSwirl) 0.56f else 1.00f
        if (slot.fillLevel > maxAllowed || slot.fillLevel > order.targetMax) {
            // Note: For normal cups between targetMax (0.96) and 1.00, treat > 1.00 as overflow,
            // and 0.96..1.00 as near-rim overflow? Wait: DESIGN_PLAN says:
            // "If settled fillLevel > 1.00f: OVERFLOW spill! ... If settled fillLevel in targetMin..targetMax: SERVED!"
            // Let's keep [targetMax..1.00f] also counted as over-rim spill OR slightly generous? Wait:
            // If targetMax is 0.96 and > 1.00 is overflow, what happens at 0.97? Treating > targetMax as OVERFLOW
            // or clamping targetMax to 0.98..1.00 avoids a dead gap! Let's inspect DESIGN_PLAN:
            // "baseMin 0.80..0.96 ... If settled fillLevel > 1.00f: OVERFLOW spill! ... If settled fillLevel in targetMin..targetMax: SERVED!"
            // Actually if fillLevel is in (targetMax..1.00f], wait: a cup filled above the target line to 0.97-1.00
            // shouldn't be stuck! Either it counts as a rim-full GOOD serve if <= 1.00f, or > targetMax spills.
            // Let's check: "Holding too long pushes slush past the rim, causing a spill/overflow... If settled fillLevel > 1.00f: OVERFLOW spill!"
            // So <= 1.00f and >= targetMin serves cleanly (GOOD if > targetMax, PERFECT if in bullseye)!
            if (slot.fillLevel > maxAllowed) {
                triggerOverflow(slot, allStations, difficulty, onOverflow, events)
                return
            }
        }

        if (slot.fillLevel < order.targetMin) {
            slot.state = StationState.WAITING
            slot.stateTimer = 0f
            slot.stateDuration = 0f
            slot.underfillPulseTimer = SlushWorld.UNDERFILL_PULSE_DURATION
            events.add(SimEvent.Underfill(slot.stationIndex))
            return
        }

        if (isFirstSwirl) {
            val destStation = swirlTargetFinder(slot.stationIndex, order.secondaryFlavor)
            if (destStation != null && destStation != slot.stationIndex) {
                val destSlot = allStations[destStation]
                val nextFlavor = destSlot.flavor
                val finalBand = computeTargetBand(order.cupSize, difficulty, isSwirlFirstLayer = false)
                val stage2Order = order.copy(
                    secondaryFlavor = nextFlavor,
                    swirlStage = 1,
                    targetMin = finalBand[0],
                    targetMax = finalBand[1],
                    bullseyeMin = finalBand[2],
                    bullseyeMax = finalBand[3],
                )
                // Move ownership to destSlot immediately in SWIRL_TRANSFER so no other cup claims destSlot
                destSlot.order = stage2Order
                destSlot.bottomLayerFill = slot.fillLevel
                destSlot.bottomLayerFlavor = order.primaryFlavor
                destSlot.fillLevel = slot.fillLevel
                destSlot.state = StationState.SWIRL_TRANSFER
                destSlot.stateTimer = 0f
                destSlot.stateDuration = SlushWorld.SWIRL_TRANSFER_DURATION
                destSlot.swirlFromStation = slot.stationIndex
                destSlot.swirlToStation = destStation
                destSlot.swirlProgress = 0f
                destSlot.enteredTargetZoneNotified = false

                events.add(SimEvent.SwirlTransfer(slot.stationIndex, destStation))
                slot.clearCupAndResetIdle()
                return
            } else {
                // Fallback if no other enabled station is free right now: complete here as stage 2 target
                val finalBand = computeTargetBand(order.cupSize, difficulty, isSwirlFirstLayer = false)
                slot.bottomLayerFill = slot.fillLevel
                slot.bottomLayerFlavor = order.primaryFlavor
                slot.order = order.copy(
                    swirlStage = 1,
                    targetMin = finalBand[0],
                    targetMax = finalBand[1],
                    bullseyeMin = finalBand[2],
                    bullseyeMax = finalBand[3],
                )
                slot.state = StationState.WAITING
                slot.enteredTargetZoneNotified = false
                return
            }
        }

        // Cup served!
        val isPerfect = slot.fillLevel in order.bullseyeMin..order.bullseyeMax
        slot.state = StationState.SERVED_ANIM
        slot.stateTimer = 0f
        slot.stateDuration = SlushWorld.SERVED_ANIM_DURATION
        slot.lastServedPerfect = isPerfect
        onCupServed(slot, isPerfect)
    }

    private fun completeSwirlTransfer(
        slot: StationSlot,
        allStations: Array<StationSlot>,
        difficulty: RushDifficulty,
        events: MutableList<SimEvent>,
    ) {
        slot.state = StationState.WAITING
        slot.stateTimer = 0f
        slot.stateDuration = 0f
        slot.swirlProgress = 1f
        if (slot.leverHeld && slot.splashStunTimer <= 0f) {
            startPour(slot, events)
        }
    }

    private fun triggerOverflow(
        slot: StationSlot,
        allStations: Array<StationSlot>,
        difficulty: RushDifficulty,
        onOverflow: (slot: StationSlot) -> Unit,
        events: MutableList<SimEvent>,
    ) {
        slot.state = StationState.CLEANUP_LOCKED
        slot.stateTimer = 0f
        slot.stateDuration = difficulty.cleanupLockoutSeconds
        slot.order = null
        slot.fillLevel = 0f
        slot.bottomLayerFill = 0f
        slot.bottomLayerFlavor = null
        slot.dripRemaining = 0f
        slot.underfillPulseTimer = 0f
        slot.enteredTargetZoneNotified = false

        var splashed = false
        if (difficulty.adjacentSplashStunSeconds > 0f) {
            for (delta in intArrayOf(-1, 1)) {
                val neighborIdx = slot.stationIndex + delta
                if (neighborIdx in 0 until SlushWorld.STATION_COUNT) {
                    val neighbor = allStations[neighborIdx]
                    if (neighbor.enabled) {
                        neighbor.splashStunTimer = maxOf(
                            neighbor.splashStunTimer,
                            difficulty.adjacentSplashStunSeconds,
                        )
                        splashed = true
                    }
                }
            }
        }

        onOverflow(slot)
        events.add(SimEvent.OverflowSpill(slot.stationIndex, splashed))
        events.add(SimEvent.SpongeWipe(slot.stationIndex))
    }
}
