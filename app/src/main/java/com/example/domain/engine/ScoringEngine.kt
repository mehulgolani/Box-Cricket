package com.example.domain.engine

import com.example.domain.model.BallChipKind
import com.example.domain.model.BallDisplay
import com.example.domain.model.BallEvent
import com.example.domain.model.BatterStats
import com.example.domain.model.BowlerStats
import com.example.domain.model.BoxRules
import com.example.domain.model.ComputedInnings
import com.example.domain.model.ComputedMatch
import com.example.domain.model.ExtraType
import com.example.domain.model.ExtrasBreakdown
import com.example.domain.model.FallOfWicket
import com.example.domain.model.InningsSetup
import com.example.domain.model.Match
import com.example.domain.model.MatchStatus
import com.example.domain.model.OverSummary
import com.example.domain.model.Partnership
import com.example.domain.model.Player
import com.example.domain.model.Team
import com.example.domain.model.TossChoice
import com.example.domain.model.TossWinner
import com.example.domain.model.WicketInfo
import com.example.domain.model.WicketType
import kotlin.math.roundToInt

object ScoringEngine {

    fun createMatch(
        id: String,
        teamAName: String,
        teamBName: String,
        teamAPlayerNames: List<String>,
        teamBPlayerNames: List<String>,
        rules: BoxRules,
        tossWinner: TossWinner,
        tossChoice: TossChoice,
        openingStrikerIndex: Int = 0,
        openingNonStrikerIndex: Int = 1,
        openingBowlerIndex: Int = 0
    ): Match {
        val cleanA = teamAName.trim().ifBlank { "Team A" }
        val cleanB = teamBName.trim().ifBlank { "Team B" }

        val playersA = buildPlayerList("a", teamAPlayerNames, rules.playersPerTeam)
        val playersB = buildPlayerList("b", teamBPlayerNames, rules.playersPerTeam)

        val teamA = Team(id = "team_a", name = cleanA, players = playersA)
        val teamB = Team(id = "team_b", name = cleanB, players = playersB)

        val teamABatsFirst = (tossWinner == TossWinner.A && tossChoice == TossChoice.BAT) ||
            (tossWinner == TossWinner.B && tossChoice == TossChoice.BOWL)

        val battingTeam = if (teamABatsFirst) teamA else teamB
        val bowlingTeam = if (teamABatsFirst) teamB else teamA

        val striker = battingTeam.players.getOrElse(openingStrikerIndex) { battingTeam.players.first() }
        val nonStriker = battingTeam.players.getOrElse(openingNonStrikerIndex) {
            battingTeam.players.firstOrNull { it.id != striker.id } ?: striker
        }
        val bowler = bowlingTeam.players.getOrElse(openingBowlerIndex) { bowlingTeam.players.first() }

        val firstInnings = InningsSetup(
            inningsIndex = 0,
            battingTeamId = battingTeam.id,
            bowlingTeamId = bowlingTeam.id,
            openingStrikerId = striker.id,
            openingNonStrikerId = if (nonStriker.id == striker.id) "" else nonStriker.id,
            openingBowlerId = bowler.id,
            activeBowlerId = bowler.id
        )

        return Match(
            id = id,
            teamA = teamA,
            teamB = teamB,
            rules = rules,
            tossWinner = tossWinner,
            tossChoice = tossChoice,
            status = MatchStatus.IN_PROGRESS,
            currentInningsIndex = 0,
            inningsSetups = listOf(firstInnings)
        )
    }

    private fun buildPlayerList(prefix: String, names: List<String>, count: Int): List<Player> {
        val targetCount = count.coerceIn(2, 15)
        return (0 until targetCount).map { idx ->
            val raw = names.getOrNull(idx)?.trim().orEmpty()
            val finalName = raw.ifBlank { "P${idx + 1}" }
            Player(id = "${prefix}_p${idx + 1}", name = finalName)
        }
    }

    fun compute(match: Match): ComputedMatch {
        val computedInnings = mutableListOf<ComputedInnings>()
        for (setup in match.inningsSetups) {
            val prevInnings = computedInnings.getOrNull(setup.inningsIndex - 1)
            val target = if (setup.inningsIndex % 2 == 1 && prevInnings != null) {
                prevInnings.totalRuns + 1
            } else {
                null
            }
            val inningsBalls = match.balls
                .filter { it.inningsIndex == setup.inningsIndex }
                .sortedBy { it.seq }
            computedInnings.add(
                computeInnings(
                    match = match,
                    setup = setup,
                    balls = inningsBalls,
                    target = target
                )
            )
        }

        val currentInnings = computedInnings.getOrElse(match.currentInningsIndex) {
            computedInnings.first()
        }

        val (resultText, isTied) = computeMatchResult(match, computedInnings)

        val allBatters = computedInnings.flatMap { it.batterStats }
        val topBatter = allBatters
            .filter { it.ballsFaced > 0 || it.runs > 0 }
            .maxWithOrNull(compareBy<BatterStats> { it.runs }.thenBy { it.strikeRate })

        val allBowlers = computedInnings.flatMap { it.bowlerStats }
        val bestBowler = allBowlers
            .filter { it.legalBalls > 0 || it.wickets > 0 }
            .maxWithOrNull(compareBy<BowlerStats> { it.wickets }.thenBy { -it.runsConceded })

        return ComputedMatch(
            match = match,
            inningsList = computedInnings,
            currentInnings = currentInnings,
            resultText = resultText,
            isTied = isTied,
            topBatter = topBatter,
            bestBowler = bestBowler
        )
    }

    private fun computeMatchResult(
        match: Match,
        inningsList: List<ComputedInnings>
    ): Pair<String?, Boolean> {
        if (match.status != MatchStatus.COMPLETED && inningsList.size < 2) {
            return null to false
        }
        // Check latest pair of innings (supports Super Over pair at indices 2 & 3!)
        val pairStart = if (inningsList.size >= 4) 2 else 0
        val first = inningsList.getOrNull(pairStart) ?: return null to false
        val second = inningsList.getOrNull(pairStart + 1) ?: return null to false
        if (!second.isCompleted && match.status != MatchStatus.COMPLETED) {
            return null to false
        }

        val prefix = if (pairStart >= 2) "Super Over: " else ""
        return when {
            second.totalRuns > first.totalRuns -> {
                val effectiveSquadSize = maxOf(second.battingTeam.players.size, match.rules.playersPerTeam)
                val maxWickets = if (second.setup.superOver) 2 else {
                    if (match.rules.lastManBats) effectiveSquadSize else (effectiveSquadSize - 1).coerceAtLeast(1)
                }
                val wicketsLeft = (maxWickets - second.wickets).coerceAtLeast(1)
                "${prefix}${second.battingTeam.name} won by $wicketsLeft wicket${if (wicketsLeft == 1) "" else "s"}" to false
            }
            first.totalRuns > second.totalRuns -> {
                val margin = first.totalRuns - second.totalRuns
                "${prefix}${first.battingTeam.name} won by $margin run${if (margin == 1) "" else "s"}" to false
            }
            else -> {
                "${prefix}Match Tied!" to true
            }
        }
    }

    fun computeInnings(
        match: Match,
        setup: InningsSetup,
        balls: List<BallEvent>,
        target: Int?
    ): ComputedInnings {
        val battingTeam = if (setup.battingTeamId == match.teamA.id) match.teamA else match.teamB
        val bowlingTeam = if (setup.bowlingTeamId == match.teamA.id) match.teamA else match.teamB
        val rules = match.rules
        val maxOvers = setup.oversLimit ?: rules.oversPerInnings
        val maxLegalBalls = maxOvers * 6
        val effectiveSquadSize = maxOf(battingTeam.players.size, rules.playersPerTeam)
        val maxWickets = if (setup.superOver) {
            2.coerceAtMost(effectiveSquadSize)
        } else {
            if (rules.lastManBats) effectiveSquadSize else (effectiveSquadSize - 1).coerceAtLeast(1)
        }

        var strikerId = setup.openingStrikerId
        var nonStrikerId = setup.openingNonStrikerId
        var currentBowlerId = setup.openingBowlerId
        var lastCompletedOverBowlerId: String? = null

        var totalRuns = 0
        var wickets = 0
        var legalBalls = 0
        var wides = 0
        var noBalls = 0
        var byes = 0
        var legByes = 0
        var overthrows = 0
        var isFreeHitActive = false

        val batterMutable = battingTeam.players.associate { p ->
            p.id to MutableBatterStat(p.id, p.name)
        }
        val bowlerMutable = bowlingTeam.players.associate { p ->
            p.id to MutableBowlerStat(p.id, p.name)
        }
        val retiredOrder = mutableListOf<String>()
        val seenBatters = linkedSetOf<String>()
        if (strikerId.isNotBlank()) seenBatters.add(strikerId)
        if (nonStrikerId.isNotBlank()) seenBatters.add(nonStrikerId)

        val fallOfWickets = mutableListOf<FallOfWicket>()
        val partnerships = mutableListOf<MutablePartnership>()
        var currentPartnership = MutablePartnership(
            b1Name = batterMutable[strikerId]?.name ?: "",
            b2Name = batterMutable[nonStrikerId]?.name ?: "Solo",
            runs = 0,
            balls = 0
        )

        val oversMap = linkedMapOf<Int, MutableOver>()
        var currentOverIndex = 0
        var legalInCurrentOver = 0
        var needsNextBowler = false

        for (event in balls) {
            if (event.manualSwapBefore && nonStrikerId.isNotBlank()) {
                val tmp = strikerId
                strikerId = nonStrikerId
                nonStrikerId = tmp
            }

            if (event.extraType == ExtraType.OVERTHROW) {
                val runs = event.extraRuns
                totalRuns += runs
                overthrows += runs
                currentPartnership.runs += runs

                if (runs % 2 == 1 && nonStrikerId.isNotBlank()) {
                    val tmp = strikerId
                    strikerId = nonStrikerId
                    nonStrikerId = tmp
                }

                val targetBucket = if (oversMap.isNotEmpty()) {
                    oversMap.values.last()
                } else {
                    oversMap.getOrPut(currentOverIndex) {
                        MutableOver(
                            overNumber = currentOverIndex + 1,
                            bowlerId = currentBowlerId,
                            bowlerName = bowlerMutable[currentBowlerId]?.name ?: "Bowler"
                        )
                    }
                }
                targetBucket.runsInOver += runs
                targetBucket.cumulativeScore = totalRuns
                targetBucket.cumulativeWickets = wickets
                if (targetBucket.balls.isNotEmpty()) {
                    val prev = targetBucket.balls.removeAt(targetBucket.balls.lastIndex)
                    targetBucket.balls.add(prev.copy(label = "${prev.label}+OT$runs"))
                } else {
                    targetBucket.balls.add(formatBallChip(event, false))
                }
                continue
            }

            if (event.bowlerId.isNotBlank()) {
                currentBowlerId = event.bowlerId
                needsNextBowler = false
            }

            if (strikerId.isNotBlank()) seenBatters.add(strikerId)
            if (nonStrikerId.isNotBlank()) seenBatters.add(nonStrikerId)

            val activeOverIdx = currentOverIndex
            val overBucket = oversMap.getOrPut(activeOverIdx) {
                MutableOver(
                    overNumber = currentOverIndex + 1,
                    bowlerId = currentBowlerId,
                    bowlerName = bowlerMutable[currentBowlerId]?.name ?: "Bowler"
                )
            }
            overBucket.bowlerId = currentBowlerId
            overBucket.bowlerName = bowlerMutable[currentBowlerId]?.name ?: "Bowler"
            batterMutable[strikerId]?.name?.takeIf { it.isNotBlank() }?.let { overBucket.batterNames.add(it) }

            // Total runs
            val ballTotal = event.totalRuns
            totalRuns += ballTotal
            overBucket.runsInOver += ballTotal

            // Extras accounting
            when (event.extraType) {
                ExtraType.WIDE -> wides += event.extraRuns
                ExtraType.NOBALL -> noBalls += event.extraRuns
                ExtraType.BYE -> byes += event.extraRuns
                ExtraType.LEGBYE -> legByes += event.extraRuns
                ExtraType.OVERTHROW -> overthrows += event.extraRuns
                ExtraType.NONE -> {}
            }

            // Batter stats
            val strikerStat = batterMutable[strikerId]
            if (strikerStat != null) {
                if (event.extraType != ExtraType.WIDE) {
                    strikerStat.ballsFaced += 1
                }
                strikerStat.runs += event.runsBat
                if (event.runsBat == 4) strikerStat.fours += 1
                if (event.runsBat == 6) strikerStat.sixes += 1
            }

            // Bowler stats
            val bowlerStat = bowlerMutable[currentBowlerId]
            if (bowlerStat != null) {
                if (event.legal) bowlerStat.legalBalls += 1
                val bowlerRuns = when (event.extraType) {
                    ExtraType.BYE, ExtraType.LEGBYE, ExtraType.OVERTHROW -> 0
                    ExtraType.NONE, ExtraType.WIDE, ExtraType.NOBALL -> event.runsBat + event.extraRuns
                }
                bowlerStat.runsConceded += bowlerRuns
                if (event.extraType == ExtraType.WIDE) bowlerStat.wides += 1
                if (event.extraType == ExtraType.NOBALL) bowlerStat.noBalls += 1
            }

            // Partnership tracking
            currentPartnership.runs += ballTotal
            if (event.extraType != ExtraType.WIDE) {
                currentPartnership.balls += 1
            }

            // Legal ball count
            if (event.legal) {
                legalBalls += 1
                legalInCurrentOver += 1
            }

            // Wicket processing
            val wicket = event.wicket
            var wicketCounted = false
            if (wicket != null) {
                val outId = wicket.playerOutId.ifBlank { strikerId }
                val outBatter = batterMutable[outId]
                val bowlerName = bowlerMutable[currentBowlerId]?.name ?: ""
                val fielderName = wicket.fielderId?.let { batterMutable[it]?.name ?: bowlingTeam.players.firstOrNull { f -> f.id == it }?.name }

                val dismissalText = formatDismissal(wicket.type, bowlerName, fielderName)
                val isRetireReturn = wicket.type == WicketType.RETIRED && rules.retireAndReturn

                if (isRetireReturn) {
                    if (outBatter != null) {
                        outBatter.isRetired = true
                        outBatter.dismissalText = "retired"
                    }
                    if (!retiredOrder.contains(outId)) retiredOrder.add(outId)
                } else {
                    wickets += 1
                    wicketCounted = true
                    overBucket.wicketsInOver += 1
                    if (outBatter != null) {
                        outBatter.isOut = true
                        outBatter.isRetired = false
                        outBatter.dismissalText = dismissalText
                    }
                    retiredOrder.remove(outId)
                    if (wicket.type != WicketType.RUN_OUT && wicket.type != WicketType.RETIRED && bowlerStat != null) {
                        bowlerStat.wickets += 1
                    }
                    val oversAtFall = "${legalBalls / 6}.${legalBalls % 6}"
                    fallOfWickets.add(
                        FallOfWicket(
                            wicketNumber = wickets,
                            scoreAtFall = totalRuns,
                            overDisplay = oversAtFall,
                            batterId = outId,
                            batterName = outBatter?.name ?: "",
                            dismissalText = dismissalText
                        )
                    )
                }

                // Close current partnership
                partnerships.add(currentPartnership)

                // Strike rotation from runs completed BEFORE wicket placement if run out
                val runOutSwaps = wicket.type == WicketType.RUN_OUT && (wicket.runsCompleted % 2 == 1)
                if (runOutSwaps && nonStrikerId.isNotBlank()) {
                    val tmp = strikerId
                    strikerId = nonStrikerId
                    nonStrikerId = tmp
                }

                // Replace out batter with nextBatterId
                val survivorId = if (outId == strikerId) nonStrikerId else strikerId
                val nextId = event.nextBatterId?.takeIf { it.isNotBlank() }
                if (nextId != null) {
                    seenBatters.add(nextId)
                    batterMutable[nextId]?.isRetired = false
                    batterMutable[nextId]?.dismissalText = "not out"
                    retiredOrder.remove(nextId)
                    if (outId == strikerId) {
                        strikerId = nextId
                    } else {
                        nonStrikerId = nextId
                    }
                } else {
                    // Last man bats solo
                    strikerId = survivorId
                    nonStrikerId = ""
                }

                currentPartnership = MutablePartnership(
                    b1Name = batterMutable[strikerId]?.name ?: "",
                    b2Name = if (nonStrikerId.isNotBlank()) batterMutable[nonStrikerId]?.name ?: "" else "Solo",
                    runs = 0,
                    balls = 0
                )
            } else {
                // Normal strike rotation on odd runs run by batters
                val runningRuns = when (event.extraType) {
                    ExtraType.NONE -> event.runsBat
                    ExtraType.BYE, ExtraType.LEGBYE, ExtraType.OVERTHROW -> event.extraRuns
                    ExtraType.WIDE -> (event.extraRuns - rules.wideRuns).coerceAtLeast(0)
                    ExtraType.NOBALL -> event.runsBat + (event.extraRuns - rules.noBallRuns).coerceAtLeast(0)
                }
                if (runningRuns % 2 == 1 && nonStrikerId.isNotBlank()) {
                    val tmp = strikerId
                    strikerId = nonStrikerId
                    nonStrikerId = tmp
                }
            }

            // Free hit state for NEXT delivery
            isFreeHitActive = when {
                event.extraType == ExtraType.NOBALL && rules.noBallFreeHit -> true
                event.legal -> false
                else -> isFreeHitActive // wides preserve free hit!
            }

            // Chip display
            overBucket.balls.add(formatBallChip(event, wicketCounted))
            overBucket.cumulativeScore = totalRuns
            overBucket.cumulativeWickets = wickets

            // End of over check (6 legal balls)
            if (legalInCurrentOver >= 6) {
                lastCompletedOverBowlerId = currentBowlerId
                currentOverIndex += 1
                legalInCurrentOver = 0
                if (nonStrikerId.isNotBlank()) {
                    val tmp = strikerId
                    strikerId = nonStrikerId
                    nonStrikerId = tmp
                }
                needsNextBowler = true
            }
        }

        // Apply activeBowlerId override if user already picked the next bowler in setup for the new over
        if (needsNextBowler && setup.activeBowlerId != lastCompletedOverBowlerId && setup.activeBowlerId.isNotBlank()) {
            currentBowlerId = setup.activeBowlerId
            needsNextBowler = false
        }

        // Apply pending manual swap if no ball bowled yet since swap
        if (setup.pendingManualSwap && nonStrikerId.isNotBlank()) {
            val tmp = strikerId
            strikerId = nonStrikerId
            nonStrikerId = tmp
        }

        val targetReached = target != null && totalRuns >= target
        val allOut = wickets >= maxWickets || strikerId.isBlank()
        val oversFinished = legalBalls >= maxLegalBalls
        val isCompleted = targetReached || allOut || oversFinished
        if (isCompleted) {
            needsNextBowler = false
        }

        val completionReason = when {
            targetReached -> "Target chased"
            allOut -> "All out"
            oversFinished -> "Overs completed"
            else -> null
        }

        // Add ongoing partnership if it has any balls/runs or hasn't been added
        if (currentPartnership.runs > 0 || currentPartnership.balls > 0 || partnerships.isEmpty()) {
            partnerships.add(currentPartnership)
        }

        val oversDisplay = "${legalBalls / 6}.${legalBalls % 6}"
        val crr = if (legalBalls > 0) (totalRuns * 6.0) / legalBalls else 0.0
        val projected = if (legalBalls > 0) (crr * maxOvers).roundToInt() else 0

        val runsNeeded = target?.let { (it - totalRuns).coerceAtLeast(0) }
        val ballsRemaining = target?.let { (maxLegalBalls - legalBalls).coerceAtLeast(0) }
        val rrr = if (runsNeeded != null && ballsRemaining != null && ballsRemaining > 0) {
            (runsNeeded * 6.0) / ballsRemaining
        } else {
            null
        }

        // Available batters: unbatted players + retired players (if retireAndReturn), excluding out & currently on crease
        val availableBatters = battingTeam.players.filter { p ->
            val stat = batterMutable[p.id]
            val onCrease = p.id == strikerId || p.id == nonStrikerId
            val retiredAvailable = stat?.isRetired == true && rules.retireAndReturn
            !onCrease && stat?.isOut != true && (!seenBatters.contains(p.id) || retiredAvailable)
        }

        // Available bowlers: exclude lastCompletedOverBowlerId and bowlers who hit maxOversPerBowler
        val effectiveMaxBowlerOvers = if (setup.superOver) 1 else rules.maxOversPerBowler
        val availableBowlers = bowlingTeam.players.filter { p ->
            val bStat = bowlerMutable[p.id]
            val oversBowled = (bStat?.legalBalls ?: 0) / 6
            val underMax = effectiveMaxBowlerOvers <= 0 || oversBowled < effectiveMaxBowlerOvers
            val notConsecutive = p.id != lastCompletedOverBowlerId
            underMax && notConsecutive
        }

        // Order batters by appearance order first, then remaining bench
        val orderedBatters = (seenBatters.toList() + battingTeam.players.map { it.id }.filter { !seenBatters.contains(it) })
            .distinct()
            .mapNotNull { id ->
                val st = batterMutable[id] ?: return@mapNotNull null
                val onCrease = id == strikerId || id == nonStrikerId
                if (!seenBatters.contains(id) && !onCrease) return@mapNotNull null
                BatterStats(
                    playerId = st.id,
                    name = st.name,
                    runs = st.runs,
                    ballsFaced = st.ballsFaced,
                    fours = st.fours,
                    sixes = st.sixes,
                    isOut = st.isOut,
                    isRetired = st.isRetired,
                    isOnCrease = onCrease,
                    isStriker = id == strikerId,
                    dismissalText = if (onCrease && !st.isOut) "not out" else st.dismissalText
                )
            }

        val orderedBowlers = bowlerMutable.values
            .filter { it.legalBalls > 0 || it.runsConceded > 0 || it.wickets > 0 || it.id == currentBowlerId }
            .map {
                BowlerStats(
                    playerId = it.id,
                    name = it.name,
                    legalBalls = it.legalBalls,
                    runsConceded = it.runsConceded,
                    wickets = it.wickets,
                    wides = it.wides,
                    noBalls = it.noBalls
                )
            }

        val overSummaries = oversMap.values.map {
            OverSummary(
                overNumber = it.overNumber,
                bowlerId = it.bowlerId,
                bowlerName = it.bowlerName,
                battersSummary = it.batterNames.joinToString(" & "),
                balls = it.balls.toList(),
                runsInOver = it.runsInOver,
                wicketsInOver = it.wicketsInOver,
                cumulativeScore = it.cumulativeScore,
                cumulativeWickets = it.cumulativeWickets
            )
        }

        val currentOverBalls = if (needsNextBowler || isCompleted) {
            emptyList()
        } else {
            oversMap[currentOverIndex]?.balls?.toList() ?: emptyList()
        }

        return ComputedInnings(
            setup = setup,
            battingTeam = battingTeam,
            bowlingTeam = bowlingTeam,
            totalRuns = totalRuns,
            wickets = wickets,
            legalBalls = legalBalls,
            maxOvers = maxOvers,
            oversDisplay = oversDisplay,
            currentRunRate = crr,
            projectedScore = projected,
            target = target,
            runsNeeded = runsNeeded,
            ballsRemaining = ballsRemaining,
            requiredRunRate = rrr,
            strikerId = strikerId,
            nonStrikerId = nonStrikerId,
            currentBowlerId = currentBowlerId,
            lastCompletedOverBowlerId = lastCompletedOverBowlerId,
            needsNextBowler = needsNextBowler,
            isFreeHitActive = isFreeHitActive,
            isLastManSolo = nonStrikerId.isBlank() && strikerId.isNotBlank() && !isCompleted,
            isCompleted = isCompleted,
            completionReason = completionReason,
            availableBatters = availableBatters,
            availableBowlers = availableBowlers,
            batterStats = orderedBatters,
            bowlerStats = orderedBowlers,
            extras = ExtrasBreakdown(
                total = wides + noBalls + byes + legByes + overthrows,
                wides = wides,
                noBalls = noBalls,
                byes = byes,
                legByes = legByes,
                overthrows = overthrows
            ),
            fallOfWickets = fallOfWickets,
            partnerships = partnerships.map {
                Partnership(it.b1Name, it.b2Name, it.runs, it.balls)
            },
            overs = overSummaries,
            currentOverBalls = currentOverBalls
        )
    }

    fun recordRun(
        match: Match,
        runs: Int,
        netHit: Boolean = false,
        deviceId: String = "local"
    ): Match {
        return recordBall(
            match = match,
            runsBat = runs,
            extraType = ExtraType.NONE,
            extraRuns = 0,
            netHit = netHit,
            wicket = null,
            nextBatterId = null,
            deviceId = deviceId
        )
    }

    fun recordExtra(
        match: Match,
        extraType: ExtraType,
        additionalRuns: Int,
        netHit: Boolean = false,
        deviceId: String = "local"
    ): Match {
        val rules = match.rules
        val (runsBat, extraRuns) = when (extraType) {
            ExtraType.WIDE -> 0 to (rules.wideRuns + additionalRuns)
            ExtraType.NOBALL -> additionalRuns to rules.noBallRuns
            ExtraType.BYE, ExtraType.LEGBYE, ExtraType.OVERTHROW -> 0 to additionalRuns
            ExtraType.NONE -> additionalRuns to 0
        }
        return recordBall(
            match = match,
            runsBat = runsBat,
            extraType = extraType,
            extraRuns = extraRuns,
            netHit = netHit,
            wicket = null,
            nextBatterId = null,
            deviceId = deviceId
        )
    }

    fun recordWicket(
        match: Match,
        wicketType: WicketType,
        fielderId: String? = null,
        runsCompleted: Int = 0,
        whoIsOutId: String? = null,
        nextBatterId: String? = null,
        extraType: ExtraType = ExtraType.NONE,
        deviceId: String = "local"
    ): Match {
        val computed = compute(match).currentInnings
        val playerOut = whoIsOutId ?: computed.strikerId
        val wicket = WicketInfo(
            type = wicketType,
            playerOutId = playerOut,
            fielderId = fielderId,
            runsCompleted = runsCompleted
        )
        val extraRuns = when (extraType) {
            ExtraType.WIDE -> match.rules.wideRuns + runsCompleted
            ExtraType.NOBALL -> match.rules.noBallRuns
            ExtraType.BYE, ExtraType.LEGBYE, ExtraType.OVERTHROW -> runsCompleted
            ExtraType.NONE -> 0
        }
        val runsBat = if (extraType == ExtraType.NONE || extraType == ExtraType.NOBALL) runsCompleted else 0
        return recordBall(
            match = match,
            runsBat = runsBat,
            extraType = extraType,
            extraRuns = extraRuns,
            netHit = false,
            wicket = wicket,
            nextBatterId = nextBatterId,
            deviceId = deviceId
        )
    }

    fun recordBall(
        match: Match,
        runsBat: Int,
        extraType: ExtraType,
        extraRuns: Int,
        netHit: Boolean,
        wicket: WicketInfo?,
        nextBatterId: String?,
        deviceId: String = "local"
    ): Match {
        val preState = compute(match)
        val current = preState.currentInnings
        if (current.isCompleted) return match

        val legal = when (extraType) {
            ExtraType.WIDE -> !match.rules.wideRebowl
            ExtraType.NOBALL -> !match.rules.noBallRebowl
            ExtraType.OVERTHROW -> false
            ExtraType.NONE, ExtraType.BYE, ExtraType.LEGBYE -> true
        }

        val currentOverIdx = current.legalBalls / 6
        val currentOverBallNumber = (current.legalBalls % 6) + if (legal) 1 else 0

        val nextSeq = (match.balls.maxOfOrNull { it.seq } ?: -1) + 1
        val event = BallEvent(
            seq = nextSeq,
            inningsIndex = current.setup.inningsIndex,
            overIndex = currentOverIdx,
            ballInOver = currentOverBallNumber,
            legal = legal,
            strikerId = current.strikerId,
            nonStrikerId = current.nonStrikerId,
            bowlerId = current.currentBowlerId,
            runsBat = runsBat,
            extraType = extraType,
            extraRuns = extraRuns,
            netHit = netHit,
            wicket = wicket,
            nextBatterId = nextBatterId,
            manualSwapBefore = current.setup.pendingManualSwap,
            timestamp = System.currentTimeMillis(),
            deviceId = deviceId
        )

        val updatedSetups = match.inningsSetups.map {
            if (it.inningsIndex == current.setup.inningsIndex) {
                it.copy(pendingManualSwap = false)
            } else {
                it
            }
        }

        val withBall = match.copy(
            inningsSetups = updatedSetups,
            balls = match.balls + event,
            updatedAtMillis = System.currentTimeMillis()
        )
        return refreshMatchStatus(withBall)
    }

    fun undoLastBall(match: Match): Match {
        val currentBalls = match.balls.filter { it.inningsIndex == match.currentInningsIndex }
        if (currentBalls.isEmpty()) return match
        val lastBall = currentBalls.maxByOrNull { it.seq } ?: return match
        val updatedBalls = match.balls.filterNot { it.seq == lastBall.seq }
        val updatedSetups = match.inningsSetups.map {
            if (it.inningsIndex == match.currentInningsIndex) {
                it.copy(
                    pendingManualSwap = false,
                    activeBowlerId = lastBall.bowlerId
                )
            } else {
                it
            }
        }
        return refreshMatchStatus(
            match.copy(
                status = MatchStatus.IN_PROGRESS,
                inningsSetups = updatedSetups,
                balls = updatedBalls,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun editBall(
        match: Match,
        seq: Int,
        runsBat: Int,
        extraType: ExtraType,
        extraRuns: Int,
        netHit: Boolean,
        wicket: WicketInfo?,
        nextBatterId: String?
    ): Match {
        val legal = when (extraType) {
            ExtraType.WIDE -> !match.rules.wideRebowl
            ExtraType.NOBALL -> !match.rules.noBallRebowl
            ExtraType.OVERTHROW -> false
            ExtraType.NONE, ExtraType.BYE, ExtraType.LEGBYE -> true
        }
        val updatedBalls = match.balls.map { ball ->
            if (ball.seq == seq) {
                ball.copy(
                    runsBat = runsBat,
                    extraType = extraType,
                    extraRuns = extraRuns,
                    netHit = netHit,
                    legal = legal,
                    wicket = wicket,
                    nextBatterId = nextBatterId
                )
            } else {
                ball
            }
        }
        return refreshMatchStatus(
            match.copy(
                balls = updatedBalls,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun swapStrike(match: Match): Match {
        val current = compute(match).currentInnings
        if (current.nonStrikerId.isBlank() || current.isCompleted) return match
        val updatedSetups = match.inningsSetups.map {
            if (it.inningsIndex == match.currentInningsIndex) {
                it.copy(pendingManualSwap = !it.pendingManualSwap)
            } else {
                it
            }
        }
        return match.copy(
            inningsSetups = updatedSetups,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun changeBowler(match: Match, bowlerId: String): Match {
        val updatedSetups = match.inningsSetups.map {
            if (it.inningsIndex == match.currentInningsIndex) {
                it.copy(activeBowlerId = bowlerId)
            } else {
                it
            }
        }
        return match.copy(
            inningsSetups = updatedSetups,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun addPlayersToTeam(
        match: Match,
        teamId: String,
        playerNames: List<String>
    ): Match {
        if (match.status == MatchStatus.COMPLETED) return match
        val targetTeam = when (teamId) {
            match.teamA.id -> match.teamA
            match.teamB.id -> match.teamB
            else -> return match
        }
        val prefix = if (teamId == match.teamA.id) "a" else "b"
        val cleanedNames = playerNames.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanedNames.isEmpty()) return match

        val currentList = targetTeam.players.toMutableList()
        for (name in cleanedNames) {
            var nextIdx = currentList.size + 1
            while (currentList.any { it.id == "${prefix}_p$nextIdx" }) {
                nextIdx += 1
            }
            currentList.add(Player(id = "${prefix}_p$nextIdx", name = name))
        }
        if (currentList.size == targetTeam.players.size) return match

        val updatedTeam = targetTeam.copy(players = currentList)
        val updatedMatch = when (teamId) {
            match.teamA.id -> match.copy(teamA = updatedTeam)
            else -> match.copy(teamB = updatedTeam)
        }.copy(updatedAtMillis = System.currentTimeMillis())

        return refreshMatchStatus(updatedMatch)
    }

    fun addPlayersAndRecordWicket(
        match: Match,
        teamId: String,
        newPlayerNames: List<String>,
        wicketType: WicketType,
        fielderId: String? = null,
        runsCompleted: Int = 0,
        whoIsOutId: String? = null,
        explicitNextBatterId: String? = null,
        extraType: ExtraType = ExtraType.NONE,
        deviceId: String = "local"
    ): Match {
        val existingIds = when (teamId) {
            match.teamA.id -> match.teamA.players.map { it.id }.toSet()
            match.teamB.id -> match.teamB.players.map { it.id }.toSet()
            else -> emptySet()
        }
        val withNewPlayers = addPlayersToTeam(match, teamId, newPlayerNames)
        val updatedPlayers = when (teamId) {
            withNewPlayers.teamA.id -> withNewPlayers.teamA.players
            withNewPlayers.teamB.id -> withNewPlayers.teamB.players
            else -> emptyList()
        }
        val firstAddedId = updatedPlayers.firstOrNull { it.id !in existingIds }?.id
        val nextId = explicitNextBatterId ?: firstAddedId
        return recordWicket(
            match = withNewPlayers,
            wicketType = wicketType,
            fielderId = fielderId,
            runsCompleted = runsCompleted,
            whoIsOutId = whoIsOutId,
            nextBatterId = nextId,
            extraType = extraType,
            deviceId = deviceId
        )
    }

    fun startSecondInnings(
        match: Match,
        openingStrikerId: String? = null,
        openingNonStrikerId: String? = null,
        openingBowlerId: String? = null
    ): Match {
        val firstSetup = match.inningsSetups.firstOrNull() ?: return match
        val battingTeam = if (firstSetup.bowlingTeamId == match.teamA.id) match.teamA else match.teamB
        val bowlingTeam = if (firstSetup.battingTeamId == match.teamA.id) match.teamA else match.teamB

        val striker = openingStrikerId?.let { id -> battingTeam.players.firstOrNull { it.id == id } }
            ?: battingTeam.players.first()
        val nonStriker = openingNonStrikerId?.let { id -> battingTeam.players.firstOrNull { it.id == id } }
            ?: battingTeam.players.firstOrNull { it.id != striker.id }
            ?: striker
        val bowler = openingBowlerId?.let { id -> bowlingTeam.players.firstOrNull { it.id == id } }
            ?: bowlingTeam.players.first()

        val nextIdx = match.inningsSetups.size
        val nextSetup = InningsSetup(
            inningsIndex = nextIdx,
            battingTeamId = battingTeam.id,
            bowlingTeamId = bowlingTeam.id,
            openingStrikerId = striker.id,
            openingNonStrikerId = if (nonStriker.id == striker.id) "" else nonStriker.id,
            openingBowlerId = bowler.id,
            activeBowlerId = bowler.id
        )

        return match.copy(
            status = MatchStatus.IN_PROGRESS,
            currentInningsIndex = nextIdx,
            inningsSetups = match.inningsSetups + nextSetup,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun startSuperOver(match: Match): Match {
        val prevSecond = match.inningsSetups.getOrNull(1) ?: return match
        // In Super Over, team batting 2nd bats first
        val firstBattingTeam = if (prevSecond.battingTeamId == match.teamA.id) match.teamA else match.teamB
        val firstBowlingTeam = if (prevSecond.bowlingTeamId == match.teamA.id) match.teamA else match.teamB

        val striker = firstBattingTeam.players.first()
        val nonStriker = firstBattingTeam.players.getOrElse(1) { striker }
        val bowler = firstBowlingTeam.players.first()

        val nextIdx = match.inningsSetups.size
        val setup = InningsSetup(
            inningsIndex = nextIdx,
            battingTeamId = firstBattingTeam.id,
            bowlingTeamId = firstBowlingTeam.id,
            openingStrikerId = striker.id,
            openingNonStrikerId = if (nonStriker.id == striker.id) "" else nonStriker.id,
            openingBowlerId = bowler.id,
            activeBowlerId = bowler.id,
            superOver = true,
            oversLimit = 1
        )
        return match.copy(
            status = MatchStatus.IN_PROGRESS,
            currentInningsIndex = nextIdx,
            inningsSetups = match.inningsSetups + setup,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun startNextSuperOverInnings(match: Match): Match {
        val superFirst = match.inningsSetups.lastOrNull() ?: return match
        val battingTeam = if (superFirst.bowlingTeamId == match.teamA.id) match.teamA else match.teamB
        val bowlingTeam = if (superFirst.battingTeamId == match.teamA.id) match.teamA else match.teamB

        val striker = battingTeam.players.first()
        val nonStriker = battingTeam.players.getOrElse(1) { striker }
        val bowler = bowlingTeam.players.first()

        val nextIdx = match.inningsSetups.size
        val setup = InningsSetup(
            inningsIndex = nextIdx,
            battingTeamId = battingTeam.id,
            bowlingTeamId = bowlingTeam.id,
            openingStrikerId = striker.id,
            openingNonStrikerId = if (nonStriker.id == striker.id) "" else nonStriker.id,
            openingBowlerId = bowler.id,
            activeBowlerId = bowler.id,
            superOver = true,
            oversLimit = 1
        )
        return match.copy(
            status = MatchStatus.IN_PROGRESS,
            currentInningsIndex = nextIdx,
            inningsSetups = match.inningsSetups + setup,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun endCurrentInningsManually(match: Match): Match {
        val isFirstOfPair = match.currentInningsIndex % 2 == 0
        val newStatus = if (isFirstOfPair) MatchStatus.INNINGS_BREAK else MatchStatus.COMPLETED
        return match.copy(
            status = newStatus,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun endMatchManually(match: Match): Match {
        return match.copy(
            status = MatchStatus.COMPLETED,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    private fun refreshMatchStatus(match: Match): Match {
        val computed = compute(match)
        val curr = computed.currentInnings
        val isFirstOfPair = curr.setup.inningsIndex % 2 == 0
        val newStatus = when {
            curr.isCompleted && isFirstOfPair -> MatchStatus.INNINGS_BREAK
            curr.isCompleted && !isFirstOfPair -> MatchStatus.COMPLETED
            else -> MatchStatus.IN_PROGRESS
        }
        return match.copy(status = newStatus)
    }

    private fun formatBallChip(event: BallEvent, wicketCounted: Boolean): BallDisplay {
        if (wicketCounted) {
            val label = when (event.extraType) {
                ExtraType.WIDE -> "Wd+W"
                ExtraType.NOBALL -> "Nb+W"
                else -> if (event.totalRuns > 0) "W+${event.totalRuns}" else "W"
            }
            return BallDisplay(event, label, BallChipKind.WICKET)
        }
        if (event.wicket?.type == WicketType.RETIRED) {
            return BallDisplay(event, "Ret", BallChipKind.EXTRA)
        }
        return when (event.extraType) {
            ExtraType.WIDE -> {
                val extra = (event.extraRuns - 1).coerceAtLeast(0)
                val label = if (extra > 0) "Wd+$extra" else "Wd"
                BallDisplay(event, label, BallChipKind.EXTRA)
            }
            ExtraType.NOBALL -> {
                val bat = event.runsBat
                val label = if (bat > 0) "Nb+$bat" else "Nb"
                BallDisplay(event, label, BallChipKind.EXTRA)
            }
            ExtraType.BYE -> BallDisplay(event, "B${event.extraRuns}", BallChipKind.EXTRA)
            ExtraType.LEGBYE -> BallDisplay(event, "Lb${event.extraRuns}", BallChipKind.EXTRA)
            ExtraType.OVERTHROW -> BallDisplay(event, "Ot${event.extraRuns}", BallChipKind.EXTRA)
            ExtraType.NONE -> when (event.runsBat) {
                0 -> BallDisplay(event, "0", BallChipKind.DOT)
                4 -> BallDisplay(event, "4", BallChipKind.FOUR)
                6 -> BallDisplay(event, "6", BallChipKind.SIX)
                else -> BallDisplay(event, "${event.runsBat}", BallChipKind.RUN_1_TO_3)
            }
        }
    }

    private fun formatDismissal(
        type: WicketType,
        bowlerName: String,
        fielderName: String?
    ): String {
        return when (type) {
            WicketType.BOWLED -> "b $bowlerName"
            WicketType.CAUGHT -> if (!fielderName.isNullOrBlank()) "c $fielderName b $bowlerName" else "c & b $bowlerName"
            WicketType.RUN_OUT -> if (!fielderName.isNullOrBlank()) "run out ($fielderName)" else "run out"
            WicketType.STUMPED -> if (!fielderName.isNullOrBlank()) "st $fielderName b $bowlerName" else "st b $bowlerName"
            WicketType.HIT_WICKET -> "hit wkt b $bowlerName"
            WicketType.RETIRED -> "retired out"
        }
    }

    private class MutableBatterStat(
        val id: String,
        val name: String,
        var runs: Int = 0,
        var ballsFaced: Int = 0,
        var fours: Int = 0,
        var sixes: Int = 0,
        var isOut: Boolean = false,
        var isRetired: Boolean = false,
        var dismissalText: String = "not out"
    )

    private class MutableBowlerStat(
        val id: String,
        val name: String,
        var legalBalls: Int = 0,
        var runsConceded: Int = 0,
        var wickets: Int = 0,
        var wides: Int = 0,
        var noBalls: Int = 0
    )

    private class MutablePartnership(
        val b1Name: String,
        val b2Name: String,
        var runs: Int,
        var balls: Int
    )

    private class MutableOver(
        val overNumber: Int,
        var bowlerId: String,
        var bowlerName: String,
        val batterNames: LinkedHashSet<String> = linkedSetOf(),
        val balls: MutableList<BallDisplay> = mutableListOf(),
        var runsInOver: Int = 0,
        var wicketsInOver: Int = 0,
        var cumulativeScore: Int = 0,
        var cumulativeWickets: Int = 0
    )
}
