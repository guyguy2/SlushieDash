package com.happypuppy.slushiedash.sim

/**
 * Pure-Kotlin 60 Hz fixed-timestep Slushie Dash simulation engine.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
class SlushEngine(
    initialProgress: PersistedProgress = PersistedProgress(),
    seed: Long = 0x51A54DA54L,
    startInReady: Boolean = false,
) {
    private val rng = SplitMix64(seed)
    private val director = OrderDirector(rng)
    private val eventQueue = ArrayList<SimEvent>(32)

    var progress: PersistedProgress = initialProgress
        private set

    var phase: GamePhase = if (startInReady) GamePhase.READY else GamePhase.INTRO
        private set

    var mode: GameMode = GameMode.RUSH_50
        private set
    var difficulty: RushDifficulty = initialProgress.settings.lastDifficulty
        private set
    var selectedShiftIndex: Int = 0
        private set

    val stations: Array<StationSlot> = Array(SlushWorld.STATION_COUNT) { StationSlot(it) }

    var timeRemaining: Float = difficulty.clockSeconds
        private set
    var clockInitial: Float = difficulty.clockSeconds
        private set
    var cupsServed: Int = 0
        private set
    var cupQuota: Int = ModeAndShiftCatalog.RUSH_CUP_QUOTA
        private set
    var perfectCount: Int = 0
        private set
    var spillCount: Int = 0
        private set
    var comboCount: Int = 0
        private set
    var peakCombo: Int = 0
        private set
    var score: Int = 0
        private set
    var flowMultiplier: Float = 1.0f
        private set
    var countdownTimer: Float = 0f
        private set
    var lastSummary: RunSummary? = null
        private set

    private var accumulator: Float = 0f
    private var lastCountdownNumber: Int = 4
    private var lastUrgentSecond: Int = 11
    private var lastComboTier: Int = 1

    // Hoisted simulation callbacks (zero per-substep lambda allocations)
    private val swirlTargetFinderCallback: (Int, FlavorId?) -> Int? = { from, pref ->
        director.findSwirlDestination(stations, from, pref)
    }
    private val cupServedCallback: (StationSlot, Boolean) -> Unit = { servedSlot, isPerfect ->
        handleCupServed(servedSlot, isPerfect)
    }
    private val overflowCallback: (StationSlot) -> Unit = { _ ->
        handleOverflow()
    }

    val comboMultiplier: Int
        get() = comboMultiplierFor(comboCount)

    val activePourCount: Int
        get() = stations.count { it.state == StationState.POURING }

    val maxActiveFillRatio: Float
        get() {
            var best = 0f
            for (s in stations) {
                if (s.state == StationState.POURING) {
                    val o = s.order ?: continue
                    val r = (s.fillLevel / o.targetMin.coerceAtLeast(0.01f)).coerceIn(0f, 1.2f)
                    if (r > best) best = r
                }
            }
            return best
        }

    fun finishIntro() {
        if (phase == GamePhase.INTRO) {
            phase = GamePhase.READY
        }
    }

    fun openShiftSelect() {
        phase = GamePhase.SHIFT_SELECT
    }

    fun openPrizeCounter() {
        phase = GamePhase.PRIZE_COUNTER
    }

    fun returnToMenu() {
        releaseAllStations()
        difficulty = progress.settings.lastDifficulty
        phase = GamePhase.READY
    }

    fun selectDifficulty(newDifficulty: RushDifficulty) {
        difficulty = newDifficulty
        progress = progress.copy(settings = progress.settings.copy(lastDifficulty = newDifficulty))
    }

    fun updateSettings(newSettings: SettingsData): PersistedProgress {
        if (phase == GamePhase.READY) {
            difficulty = newSettings.lastDifficulty
        }
        progress = progress.copy(settings = newSettings)
        return progress
    }

    fun resetAllProgress(): PersistedProgress {
        val keepSettings = progress.settings
        progress = PersistedProgress(settings = keepSettings)
        return progress
    }

    fun startRush(rushDifficulty: RushDifficulty = difficulty) {
        mode = GameMode.RUSH_50
        selectDifficulty(rushDifficulty)
        cupQuota = ModeAndShiftCatalog.RUSH_CUP_QUOTA
        clockInitial = rushDifficulty.clockSeconds
        flowMultiplier = 1.0f
        resetRunState(enabledStations = listOf(0, 1, 2, 3, 4))
    }

    fun startShift(shiftIndex: Int) {
        val spec = ModeAndShiftCatalog.shift(shiftIndex)
        mode = GameMode.SHIFT_CAMPAIGN
        selectedShiftIndex = spec.index
        difficulty = spec.difficultyPreset
        cupQuota = spec.cupQuota
        clockInitial = spec.clockSeconds
        flowMultiplier = spec.flowMultiplier
        resetRunState(enabledStations = spec.activeStations)
    }

    fun startEndless() {
        mode = GameMode.ENDLESS_FREEZE
        difficulty = RushDifficulty.ARCADE
        cupQuota = 0
        clockInitial = EndlessConfig.START_TIME
        flowMultiplier = 1.0f
        resetRunState(enabledStations = listOf(0, 1, 2, 3, 4))
    }

    fun restartCurrentRun() {
        when (mode) {
            GameMode.RUSH_50 -> startRush(difficulty)
            GameMode.SHIFT_CAMPAIGN -> startShift(selectedShiftIndex)
            GameMode.ENDLESS_FREEZE -> startEndless()
        }
    }

    private fun resetRunState(enabledStations: List<Int>) {
        accumulator = 0f
        timeRemaining = clockInitial
        cupsServed = 0
        perfectCount = 0
        spillCount = 0
        comboCount = 0
        peakCombo = 0
        score = 0
        countdownTimer = SlushWorld.COUNTDOWN_DURATION
        lastCountdownNumber = 4
        lastUrgentSecond = 11
        lastComboTier = 1
        lastSummary = null
        director.reset()
        eventQueue.clear()

        for (slot in stations) {
            slot.enabled = slot.stationIndex in enabledStations
            slot.leverHeld = false
            slot.leverVisualPull = 0f
            slot.splashStunTimer = 0f
            slot.clearCupAndResetIdle()
        }
        phase = GamePhase.COUNTDOWN
    }

    fun skipCountdownForPlay() {
        if (phase == GamePhase.COUNTDOWN) {
            countdownTimer = 0f
            phase = GamePhase.PLAYING
            eventQueue.add(SimEvent.CountdownGo)
            director.stepSpawning(
                dt = SlushWorld.FIXED_STEP,
                stations = stations,
                mode = mode,
                difficulty = difficulty,
                shiftSpec = if (mode == GameMode.SHIFT_CAMPAIGN) ModeAndShiftCatalog.shift(selectedShiftIndex) else null,
                swirlInArcade = progress.settings.swirlInArcade,
                cupsServed = cupsServed,
                cupQuota = cupQuota,
                events = eventQueue,
            )
        }
    }

    fun pauseGame() {
        if (phase == GamePhase.PLAYING || phase == GamePhase.COUNTDOWN) {
            releaseAllStations()
            phase = GamePhase.PAUSED
        }
    }

    fun resumeGame() {
        if (phase == GamePhase.PAUSED) {
            phase = if (countdownTimer > 0f) GamePhase.COUNTDOWN else GamePhase.PLAYING
        }
    }

    fun setStationHeld(stationIndex: Int, held: Boolean) {
        if (stationIndex !in 0 until SlushWorld.STATION_COUNT) return
        val slot = stations[stationIndex]
        if (slot.leverHeld == held) return
        slot.leverHeld = held
        if (phase == GamePhase.PLAYING && slot.enabled) {
            if (held && slot.state == StationState.WAITING && slot.splashStunTimer <= 0f) {
                PourAndSpillSystem.startPour(slot, eventQueue)
            } else if (!held && slot.state == StationState.POURING) {
                PourAndSpillSystem.beginDripSettling(slot, difficulty, flowMultiplier, eventQueue)
            }
        }
    }

    fun releaseAllStations() {
        for (slot in stations) {
            if (slot.leverHeld) {
                slot.leverHeld = false
                if (phase == GamePhase.PLAYING && slot.state == StationState.POURING) {
                    PourAndSpillSystem.beginDripSettling(slot, difficulty, flowMultiplier, eventQueue)
                }
            }
        }
    }

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, SlushWorld.MAX_DT)
        if (phase != GamePhase.COUNTDOWN && phase != GamePhase.PLAYING) return

        accumulator += dt
        var substeps = 0
        while (accumulator >= SlushWorld.FIXED_STEP && substeps < SlushWorld.MAX_SUBSTEPS) {
            stepFixed(SlushWorld.FIXED_STEP)
            accumulator -= SlushWorld.FIXED_STEP
            substeps++
            if (phase != GamePhase.COUNTDOWN && phase != GamePhase.PLAYING) {
                accumulator = 0f
                break
            }
        }
    }

    private fun stepFixed(dt: Float) {
        if (phase == GamePhase.COUNTDOWN) {
            countdownTimer = (countdownTimer - dt).coerceAtLeast(0f)
            val displayNum = when {
                countdownTimer > 1.6f -> 3
                countdownTimer > 0.8f -> 2
                countdownTimer > 0.05f -> 1
                else -> 0
            }
            if (displayNum in 1..3 && displayNum < lastCountdownNumber) {
                lastCountdownNumber = displayNum
                eventQueue.add(SimEvent.CountdownTick(displayNum))
            }
            if (countdownTimer <= 0f) {
                phase = GamePhase.PLAYING
                eventQueue.add(SimEvent.CountdownGo)
            }
            return
        }

        if (phase != GamePhase.PLAYING) return

        // Countdown clock
        timeRemaining = (timeRemaining - dt).coerceAtLeast(0f)
        if (timeRemaining <= 10.0f && timeRemaining > 0f) {
            val secCeil = kotlin.math.ceil(timeRemaining.toDouble()).toInt().coerceIn(1, 10)
            if (secCeil < lastUrgentSecond) {
                lastUrgentSecond = secCeil
                eventQueue.add(SimEvent.ClockUrgentTick(secCeil))
            }
        }

        val shiftSpec = if (mode == GameMode.SHIFT_CAMPAIGN) ModeAndShiftCatalog.shift(selectedShiftIndex) else null

        // Step all 5 stations
        for (slot in stations) {
            PourAndSpillSystem.stepStation(
                slot = slot,
                allStations = stations,
                dt = dt,
                difficulty = difficulty,
                flowMultiplier = flowMultiplier,
                swirlTargetFinder = swirlTargetFinderCallback,
                onCupServed = cupServedCallback,
                onOverflow = overflowCallback,
                events = eventQueue,
            )
        }

        // Check win condition before timeout if quota met on this step
        if (cupQuota > 0 && cupsServed >= cupQuota) {
            completeSuccessRun()
            return
        }

        if (timeRemaining <= 0f) {
            completeTimeUpRun()
            return
        }

        // Spawn next orders to maintain concurrent occupancy
        director.stepSpawning(
            dt = dt,
            stations = stations,
            mode = mode,
            difficulty = difficulty,
            shiftSpec = shiftSpec,
            swirlInArcade = progress.settings.swirlInArcade,
            cupsServed = cupsServed,
            cupQuota = cupQuota,
            events = eventQueue,
        )
    }

    private fun handleCupServed(slot: StationSlot, isPerfect: Boolean) {
        val order = slot.order ?: return
        cupsServed++
        if (isPerfect) perfectCount++
        comboCount++
        if (comboCount > peakCombo) peakCombo = comboCount

        val mult = comboMultiplierFor(comboCount)
        if (mult > lastComboTier) {
            lastComboTier = mult
            eventQueue.add(SimEvent.ComboTierUp(mult))
        }

        var basePts = if (order.isSwirl) SlushWorld.SWIRL_BASE_SCORE else order.cupSize.baseScore
        if (isPerfect) basePts *= 2
        if (order.isVip) basePts *= SlushWorld.VIP_SCORE_MULTIPLIER
        val totalPoints = basePts * mult
        score += totalPoints
        slot.lastServedPoints = totalPoints

        var timeBonus = 0f
        if (mode == GameMode.ENDLESS_FREEZE) {
            timeBonus = if (isPerfect) EndlessConfig.PERFECT_TIME_BONUS else EndlessConfig.GOOD_TIME_BONUS
            if (order.isVip) timeBonus += EndlessConfig.VIP_TIME_BONUS
            timeRemaining = (timeRemaining + timeBonus).coerceAtMost(EndlessConfig.MAX_TIME)
            val tier = cupsServed / EndlessConfig.RAMP_EVERY_CUPS
            flowMultiplier = (1.0f + tier * EndlessConfig.FLOW_STEP_PER_TIER)
                .coerceAtMost(EndlessConfig.MAX_FLOW_MULTIPLIER)
        } else if (mode == GameMode.SHIFT_CAMPAIGN && order.isVip) {
            timeBonus = SlushWorld.VIP_CLOCK_BONUS
            timeRemaining += timeBonus
        }

        eventQueue.add(
            SimEvent.CupServed(
                station = slot.stationIndex,
                perfect = isPerfect,
                isVip = order.isVip,
                isSwirl = order.isSwirl,
                points = totalPoints,
                combo = comboCount,
                timeBonus = timeBonus,
            ),
        )
    }

    private fun handleOverflow() {
        spillCount++
        comboCount = 0
        lastComboTier = 1
    }

    private fun completeSuccessRun() {
        releaseAllStations()
        when (mode) {
            GameMode.RUSH_50 -> {
                val jackpotAwarded = progress.jackpotPool
                val timeBonusTickets = (timeRemaining * 5f).toInt().coerceAtLeast(0)
                val ticketsEarned = jackpotAwarded + timeBonusTickets + perfectCount
                val newPool = SlushWorld.INITIAL_JACKPOT

                val prevScore = progress.rushBestScores[difficulty] ?: 0
                val clearTime = (clockInitial - timeRemaining).coerceAtLeast(0.01f)
                val prevBestTime = progress.rushBestTimes[difficulty]
                val isNewBest = score > prevScore || prevBestTime == null || clearTime < prevBestTime

                val updatedScores = progress.rushBestScores.toMutableMap().apply {
                    this[difficulty] = maxOf(prevScore, score)
                }
                val updatedTimes = progress.rushBestTimes.toMutableMap().apply {
                    this[difficulty] = if (prevBestTime == null) clearTime else minOf(prevBestTime, clearTime)
                }

                progress = progress.copy(
                    rushBestScores = updatedScores,
                    rushBestTimes = updatedTimes,
                    tickets = progress.tickets + ticketsEarned,
                    jackpotPool = newPool,
                )
                lastSummary = RunSummary(
                    mode = mode,
                    difficulty = difficulty,
                    shiftIndex = selectedShiftIndex,
                    cupsServed = cupsServed,
                    cupQuota = cupQuota,
                    perfectCount = perfectCount,
                    spillCount = spillCount,
                    peakCombo = peakCombo,
                    score = score,
                    timeRemaining = timeRemaining,
                    ticketsEarned = ticketsEarned,
                    jackpotAwarded = jackpotAwarded,
                    jackpotPoolAfter = newPool,
                    starsEarned = 3,
                    isNewBest = isNewBest,
                    outcomePhase = GamePhase.JACKPOT_WIN,
                )
                phase = GamePhase.JACKPOT_WIN
                eventQueue.add(SimEvent.JackpotWin(ticketsEarned, jackpotAwarded))
            }

            GameMode.SHIFT_CAMPAIGN -> {
                val stars = ModeAndShiftCatalog.computeStars(
                    cupsServed = cupsServed,
                    cupQuota = cupQuota,
                    spillCount = spillCount,
                    perfectCount = perfectCount,
                    timeRemaining = timeRemaining,
                )
                val ticketsEarned = cupsServed * 2 + stars * 25 + perfectCount
                val prevStars = progress.shiftStars.getOrElse(selectedShiftIndex) { 0 }
                val isNewBest = stars > prevStars
                val nextStars = progress.shiftStars.toMutableList().apply {
                    while (size < 12) add(0)
                    this[selectedShiftIndex] = maxOf(this[selectedShiftIndex], stars)
                }
                progress = progress.copy(
                    shiftStars = nextStars,
                    tickets = progress.tickets + ticketsEarned,
                )
                lastSummary = RunSummary(
                    mode = mode,
                    difficulty = difficulty,
                    shiftIndex = selectedShiftIndex,
                    cupsServed = cupsServed,
                    cupQuota = cupQuota,
                    perfectCount = perfectCount,
                    spillCount = spillCount,
                    peakCombo = peakCombo,
                    score = score,
                    timeRemaining = timeRemaining,
                    ticketsEarned = ticketsEarned,
                    jackpotAwarded = 0,
                    jackpotPoolAfter = progress.jackpotPool,
                    starsEarned = stars,
                    isNewBest = isNewBest,
                    outcomePhase = GamePhase.SHIFT_COMPLETE,
                )
                phase = GamePhase.SHIFT_COMPLETE
                eventQueue.add(SimEvent.ShiftComplete(selectedShiftIndex + 1, stars, ticketsEarned))
            }

            GameMode.ENDLESS_FREEZE -> completeTimeUpRun()
        }
    }

    private fun completeTimeUpRun() {
        releaseAllStations()
        val ticketsEarned = cupsServed * 2 + perfectCount
        var newJackpotPool = progress.jackpotPool
        var isNewBest = false

        when (mode) {
            GameMode.RUSH_50 -> {
                newJackpotPool = (progress.jackpotPool + SlushWorld.JACKPOT_STEP)
                    .coerceAtMost(SlushWorld.MAX_JACKPOT)
                val prevScore = progress.rushBestScores[difficulty] ?: 0
                if (score > prevScore) isNewBest = true
                val updatedScores = progress.rushBestScores.toMutableMap().apply {
                    this[difficulty] = maxOf(prevScore, score)
                }
                progress = progress.copy(
                    rushBestScores = updatedScores,
                    tickets = progress.tickets + ticketsEarned,
                    jackpotPool = newJackpotPool,
                )
            }
            GameMode.SHIFT_CAMPAIGN -> {
                progress = progress.copy(tickets = progress.tickets + ticketsEarned)
            }
            GameMode.ENDLESS_FREEZE -> {
                if (score > progress.endlessBestScore || cupsServed > progress.endlessBestCups) {
                    isNewBest = true
                }
                progress = progress.copy(
                    endlessBestScore = maxOf(progress.endlessBestScore, score),
                    endlessBestCups = maxOf(progress.endlessBestCups, cupsServed),
                    tickets = progress.tickets + ticketsEarned,
                )
            }
        }

        lastSummary = RunSummary(
            mode = mode,
            difficulty = difficulty,
            shiftIndex = selectedShiftIndex,
            cupsServed = cupsServed,
            cupQuota = cupQuota,
            perfectCount = perfectCount,
            spillCount = spillCount,
            peakCombo = peakCombo,
            score = score,
            timeRemaining = 0f,
            ticketsEarned = ticketsEarned,
            jackpotAwarded = 0,
            jackpotPoolAfter = newJackpotPool,
            starsEarned = 0,
            isNewBest = isNewBest,
            outcomePhase = GamePhase.TIME_UP,
        )
        phase = GamePhase.TIME_UP
        eventQueue.add(SimEvent.TimeUp(ticketsEarned))
    }

    fun purchaseOrEquipPrize(itemId: String): Boolean {
        val item = PrizeCatalog.byId(itemId) ?: return false
        if (itemId in progress.unlockedPrizes) {
            progress = equipPrizeInternal(progress, item)
            return true
        }
        if (progress.tickets < item.costTickets) return false
        val updated = progress.copy(
            tickets = progress.tickets - item.costTickets,
            unlockedPrizes = progress.unlockedPrizes + item.id,
        )
        progress = equipPrizeInternal(updated, item)
        return true
    }

    private fun equipPrizeInternal(p: PersistedProgress, item: PrizeItem): PersistedProgress =
        when (item.slot) {
            PrizeSlot.CUP_STYLE -> p.copy(equippedCupStyle = item.id)
            PrizeSlot.COUNTER_TRIM -> p.copy(equippedCounterTrim = item.id)
            PrizeSlot.FROSTY_HAT -> p.copy(equippedFrostyHat = item.id)
        }

    fun drainEvents(out: MutableList<SimEvent>) {
        if (eventQueue.isEmpty()) return
        out.addAll(eventQueue)
        eventQueue.clear()
    }

    /**
     * Test helper to deterministically inject a specific order onto a station without waiting for PRNG.
     */
    internal fun spawnTestOrder(
        stationIndex: Int,
        cupSize: CupSize = CupSize.MEDIUM,
        isVip: Boolean = false,
        secondaryFlavor: FlavorId? = null,
        skipEnterAnim: Boolean = true,
    ) {
        val slot = stations[stationIndex]
        val band = PourAndSpillSystem.computeTargetBand(
            cupSize = cupSize,
            difficulty = difficulty,
            isSwirlFirstLayer = secondaryFlavor != null,
        )
        slot.enabled = true
        slot.order = OrderSpec(
            id = 9000L + stationIndex,
            cupSize = cupSize,
            primaryFlavor = slot.flavor,
            secondaryFlavor = secondaryFlavor,
            isVip = isVip,
            swirlStage = 0,
            targetMin = band[0],
            targetMax = band[1],
            bullseyeMin = band[2],
            bullseyeMax = band[3],
            customerSpriteIndex = stationIndex % 4,
        )
        slot.fillLevel = 0f
        slot.bottomLayerFill = 0f
        slot.bottomLayerFlavor = null
        slot.dripRemaining = 0f
        slot.underfillPulseTimer = 0f
        slot.enteredTargetZoneNotified = false
        if (skipEnterAnim) {
            slot.state = StationState.WAITING
            slot.stateTimer = 0f
            slot.stateDuration = 0f
        } else {
            slot.state = StationState.CUP_ENTERING
            slot.stateTimer = 0f
            slot.stateDuration = SlushWorld.CUP_ENTER_DURATION
        }
    }

    companion object {
        fun comboMultiplierFor(combo: Int): Int = when {
            combo >= 20 -> 4
            combo >= 10 -> 3
            combo >= 5 -> 2
            else -> 1
        }
    }
}
