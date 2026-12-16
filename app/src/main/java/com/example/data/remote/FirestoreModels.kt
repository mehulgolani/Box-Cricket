package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserMatchDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val teamAName: String = "",
    val teamBName: String = "",
    val teamAPlayers: List<String> = emptyList(),
    val teamBPlayers: List<String> = emptyList(),
    val oversPerInnings: Long = 6L,
    val playersPerTeam: Long = 6L,
    val wideRuns: Long = 1L,
    val wideRebowl: Boolean = true,
    val noBallRuns: Long = 1L,
    val noBallRebowl: Boolean = true,
    val noBallFreeHit: Boolean = true,
    val netHitCountsRuns: Boolean = true,
    val lastManBats: Boolean = true,
    val retireAndReturn: Boolean = true,
    val maxOversPerBowler: Long = 0L,
    val tossWinner: String = "A",
    val tossChoice: String = "BAT",
    val status: String = "IN_PROGRESS",
    val summaryText: String = "",
    val totalBalls: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveRoomDoc(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val activeScorerUid: String = "",
    val activeScorerName: String = "",
    val allowCoScoring: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val peers: List<Map<String, Any>> = emptyList(),
    val teamAName: String = "",
    val teamBName: String = "",
    val teamAPlayers: List<String> = emptyList(),
    val teamBPlayers: List<String> = emptyList(),
    val rules: Map<String, Any> = emptyMap(),
    val tossWinner: String = "A",
    val tossChoice: String = "BAT",
    val matchStatus: String = "IN_PROGRESS",
    val roomStatus: String = "ACTIVE",
    val currentInningsIndex: Long = 0L,
    val balls: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
