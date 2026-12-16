package com.example.domain.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class Player(
    val id: String,
    val name: String
)

@JsonClass(generateAdapter = true)
data class Team(
    val id: String,
    val name: String,
    val players: List<Player>
)

@JsonClass(generateAdapter = true)
data class BoxRules(
    val oversPerInnings: Int = 6,
    val playersPerTeam: Int = 6,
    val wideRuns: Int = 1,
    val wideRebowl: Boolean = true,
    val noBallRuns: Int = 1,
    val noBallRebowl: Boolean = true,
    val noBallFreeHit: Boolean = true,
    val netHitCountsRuns: Boolean = true,
    val lastManBats: Boolean = true,
    val retireAndReturn: Boolean = true,
    val maxOversPerBowler: Int = 0
)

enum class TossWinner { A, B }
enum class TossChoice { BAT, BOWL }
enum class MatchStatus { IN_PROGRESS, INNINGS_BREAK, COMPLETED }
enum class ExtraType { NONE, WIDE, NOBALL, BYE, LEGBYE, OVERTHROW }
enum class WicketType(val label: String, val shortLabel: String) {
    BOWLED("Bowled", "b"),
    CAUGHT("Caught", "c"),
    RUN_OUT("Run out", "run out"),
    STUMPED("Stumped", "st"),
    HIT_WICKET("Hit wicket", "hit wkt"),
    RETIRED("Retired", "ret")
}

@JsonClass(generateAdapter = true)
data class WicketInfo(
    val type: WicketType,
    val playerOutId: String,
    val fielderId: String? = null,
    val runsCompleted: Int = 0
)

@JsonClass(generateAdapter = true)
data class BallEvent(
    val seq: Int,
    val inningsIndex: Int,
    val overIndex: Int,
    val ballInOver: Int,
    val legal: Boolean,
    val strikerId: String,
    val nonStrikerId: String,
    val bowlerId: String,
    val runsBat: Int = 0,
    val extraType: ExtraType = ExtraType.NONE,
    val extraRuns: Int = 0,
    val netHit: Boolean = false,
    val wicket: WicketInfo? = null,
    val nextBatterId: String? = null,
    val manualSwapBefore: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val deviceId: String = "local"
) {
    val totalRuns: Int get() = runsBat + extraRuns
}

@JsonClass(generateAdapter = true)
data class InningsSetup(
    val inningsIndex: Int,
    val battingTeamId: String,
    val bowlingTeamId: String,
    val openingStrikerId: String,
    val openingNonStrikerId: String,
    val openingBowlerId: String,
    val activeBowlerId: String = openingBowlerId,
    val pendingManualSwap: Boolean = false,
    val superOver: Boolean = false,
    val oversLimit: Int? = null
)

@JsonClass(generateAdapter = true)
data class Match(
    val id: String,
    val teamA: Team,
    val teamB: Team,
    val rules: BoxRules,
    val tossWinner: TossWinner,
    val tossChoice: TossChoice,
    val status: MatchStatus = MatchStatus.IN_PROGRESS,
    val currentInningsIndex: Int = 0,
    val inningsSetups: List<InningsSetup>,
    val balls: List<BallEvent> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val cloudSynced: Boolean = false
)

enum class BallChipKind {
    DOT, RUN_1_TO_3, FOUR, SIX, WICKET, EXTRA
}

data class BallDisplay(
    val event: BallEvent,
    val label: String,
    val kind: BallChipKind
)

data class BatterStats(
    val playerId: String,
    val name: String,
    val runs: Int,
    val ballsFaced: Int,
    val fours: Int,
    val sixes: Int,
    val isOut: Boolean,
    val isRetired: Boolean,
    val isOnCrease: Boolean,
    val isStriker: Boolean,
    val dismissalText: String
) {
    val strikeRate: Double
        get() = if (ballsFaced > 0) (runs * 100.0) / ballsFaced else 0.0
}

data class BowlerStats(
    val playerId: String,
    val name: String,
    val legalBalls: Int,
    val runsConceded: Int,
    val wickets: Int,
    val wides: Int,
    val noBalls: Int
) {
    val oversDisplay: String
        get() = "${legalBalls / 6}.${legalBalls % 6}"

    val economy: Double
        get() = if (legalBalls > 0) (runsConceded * 6.0) / legalBalls else 0.0
}

data class ExtrasBreakdown(
    val total: Int,
    val wides: Int,
    val noBalls: Int,
    val byes: Int,
    val legByes: Int,
    val overthrows: Int = 0
)

data class FallOfWicket(
    val wicketNumber: Int,
    val scoreAtFall: Int,
    val overDisplay: String,
    val batterId: String,
    val batterName: String,
    val dismissalText: String
)

data class Partnership(
    val batter1Name: String,
    val batter2Name: String,
    val runs: Int,
    val balls: Int
)

data class OverSummary(
    val overNumber: Int,
    val bowlerId: String,
    val bowlerName: String,
    val battersSummary: String = "",
    val balls: List<BallDisplay>,
    val runsInOver: Int,
    val wicketsInOver: Int,
    val cumulativeScore: Int,
    val cumulativeWickets: Int
)

data class ComputedInnings(
    val setup: InningsSetup,
    val battingTeam: Team,
    val bowlingTeam: Team,
    val totalRuns: Int,
    val wickets: Int,
    val legalBalls: Int,
    val maxOvers: Int,
    val oversDisplay: String,
    val currentRunRate: Double,
    val projectedScore: Int,
    val target: Int?,
    val runsNeeded: Int?,
    val ballsRemaining: Int?,
    val requiredRunRate: Double?,
    val strikerId: String,
    val nonStrikerId: String,
    val currentBowlerId: String,
    val lastCompletedOverBowlerId: String?,
    val needsNextBowler: Boolean,
    val isFreeHitActive: Boolean,
    val isLastManSolo: Boolean,
    val isCompleted: Boolean,
    val completionReason: String?,
    val availableBatters: List<Player>,
    val availableBowlers: List<Player>,
    val batterStats: List<BatterStats>,
    val bowlerStats: List<BowlerStats>,
    val extras: ExtrasBreakdown,
    val fallOfWickets: List<FallOfWicket>,
    val partnerships: List<Partnership>,
    val overs: List<OverSummary>,
    val currentOverBalls: List<BallDisplay>
)

data class ComputedMatch(
    val match: Match,
    val inningsList: List<ComputedInnings>,
    val currentInnings: ComputedInnings,
    val resultText: String?,
    val isTied: Boolean,
    val topBatter: BatterStats?,
    val bestBowler: BowlerStats?
)
