package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.domain.engine.ScoringEngine
import com.example.domain.model.BallEvent
import com.example.domain.model.BoxRules
import com.example.domain.model.ExtraType
import com.example.domain.model.InningsSetup
import com.example.domain.model.Match
import com.example.domain.model.MatchStatus
import com.example.domain.model.Player
import com.example.domain.model.Team
import com.example.domain.model.TossChoice
import com.example.domain.model.TossWinner
import com.example.domain.model.WicketInfo
import com.example.domain.model.WicketType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserProfile(displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docPath = "users/$uid"
        return try {
            val safeName = displayName.trim().ifBlank { "Scorer" }.take(60)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserMatches(): Flow<List<UserMatchDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/matches"
        emitAll(
            db.collection("users").document(uid).collection("matches")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserMatchDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncMatchToCloud(match: Match): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeMatchId = match.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        val matchPath = "users/$uid/matches/$safeMatchId"
        return try {
            val computed = ScoringEngine.compute(match)
            val summary = computed.resultText ?: "${computed.currentInnings.battingTeam.name} ${computed.currentInnings.totalRuns}/${computed.currentInnings.wickets} (${computed.currentInnings.oversDisplay})"
            val docRef = db.collection("users").document(uid).collection("matches").document(safeMatchId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "teamAName" to match.teamA.name.take(60),
                    "teamBName" to match.teamB.name.take(60),
                    "teamAPlayers" to match.teamA.players.take(15).map { it.name.take(40) },
                    "teamBPlayers" to match.teamB.players.take(15).map { it.name.take(40) },
                    "oversPerInnings" to match.rules.oversPerInnings,
                    "playersPerTeam" to match.rules.playersPerTeam,
                    "wideRuns" to match.rules.wideRuns,
                    "wideRebowl" to match.rules.wideRebowl,
                    "noBallRuns" to match.rules.noBallRuns,
                    "noBallRebowl" to match.rules.noBallRebowl,
                    "noBallFreeHit" to match.rules.noBallFreeHit,
                    "netHitCountsRuns" to match.rules.netHitCountsRuns,
                    "lastManBats" to match.rules.lastManBats,
                    "retireAndReturn" to match.rules.retireAndReturn,
                    "maxOversPerBowler" to match.rules.maxOversPerBowler,
                    "tossWinner" to match.tossWinner.name,
                    "tossChoice" to match.tossChoice.name,
                    "status" to match.status.name,
                    "summaryText" to summary.take(240),
                    "totalBalls" to match.balls.size,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "status" to match.status.name,
                        "summaryText" to summary.take(240),
                        "totalBalls" to match.balls.size,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, matchPath)
            Result.failure(e)
        }
    }

    suspend fun createLiveRoom(
        roomCode: String,
        match: Match,
        hostDisplayName: String
    ): Result<Unit> {
        val code = roomCode.uppercase().trim()
        val docPath = "live_rooms/$code"
        return try {
            val uid = requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{6}$"))) { "Room code must be 6 alphanumeric chars" }
            val safeName = hostDisplayName.trim().ifBlank { "Host" }.take(60)
            val docRef = db.collection("live_rooms").document(code)
            val payload = mapOf(
                "hostUid" to uid,
                "activeScorerUid" to uid,
                "activeScorerName" to safeName,
                "allowCoScoring" to false,
                "memberUids" to listOf(uid),
                "peers" to listOf(mapOf("uid" to uid, "name" to safeName, "role" to "SCORER")),
                "teamAName" to match.teamA.name.take(60),
                "teamBName" to match.teamB.name.take(60),
                "teamAPlayers" to match.teamA.players.take(15).map { it.name.take(40) },
                "teamBPlayers" to match.teamB.players.take(15).map { it.name.take(40) },
                "rules" to rulesToMap(match.rules),
                "tossWinner" to match.tossWinner.name,
                "tossChoice" to match.tossChoice.name,
                "matchStatus" to match.status.name,
                "roomStatus" to "ACTIVE",
                "currentInningsIndex" to match.currentInningsIndex,
                "balls" to match.balls.take(300).map { ballToMap(it) },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinLiveRoom(
        roomCode: String,
        displayName: String,
        asCoScorer: Boolean
    ): Result<LiveRoomDoc> {
        val code = roomCode.uppercase().trim()
        val docPath = "live_rooms/$code"
        return try {
            val uid = requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{6}$"))) { "Invalid 6-character room code" }
            val docRef = db.collection("live_rooms").document(code)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Room $code not found"))
            }
            val room = snap.toObject(LiveRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to read room"))

            val safeName = displayName.trim().ifBlank { "Friend" }.take(60)
            val newRole = if (asCoScorer) "CO_SCORER" else "VIEWER"
            val updatedMembers = (room.memberUids + uid).distinct().take(30)
            val updatedPeers = room.peers
                .filterNot { (it["uid"] as? String) == uid } +
                mapOf("uid" to uid, "name" to safeName, "role" to newRole)

            docRef.update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "peers" to updatedPeers.take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(room.copy(memberUids = updatedMembers, peers = updatedPeers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeLiveRoom(roomCode: String): Flow<LiveRoomDoc?> = flow {
        val uid = requireUserId()
        val code = roomCode.uppercase().trim()
        val path = "live_rooms/$code"
        emitAll(
            db.collection("live_rooms").document(code)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        LiveRoomDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushMatchStateToLiveRoom(roomCode: String, match: Match): Result<Unit> {
        val code = roomCode.uppercase().trim()
        val docPath = "live_rooms/$code"
        return try {
            requireUserId()
            db.collection("live_rooms").document(code).update(
                mapOf(
                    "balls" to match.balls.take(300).map { ballToMap(it) },
                    "currentInningsIndex" to match.currentInningsIndex,
                    "matchStatus" to match.status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setAllowCoScoring(roomCode: String, allow: Boolean): Result<Unit> {
        val code = roomCode.uppercase().trim()
        val docPath = "live_rooms/$code"
        return try {
            requireUserId()
            db.collection("live_rooms").document(code).update(
                mapOf(
                    "allowCoScoring" to allow,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimScorerLock(roomCode: String, claimerName: String): Result<Unit> {
        val code = roomCode.uppercase().trim()
        val docPath = "live_rooms/$code"
        return try {
            val uid = requireUserId()
            val safeName = claimerName.trim().ifBlank { "Co-Scorer" }.take(60)
            db.collection("live_rooms").document(code).update(
                mapOf(
                    "activeScorerUid" to uid,
                    "activeScorerName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun endLiveRoom(roomCode: String): Result<Unit> {
        val code = roomCode.uppercase().trim()
        val docPath = "live_rooms/$code"
        return try {
            requireUserId()
            db.collection("live_rooms").document(code).update(
                mapOf(
                    "roomStatus" to "ENDED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun roomDocToMatch(room: LiveRoomDoc): Match {
        val rulesMap = room.rules
        val rules = BoxRules(
            oversPerInnings = (rulesMap["oversPerInnings"] as? Number)?.toInt() ?: 6,
            playersPerTeam = (rulesMap["playersPerTeam"] as? Number)?.toInt() ?: 6,
            wideRuns = (rulesMap["wideRuns"] as? Number)?.toInt() ?: 1,
            wideRebowl = (rulesMap["wideRebowl"] as? Boolean) ?: true,
            noBallRuns = (rulesMap["noBallRuns"] as? Number)?.toInt() ?: 1,
            noBallRebowl = (rulesMap["noBallRebowl"] as? Boolean) ?: true,
            noBallFreeHit = (rulesMap["noBallFreeHit"] as? Boolean) ?: true,
            netHitCountsRuns = (rulesMap["netHitCountsRuns"] as? Boolean) ?: true,
            lastManBats = (rulesMap["lastManBats"] as? Boolean) ?: true,
            retireAndReturn = (rulesMap["retireAndReturn"] as? Boolean) ?: true,
            maxOversPerBowler = (rulesMap["maxOversPerBowler"] as? Number)?.toInt() ?: 0
        )

        val tossWinner = enumValues<TossWinner>().firstOrNull { it.name == room.tossWinner } ?: TossWinner.A
        val tossChoice = enumValues<TossChoice>().firstOrNull { it.name == room.tossChoice } ?: TossChoice.BAT
        val status = enumValues<MatchStatus>().firstOrNull { it.name == room.matchStatus } ?: MatchStatus.IN_PROGRESS

        val baseMatch = ScoringEngine.createMatch(
            id = "room_${room.id}",
            teamAName = room.teamAName,
            teamBName = room.teamBName,
            teamAPlayerNames = room.teamAPlayers,
            teamBPlayerNames = room.teamBPlayers,
            rules = rules,
            tossWinner = tossWinner,
            tossChoice = tossChoice
        )

        val parsedBalls = room.balls.map { mapToBall(it) }.sortedBy { it.seq }
        val maxInnings = room.currentInningsIndex.toInt().coerceAtLeast(0)
        val setups = mutableListOf(baseMatch.inningsSetups.first())
        for (idx in 1..maxInnings) {
            val prev = setups[idx - 1]
            val nextBatting = if (prev.bowlingTeamId == baseMatch.teamA.id) baseMatch.teamA else baseMatch.teamB
            val nextBowling = if (prev.battingTeamId == baseMatch.teamA.id) baseMatch.teamA else baseMatch.teamB
            setups.add(
                InningsSetup(
                    inningsIndex = idx,
                    battingTeamId = nextBatting.id,
                    bowlingTeamId = nextBowling.id,
                    openingStrikerId = nextBatting.players.first().id,
                    openingNonStrikerId = nextBatting.players.getOrElse(1) { nextBatting.players.first() }.id,
                    openingBowlerId = nextBowling.players.first().id,
                    superOver = idx >= 2,
                    oversLimit = if (idx >= 2) 1 else null
                )
            )
        }

        return baseMatch.copy(
            status = status,
            currentInningsIndex = maxInnings,
            inningsSetups = setups,
            balls = parsedBalls
        )
    }

    private fun rulesToMap(rules: BoxRules): Map<String, Any> = mapOf(
        "oversPerInnings" to rules.oversPerInnings,
        "playersPerTeam" to rules.playersPerTeam,
        "wideRuns" to rules.wideRuns,
        "wideRebowl" to rules.wideRebowl,
        "noBallRuns" to rules.noBallRuns,
        "noBallRebowl" to rules.noBallRebowl,
        "noBallFreeHit" to rules.noBallFreeHit,
        "netHitCountsRuns" to rules.netHitCountsRuns,
        "lastManBats" to rules.lastManBats,
        "retireAndReturn" to rules.retireAndReturn,
        "maxOversPerBowler" to rules.maxOversPerBowler
    )

    private fun ballToMap(ball: BallEvent): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "seq" to ball.seq,
            "inningsIndex" to ball.inningsIndex,
            "overIndex" to ball.overIndex,
            "ballInOver" to ball.ballInOver,
            "legal" to ball.legal,
            "strikerId" to ball.strikerId,
            "nonStrikerId" to ball.nonStrikerId,
            "bowlerId" to ball.bowlerId,
            "runsBat" to ball.runsBat,
            "extraType" to ball.extraType.name,
            "extraRuns" to ball.extraRuns,
            "netHit" to ball.netHit,
            "manualSwapBefore" to ball.manualSwapBefore,
            "timestamp" to ball.timestamp,
            "deviceId" to ball.deviceId
        )
        ball.wicket?.let { w ->
            map["wicketType"] = w.type.name
            map["playerOutId"] = w.playerOutId
            map["runsCompleted"] = w.runsCompleted
            w.fielderId?.let { map["fielderId"] = it }
        }
        ball.nextBatterId?.let { map["nextBatterId"] = it }
        return map
    }

    private fun mapToBall(map: Map<String, Any>): BallEvent {
        val wicketTypeStr = map["wicketType"] as? String
        val wicketType = wicketTypeStr?.let { raw -> enumValues<WicketType>().firstOrNull { it.name == raw } }
        val wicket = wicketType?.let { wt ->
            WicketInfo(
                type = wt,
                playerOutId = (map["playerOutId"] as? String).orEmpty(),
                fielderId = map["fielderId"] as? String,
                runsCompleted = (map["runsCompleted"] as? Number)?.toInt() ?: 0
            )
        }
        val extraTypeRaw = (map["extraType"] as? String) ?: "NONE"
        val extraType = enumValues<ExtraType>().firstOrNull { it.name == extraTypeRaw } ?: ExtraType.NONE

        return BallEvent(
            seq = (map["seq"] as? Number)?.toInt() ?: 0,
            inningsIndex = (map["inningsIndex"] as? Number)?.toInt() ?: 0,
            overIndex = (map["overIndex"] as? Number)?.toInt() ?: 0,
            ballInOver = (map["ballInOver"] as? Number)?.toInt() ?: 0,
            legal = (map["legal"] as? Boolean) ?: true,
            strikerId = (map["strikerId"] as? String).orEmpty(),
            nonStrikerId = (map["nonStrikerId"] as? String).orEmpty(),
            bowlerId = (map["bowlerId"] as? String).orEmpty(),
            runsBat = (map["runsBat"] as? Number)?.toInt() ?: 0,
            extraType = extraType,
            extraRuns = (map["extraRuns"] as? Number)?.toInt() ?: 0,
            netHit = (map["netHit"] as? Boolean) ?: false,
            wicket = wicket,
            nextBatterId = map["nextBatterId"] as? String,
            manualSwapBefore = (map["manualSwapBefore"] as? Boolean) ?: false,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: 0L,
            deviceId = (map["deviceId"] as? String) ?: "remote"
        )
    }
}
