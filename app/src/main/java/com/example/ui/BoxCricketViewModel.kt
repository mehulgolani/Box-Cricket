package com.example.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BoxCricketDatabase
import com.example.data.local.LocalMatchRepository
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.UserMatchDoc
import com.example.domain.engine.ScoringEngine
import com.example.domain.model.BoxRules
import com.example.domain.model.ComputedMatch
import com.example.domain.model.ExtraType
import com.example.domain.model.Match
import com.example.domain.model.MatchStatus
import com.example.domain.model.TossChoice
import com.example.domain.model.TossWinner
import com.example.domain.model.WicketInfo
import com.example.domain.model.WicketType
import com.example.sync.DiscoveredBluetoothDevice
import com.example.sync.DiscoveredWifiRoom
import com.example.sync.LiveSyncCoordinator
import com.example.sync.SyncSessionState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class BoxCricketViewModel(
    private val localRepo: LocalMatchRepository,
    private val firestoreRepo: FirestoreRepository,
    private val prefsRepo: UserPreferencesRepository,
    val syncCoordinator: LiveSyncCoordinator,
    val currentUserId: String,
    val currentUserDisplayName: String
) : ViewModel() {

    val matches: StateFlow<List<Match>> = localRepo.observeMatches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedTeams: StateFlow<List<Pair<String, List<String>>>> = localRepo.observeSavedTeams()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val darkTheme: StateFlow<Boolean> = prefsRepo.darkThemeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val soundEnabled: StateFlow<Boolean> = prefsRepo.soundEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val deviceName: StateFlow<String> = prefsRepo.deviceNameFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), currentUserDisplayName)

    val cloudMatchesState: StateFlow<UiState<List<UserMatchDoc>>> = firestoreRepo.observeUserMatches()
        .map<List<UserMatchDoc>, UiState<List<UserMatchDoc>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud matches", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load cloud matches"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _activeMatchId = MutableStateFlow<String?>(null)
    private val _remoteViewingMatch = MutableStateFlow<Match?>(null)

    val activeMatch: StateFlow<Match?> = combine(
        _activeMatchId,
        matches,
        _remoteViewingMatch
    ) { activeId, localList, remoteMatch ->
        if (remoteMatch != null && (activeId == null || activeId == remoteMatch.id)) {
            remoteMatch
        } else if (activeId != null) {
            localList.firstOrNull { it.id == activeId }
        } else {
            null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val computedActiveMatch: StateFlow<ComputedMatch?> = activeMatch
        .map { match -> match?.let { ScoringEngine.compute(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val syncSession: StateFlow<SyncSessionState> = syncCoordinator.session
    val discoveredWifiRooms: StateFlow<List<DiscoveredWifiRoom>> = syncCoordinator.wifiTransport.discoveredRooms
    val discoveredBluetoothDevices: StateFlow<List<DiscoveredBluetoothDevice>> = syncCoordinator.bluetoothTransport.devices

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _showEndOfOverForOverNumber = MutableStateFlow<Int?>(null)
    val showEndOfOverForOverNumber: StateFlow<Int?> = _showEndOfOverForOverNumber.asStateFlow()

    private var myDeviceId: String = currentUserId

    init {
        viewModelScope.launch {
            prefsRepo.ensureDeviceId()
            firestoreRepo.ensureUserProfile(currentUserDisplayName)
        }
        viewModelScope.launch {
            syncCoordinator.remoteMatchUpdates.collect { incomingMatch ->
                _remoteViewingMatch.value = incomingMatch
                _activeMatchId.value = incomingMatch.id
                localRepo.saveMatch(incomingMatch)
            }
        }
        viewModelScope.launch {
            syncCoordinator.syncError.collect { err ->
                if (!err.isNullOrBlank()) {
                    _snackbarMessage.value = err
                    syncCoordinator.clearSyncError()
                }
            }
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            prefsRepo.setDarkTheme(!darkTheme.value)
        }
    }

    fun toggleSound() {
        viewModelScope.launch {
            prefsRepo.setSoundEnabled(!soundEnabled.value)
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun dismissEndOfOverDialog() {
        _showEndOfOverForOverNumber.value = null
    }

    fun selectMatch(matchId: String) {
        _remoteViewingMatch.value = null
        _activeMatchId.value = matchId
        _showEndOfOverForOverNumber.value = null
    }

    fun createAndStartMatch(
        teamAName: String,
        teamBName: String,
        teamAPlayers: List<String>,
        teamBPlayers: List<String>,
        rules: BoxRules,
        tossWinner: TossWinner,
        tossChoice: TossChoice,
        openingStrikerIndex: Int,
        openingNonStrikerIndex: Int,
        openingBowlerIndex: Int,
        onCreated: (String) -> Unit
    ) {
        val matchId = "m_${UUID.randomUUID().toString().take(10)}"
        val match = ScoringEngine.createMatch(
            id = matchId,
            teamAName = teamAName,
            teamBName = teamBName,
            teamAPlayerNames = teamAPlayers,
            teamBPlayerNames = teamBPlayers,
            rules = rules,
            tossWinner = tossWinner,
            tossChoice = tossChoice,
            openingStrikerIndex = openingStrikerIndex,
            openingNonStrikerIndex = openingNonStrikerIndex,
            openingBowlerIndex = openingBowlerIndex
        )
        viewModelScope.launch {
            localRepo.saveMatch(match)
            localRepo.saveTeamPreset(match.teamA.name, match.teamA.players.map { it.name })
            localRepo.saveTeamPreset(match.teamB.name, match.teamB.players.map { it.name })
            _remoteViewingMatch.value = null
            _activeMatchId.value = matchId
            firestoreRepo.syncMatchToCloud(match)
            onCreated(matchId)
        }
    }

    fun recordRun(runs: Int, netHit: Boolean = false) {
        if (!canMutateActiveMatch()) return
        if (soundEnabled.value && (runs == 4 || runs == 6)) {
            playBoundaryTone(runs == 6)
        }
        mutateActiveMatch(checkEndOfOver = true) { match ->
            ScoringEngine.recordRun(match, runs, netHit, deviceId = myDeviceId)
        }
    }

    fun recordExtra(extraType: ExtraType, additionalRuns: Int, netHit: Boolean = false) {
        if (!canMutateActiveMatch()) return
        mutateActiveMatch(checkEndOfOver = true) { match ->
            ScoringEngine.recordExtra(match, extraType, additionalRuns, netHit, deviceId = myDeviceId)
        }
    }

    fun recordWicket(
        wicketType: WicketType,
        fielderId: String?,
        runsCompleted: Int,
        whoIsOutId: String?,
        nextBatterId: String?,
        extraType: ExtraType = ExtraType.NONE
    ) {
        if (!canMutateActiveMatch()) return
        if (soundEnabled.value) playWicketTone()
        mutateActiveMatch(checkEndOfOver = true) { match ->
            ScoringEngine.recordWicket(
                match = match,
                wicketType = wicketType,
                fielderId = fielderId,
                runsCompleted = runsCompleted,
                whoIsOutId = whoIsOutId,
                nextBatterId = nextBatterId,
                extraType = extraType,
                deviceId = myDeviceId
            )
        }
    }

    fun undoLastBall() {
        if (!canMutateActiveMatch()) return
        _showEndOfOverForOverNumber.value = null
        mutateActiveMatch(checkEndOfOver = false) { match ->
            ScoringEngine.undoLastBall(match)
        }
    }

    fun editBall(
        seq: Int,
        runsBat: Int,
        extraType: ExtraType,
        extraRuns: Int,
        netHit: Boolean,
        wicket: WicketInfo?,
        nextBatterId: String?
    ) {
        if (!canMutateActiveMatch()) return
        mutateActiveMatch(checkEndOfOver = false) { match ->
            ScoringEngine.editBall(match, seq, runsBat, extraType, extraRuns, netHit, wicket, nextBatterId)
        }
    }

    fun swapStrike() {
        if (!canMutateActiveMatch()) return
        mutateActiveMatch(checkEndOfOver = false) { match ->
            ScoringEngine.swapStrike(match)
        }
    }

    fun changeBowler(bowlerId: String) {
        if (!canMutateActiveMatch()) return
        _showEndOfOverForOverNumber.value = null
        mutateActiveMatch(checkEndOfOver = false) { match ->
            ScoringEngine.changeBowler(match, bowlerId)
        }
    }

    fun addPlayersToTeam(teamId: String, playerNames: List<String>) {
        if (!canMutateActiveMatch()) return
        val cleaned = playerNames.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return
        val matchBefore = activeMatch.value ?: return
        val teamName = when (teamId) {
            matchBefore.teamA.id -> matchBefore.teamA.name
            matchBefore.teamB.id -> matchBefore.teamB.name
            else -> "Team"
        }
        mutateActiveMatch(checkEndOfOver = false) { match ->
            ScoringEngine.addPlayersToTeam(match, teamId, cleaned)
        }
        _snackbarMessage.value = if (cleaned.size == 1) {
            "${cleaned.first()} joined $teamName"
        } else {
            "${cleaned.size} players joined $teamName"
        }
    }

    fun recordWicketWithNewBatter(
        wicketType: WicketType,
        fielderId: String?,
        runsCompleted: Int,
        whoIsOutId: String?,
        nextBatterId: String?,
        newBatterName: String?,
        extraType: ExtraType = ExtraType.NONE
    ) {
        if (!canMutateActiveMatch()) return
        if (soundEnabled.value) playWicketTone()
        val trimmedNew = newBatterName?.trim().orEmpty()
        mutateActiveMatch(checkEndOfOver = true) { match ->
            if (trimmedNew.isNotEmpty()) {
                val current = ScoringEngine.compute(match).currentInnings
                ScoringEngine.addPlayersAndRecordWicket(
                    match = match,
                    teamId = current.battingTeam.id,
                    newPlayerNames = listOf(trimmedNew),
                    wicketType = wicketType,
                    fielderId = fielderId,
                    runsCompleted = runsCompleted,
                    whoIsOutId = whoIsOutId,
                    explicitNextBatterId = nextBatterId,
                    extraType = extraType,
                    deviceId = myDeviceId
                )
            } else {
                ScoringEngine.recordWicket(
                    match = match,
                    wicketType = wicketType,
                    fielderId = fielderId,
                    runsCompleted = runsCompleted,
                    whoIsOutId = whoIsOutId,
                    nextBatterId = nextBatterId,
                    extraType = extraType,
                    deviceId = myDeviceId
                )
            }
        }
    }

    fun startSecondInnings(strikerId: String? = null, nonStrikerId: String? = null, bowlerId: String? = null) {
        if (!canMutateActiveMatch()) return
        _showEndOfOverForOverNumber.value = null
        mutateActiveMatch(checkEndOfOver = false) { match ->
            ScoringEngine.startSecondInnings(match, strikerId, nonStrikerId, bowlerId)
        }
    }

    fun startSuperOver() {
        if (!canMutateActiveMatch()) return
        _showEndOfOverForOverNumber.value = null
        mutateActiveMatch(checkEndOfOver = false) { match ->
            ScoringEngine.startSuperOver(match)
        }
    }

    fun startNextSuperOverInnings() {
        if (!canMutateActiveMatch()) return
        _showEndOfOverForOverNumber.value = null
        mutateActiveMatch(checkEndOfOver = false) { match ->
            ScoringEngine.startNextSuperOverInnings(match)
        }
    }

    fun endInningsManually() {
        if (!canMutateActiveMatch()) return
        mutateActiveMatch(checkEndOfOver = false) { match ->
            ScoringEngine.endCurrentInningsManually(match)
        }
    }

    fun endMatchManually() {
        if (!canMutateActiveMatch()) return
        mutateActiveMatch(checkEndOfOver = false) { match ->
            ScoringEngine.endMatchManually(match)
        }
    }

    fun deleteMatch(matchId: String) {
        viewModelScope.launch {
            localRepo.deleteMatch(matchId)
            if (_activeMatchId.value == matchId) {
                _activeMatchId.value = null
            }
        }
    }

    private fun canMutateActiveMatch(): Boolean {
        val sess = syncSession.value
        if (sess.isActive && !sess.canScoreHere) {
            _snackbarMessage.value = "Locked by ${sess.activeScorerName}. Request scorer control to edit."
            return false
        }
        return true
    }

    private fun mutateActiveMatch(checkEndOfOver: Boolean, transform: (Match) -> Match) {
        val current = activeMatch.value ?: return
        val beforeComputed = ScoringEngine.compute(current).currentInnings
        val updated = transform(current)
        val afterComputed = ScoringEngine.compute(updated).currentInnings

        if (checkEndOfOver &&
            afterComputed.needsNextBowler &&
            !beforeComputed.needsNextBowler &&
            !afterComputed.isCompleted &&
            updated.status == MatchStatus.IN_PROGRESS
        ) {
            _showEndOfOverForOverNumber.value = afterComputed.overs.lastOrNull()?.overNumber
        }

        if (_remoteViewingMatch.value != null) {
            _remoteViewingMatch.value = updated
        }

        viewModelScope.launch {
            localRepo.saveMatch(updated)
            if (syncSession.value.isActive) {
                syncCoordinator.publishMatchUpdate(updated)
            }
            firestoreRepo.syncMatchToCloud(updated)
        }
    }

    // Live Sync actions
    fun startHostingLiveMatch(enableWifi: Boolean, enableBluetooth: Boolean, enableCloud: Boolean) {
        val match = activeMatch.value ?: return
        syncCoordinator.startHosting(
            match = match,
            deviceId = currentUserId,
            deviceName = deviceName.value,
            hostName = currentUserDisplayName,
            enableWifi = enableWifi,
            enableBluetooth = enableBluetooth,
            enableCloud = enableCloud
        )
    }

    fun startDiscovery() {
        syncCoordinator.wifiTransport.startDiscovery()
        syncCoordinator.bluetoothTransport.refreshPairedAndScan()
    }

    fun stopDiscovery() {
        syncCoordinator.wifiTransport.stopDiscovery()
    }

    fun joinCloudRoom(roomCode: String, asCoScorer: Boolean, onJoined: () -> Unit) {
        syncCoordinator.joinCloudRoom(
            roomCode = roomCode,
            deviceId = currentUserId,
            deviceName = deviceName.value,
            asCoScorer = asCoScorer,
            onJoined = { match ->
                _remoteViewingMatch.value = match
                _activeMatchId.value = match.id
                viewModelScope.launch { localRepo.saveMatch(match) }
                onJoined()
            },
            onFailure = { msg -> _snackbarMessage.value = msg }
        )
    }

    fun joinWifiRoom(host: String, port: Int, roomCode: String, asCoScorer: Boolean, onJoined: () -> Unit) {
        syncCoordinator.joinWifiRoom(
            hostAddress = host,
            port = port,
            roomCode = roomCode,
            deviceId = currentUserId,
            deviceName = deviceName.value,
            asCoScorer = asCoScorer,
            onJoined = onJoined,
            onFailure = { msg -> _snackbarMessage.value = msg }
        )
    }

    fun joinBluetoothDevice(address: String, remoteName: String, asCoScorer: Boolean, onJoined: () -> Unit) {
        syncCoordinator.joinBluetoothDevice(
            address = address,
            deviceNameRemote = remoteName,
            deviceId = currentUserId,
            deviceName = deviceName.value,
            asCoScorer = asCoScorer,
            onJoined = onJoined,
            onFailure = { msg -> _snackbarMessage.value = msg }
        )
    }

    private fun playBoundaryTone(isSix: Boolean) {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60)
            tg.startTone(if (isSix) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, 120)
        }
    }

    private fun playWicketTone() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
            tg.startTone(ToneGenerator.TONE_PROP_NACK, 200)
        }
    }

    override fun onCleared() {
        super.onCleared()
        syncCoordinator.stopSession()
    }

    companion object {
        private const val TAG = "BoxCricketVM"

        fun create(
            context: Context,
            userId: String,
            displayName: String
        ): BoxCricketViewModel {
            val appCtx = context.applicationContext
            val db = BoxCricketDatabase.getInstance(appCtx)
            val localRepo = LocalMatchRepository(db.matchDao())
            val firestoreRepo = FirestoreRepository(appCtx)
            val prefsRepo = UserPreferencesRepository(appCtx)
            val scope = kotlinx.coroutines.CoroutineScope(
                kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate
            )
            val sync = LiveSyncCoordinator(appCtx, firestoreRepo, scope)
            return BoxCricketViewModel(
                localRepo = localRepo,
                firestoreRepo = firestoreRepo,
                prefsRepo = prefsRepo,
                syncCoordinator = sync,
                currentUserId = userId,
                currentUserDisplayName = displayName
            )
        }
    }
}
