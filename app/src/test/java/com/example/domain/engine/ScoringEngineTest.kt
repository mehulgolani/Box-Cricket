package com.example.domain.engine

import com.example.domain.model.BoxRules
import com.example.domain.model.ExtraType
import com.example.domain.model.MatchStatus
import com.example.domain.model.TossChoice
import com.example.domain.model.TossWinner
import com.example.domain.model.WicketType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringEngineTest {

    private fun baseMatch(rules: BoxRules = BoxRules()) = ScoringEngine.createMatch(
        id = "m1",
        teamAName = "Warriors",
        teamBName = "Kings",
        teamAPlayerNames = listOf("Aman", "Raj", "Priya", "Dev", "Kunal", "Sam"),
        teamBPlayerNames = listOf("Rohan", "Vikram", "Sid", "Neil", "Arjun", "Kabir"),
        rules = rules,
        tossWinner = TossWinner.A,
        tossChoice = TossChoice.BAT
    )

    @Test
    fun `over with wide no-ball and wicket counts 6 legal balls only`() {
        var match = baseMatch()
        match = ScoringEngine.recordExtra(match, ExtraType.WIDE, additionalRuns = 0)
        match = ScoringEngine.recordExtra(match, ExtraType.NOBALL, additionalRuns = 4)
        match = ScoringEngine.recordRun(match, 1)
        match = ScoringEngine.recordRun(match, 0)
        match = ScoringEngine.recordWicket(match, WicketType.BOWLED, nextBatterId = "a_p3")
        match = ScoringEngine.recordRun(match, 2)
        match = ScoringEngine.recordRun(match, 4)
        match = ScoringEngine.recordRun(match, 0)

        val computed = ScoringEngine.compute(match).currentInnings
        assertEquals(6, computed.legalBalls)
        assertEquals("1.0", computed.oversDisplay)
        assertEquals(13, computed.totalRuns) // 1(Wd) + 5(Nb+4) + 1 + 0 + 0(W) + 2 + 4 + 0
        assertEquals(1, computed.wickets)
        assertTrue(computed.needsNextBowler)
    }

    @Test
    fun `odd runs on last ball keeps strike correct after over change`() {
        var match = baseMatch()
        // Aman (a_p1) on strike, Raj (a_p2) non-striker
        repeat(5) { match = ScoringEngine.recordRun(match, 0) }
        // 6th ball: Aman scores 1 run -> swaps with Raj, then end-of-over swaps again -> Aman stays on strike!
        match = ScoringEngine.recordRun(match, 1)

        val computed = ScoringEngine.compute(match).currentInnings
        assertEquals("a_p1", computed.strikerId)
        assertEquals("a_p2", computed.nonStrikerId)
    }

    @Test
    fun `undo after wicket restores dismissed batter and strike`() {
        var match = baseMatch()
        match = ScoringEngine.recordRun(match, 4) // Aman 4
        match = ScoringEngine.recordWicket(match, WicketType.CAUGHT, fielderId = "b_p2", nextBatterId = "a_p3")

        var computed = ScoringEngine.compute(match).currentInnings
        assertEquals(1, computed.wickets)
        assertEquals("a_p3", computed.strikerId)

        match = ScoringEngine.undoLastBall(match)
        computed = ScoringEngine.compute(match).currentInnings
        assertEquals(0, computed.wickets)
        assertEquals("a_p1", computed.strikerId)
        assertEquals(4, computed.totalRuns)
    }

    @Test
    fun `edit ball in over 1 updates later totals and chase target`() {
        var match = baseMatch(BoxRules(oversPerInnings = 2, playersPerTeam = 6))
        repeat(6) { match = ScoringEngine.recordRun(match, 1) } // Over 1: 6 runs
        match = ScoringEngine.changeBowler(match, "b_p2")
        repeat(6) { match = ScoringEngine.recordRun(match, 0) } // Over 2: 0 runs -> Innings 1 = 6

        assertEquals(MatchStatus.INNINGS_BREAK, match.status)
        match = ScoringEngine.startSecondInnings(match)

        // Edit ball seq 0 from 1 run to 6 runs!
        match = ScoringEngine.editBall(
            match = match,
            seq = 0,
            runsBat = 6,
            extraType = ExtraType.NONE,
            extraRuns = 0,
            netHit = false,
            wicket = null,
            nextBatterId = null
        )

        val computed = ScoringEngine.compute(match)
        assertEquals(11, computed.inningsList[0].totalRuns)
        assertEquals(12, computed.inningsList[1].target)
    }

    @Test
    fun `last man bats allows solo batter and retire and return works`() {
        var match = baseMatch(BoxRules(oversPerInnings = 4, playersPerTeam = 3, lastManBats = true, retireAndReturn = true))
        // Batter 1 retires -> Batter 3 comes in, wickets remain 0
        match = ScoringEngine.recordWicket(match, WicketType.RETIRED, nextBatterId = "a_p3")
        var curr = ScoringEngine.compute(match).currentInnings
        assertEquals(0, curr.wickets)
        assertTrue(curr.availableBatters.any { it.id == "a_p1" })

        // Batter 3 gets bowled -> Batter 1 returns!
        match = ScoringEngine.recordWicket(match, WicketType.BOWLED, nextBatterId = "a_p1")
        curr = ScoringEngine.compute(match).currentInnings
        assertEquals(1, curr.wickets)
        assertEquals("a_p1", curr.strikerId)

        // Batter 1 gets bowled -> Batter 2 (last man) bats solo!
        match = ScoringEngine.recordWicket(match, WicketType.BOWLED, nextBatterId = null)
        curr = ScoringEngine.compute(match).currentInnings
        assertEquals(2, curr.wickets)
        assertTrue(curr.isLastManSolo)
        assertFalse(curr.isCompleted)

        // Last man gets bowled -> All out (3 wickets)
        match = ScoringEngine.recordWicket(match, WicketType.BOWLED, nextBatterId = null)
        curr = ScoringEngine.compute(match).currentInnings
        assertEquals(3, curr.wickets)
        assertTrue(curr.isCompleted)
    }

    @Test
    fun `max overs per bowler and no consecutive overs enforced`() {
        var match = baseMatch(BoxRules(oversPerInnings = 4, playersPerTeam = 6, maxOversPerBowler = 1))
        repeat(6) { match = ScoringEngine.recordRun(match, 1) }
        val curr = ScoringEngine.compute(match).currentInnings
        assertTrue(curr.needsNextBowler)
        // b_p1 bowled 1 over and hit maxOversPerBowler = 1, so b_p1 is NOT in availableBowlers
        assertFalse(curr.availableBowlers.any { it.id == "b_p1" })
        assertTrue(curr.availableBowlers.any { it.id == "b_p2" })
    }

    @Test
    fun `overthrow extra adds runs to previous ball without counting a new ball`() {
        var match = baseMatch()
        // Ball 1: Aman scores 1 -> swaps strike to Raj (a_p2)
        match = ScoringEngine.recordRun(match, 1)
        // Overthrow of 3 runs on the same ball -> legalBalls stays 1, strike swaps back to Aman (a_p1)
        match = ScoringEngine.recordExtra(match, ExtraType.OVERTHROW, additionalRuns = 3)

        val curr = ScoringEngine.compute(match).currentInnings
        assertEquals(1, curr.legalBalls)
        assertEquals("0.1", curr.oversDisplay)
        assertEquals(1, curr.currentOverBalls.size)
        assertEquals("1+OT3", curr.currentOverBalls.first().label)
        assertEquals(4, curr.totalRuns)
        assertEquals(3, curr.extras.overthrows)
        assertEquals(3, curr.extras.total)
        assertEquals("a_p1", curr.strikerId)
        assertEquals(1, curr.batterStats.first { it.playerId == "a_p1" }.ballsFaced)
    }

    @Test
    fun `adding 1 or 2 players mid-match increases available batters bowlers and max wickets`() {
        var match = baseMatch(BoxRules(oversPerInnings = 4, playersPerTeam = 3, lastManBats = true))
        match = ScoringEngine.addPlayersToTeam(match, match.teamA.id, listOf("Sahil", "Yash"))
        match = ScoringEngine.addPlayersToTeam(match, match.teamB.id, listOf("Deepak"))

        var curr = ScoringEngine.compute(match).currentInnings
        assertEquals(5, curr.battingTeam.players.size)
        assertEquals(3, curr.availableBatters.size)
        assertEquals(4, curr.bowlingTeam.players.size)
        assertTrue(curr.availableBowlers.any { it.name == "Deepak" })

        // Original 3 wickets fall -> match is NOT all out because Sahil & Yash joined
        match = ScoringEngine.recordWicket(match, WicketType.BOWLED, nextBatterId = "a_p3")
        match = ScoringEngine.recordWicket(match, WicketType.BOWLED, nextBatterId = "a_p4")
        match = ScoringEngine.recordWicket(match, WicketType.BOWLED, nextBatterId = "a_p5")
        curr = ScoringEngine.compute(match).currentInnings
        assertEquals(3, curr.wickets)
        assertFalse(curr.isCompleted)
        assertEquals("Yash", curr.batterStats.first { it.playerId == curr.strikerId }.name)
    }

    @Test
    fun `adding new player on last wicket keeps innings alive and puts new player on strike`() {
        var match = baseMatch(BoxRules(oversPerInnings = 4, playersPerTeam = 2, lastManBats = true))
        // 1st batter gets out -> 2nd batter is now last man solo (no bench left)
        match = ScoringEngine.recordWicket(match, WicketType.BOWLED, nextBatterId = null)
        var curr = ScoringEngine.compute(match).currentInnings
        assertTrue(curr.isLastManSolo)
        assertTrue(curr.availableBatters.isEmpty())

        // On the last wicket, a new player "Mohit" arrives and bats
        match = ScoringEngine.addPlayersAndRecordWicket(
            match = match,
            teamId = match.teamA.id,
            newPlayerNames = listOf("Mohit"),
            wicketType = WicketType.BOWLED
        )
        curr = ScoringEngine.compute(match).currentInnings
        assertFalse(curr.isCompleted)
        assertEquals(2, curr.wickets)
        assertEquals("Mohit", curr.batterStats.first { it.playerId == curr.strikerId }.name)
    }

    @Test
    fun `over summary captures batters summary for the over`() {
        var match = baseMatch()
        match = ScoringEngine.recordRun(match, 1) // Aman hits 1 -> Raj on strike
        match = ScoringEngine.recordRun(match, 4) // Raj hits 4
        val curr = ScoringEngine.compute(match).currentInnings
        assertEquals("Aman & Raj", curr.overs.first().battersSummary)
    }

    @Test
    fun `adding more than 2 players mid-match has no arbitrary limit`() {
        var match = baseMatch(BoxRules(oversPerInnings = 4, playersPerTeam = 6))
        val extraPlayers = (7..18).map { "Extra$it" }
        match = ScoringEngine.addPlayersToTeam(match, match.teamA.id, extraPlayers)

        val curr = ScoringEngine.compute(match).currentInnings
        assertEquals(18, curr.battingTeam.players.size)
        assertEquals(16, curr.availableBatters.size)
    }
}

