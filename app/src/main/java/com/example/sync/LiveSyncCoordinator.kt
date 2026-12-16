package com.example.sync

import android.content.Context
import com.example.data.local.MatchJsonSerializer
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.LiveRoomDoc
import com.example.domain.model.Match
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class LiveSyncCoordinator(
    private val context: Context,
    private val firestoreRepository: FirestoreRepository,
    private val scope: CoroutineScope
) {
    val wifiTransport = WifiLanSyncTransport(context, scope)
    val bluetoothTransport = BluetoothSyncTransport(context, scope)

    private val _session = MutableStateFlow(SyncSessionState())
    val session: StateFlow<SyncSessionState> = _session.asStateFlow()

    private val _remoteMatchUpdates = MutableSharedFlow<Match>(extraBufferCapacity = 16)
    val remoteMatchUpdates: SharedFlow<Match> = _remoteMatchUpdates.asSharedFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private var currentHostMatch: Match? = null
    private var cloudObserverJob: Job? = null
    private var offlineQueuedMatch: Match? = null

    init {
        scope.launch {
            wifiTransport.incomingPackets.collect { packet ->
                handleIncomingP2pPacket(packet, SyncTransportType.WIFI_LAN)
            }
        }
        scope.launch {
            bluetoothTransport.incomingPackets.collect { packet ->
                handleIncomingP2pPacket(packet, SyncTransportType.BLUETOOTH)
            }
        }
    }

    fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars.random() }.joinToString("")
    }

    fun startHosting(
        match: Match,
        deviceId: String,
        deviceName: String,
        hostName: String,
        enableWifi: Boolean = true,
        enableBluetooth: Boolean = true,
        enableCloud: Boolean = true
    ) {
        stopSession()
        currentHostMatch = match
        val code = generateRoomCode()
        val hostPeer = ConnectedPeer(
            deviceId = deviceId,
            displayName = deviceName,
            role = SyncRole.SCORER,
            transport = if (enableCloud) SyncTransportType.CLOUD else SyncTransportType.WIFI_LAN
        )
        val transports = linkedSetOf<SyncTransportType>()
        _session.value = SyncSessionState(
            isActive = true,
            isHost = true,
            roomCode = code,
            myDeviceId = deviceId,
            myDeviceName = deviceName,
            myRole = SyncRole.SCORER,
            allowCoScoring = false,
            activeScorerDeviceId = deviceId,
            activeScorerName = deviceName,
            peers = listOf(hostPeer),
            statusMessage = "Hosting room $code"
        )

        if (enableWifi) {
            wifiTransport.startHost(code) { endpoint ->
                if (endpoint != null) {
                    transports.add(SyncTransportType.WIFI_LAN)
                    _session.value = _session.value.copy(
                        wifiEndpoint = endpoint,
                        activeTransports = transports.toSet()
                    )
                }
            }
        }

        if (enableBluetooth) {
            bluetoothTransport.startHostServer { ready ->
                if (ready) {
                    transports.add(SyncTransportType.BLUETOOTH)
                    _session.value = _session.value.copy(
                        bluetoothReady = true,
                        activeTransports = transports.toSet()
                    )
                }
            }
        }

        if (enableCloud) {
            scope.launch {
                val res = firestoreRepository.createLiveRoom(code, match, hostName)
                if (res.isSuccess) {
                    transports.add(SyncTransportType.CLOUD)
                    _session.value = _session.value.copy(
                        cloudActive = true,
                        activeTransports = transports.toSet(),
                        statusMessage = "Live on Cloud + P2P ($code)"
                    )
                    observeCloudRoom(code, isHost = true)
                } else {
                    _session.value = _session.value.copy(
                        statusMessage = "Local P2P active ($code)"
                    )
                }
            }
        }
    }

    fun joinCloudRoom(
        roomCode: String,
        deviceId: String,
        deviceName: String,
        asCoScorer: Boolean,
        onJoined: (Match) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val code = roomCode.uppercase().trim()
        scope.launch {
            val res = firestoreRepository.joinLiveRoom(code, deviceName, asCoScorer)
            res.onSuccess { doc ->
                val match = firestoreRepository.roomDocToMatch(doc)
                currentHostMatch = match
                _session.value = SyncSessionState(
                    isActive = true,
                    isHost = false,
                    roomCode = code,
                    cloudActive = true,
                    activeTransports = setOf(SyncTransportType.CLOUD),
                    myDeviceId = deviceId,
                    myDeviceName = deviceName,
                    myRole = if (asCoScorer) SyncRole.CO_SCORER else SyncRole.VIEWER,
                    allowCoScoring = doc.allowCoScoring,
                    activeScorerDeviceId = doc.activeScorerUid,
                    activeScorerName = doc.activeScorerName,
                    peers = parseFirestorePeers(doc),
                    statusMessage = "Connected to Cloud Room $code"
                )
                observeCloudRoom(code, isHost = false)
                onJoined(match)
            }.onFailure { err ->
                onFailure(err.localizedMessage ?: "Could not join room $code")
            }
        }
    }

    fun joinWifiRoom(
        hostAddress: String,
        port: Int,
        roomCode: String,
        deviceId: String,
        deviceName: String,
        asCoScorer: Boolean,
        onJoined: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        stopSession()
        val role = if (asCoScorer) SyncRole.CO_SCORER else SyncRole.VIEWER
        _session.value = SyncSessionState(
            isActive = true,
            isHost = false,
            roomCode = roomCode,
            wifiEndpoint = "$hostAddress:$port",
            activeTransports = setOf(SyncTransportType.WIFI_LAN),
            myDeviceId = deviceId,
            myDeviceName = deviceName,
            myRole = role,
            statusMessage = "Connecting to Wi-Fi host..."
        )
        val hello = SyncEnvelope(
            type = PacketType.HELLO,
            roomCode = roomCode,
            senderDeviceId = deviceId,
            senderName = deviceName,
            senderRole = role
        )
        wifiTransport.connectToHost(
            hostAddress = hostAddress,
            port = port,
            helloEnvelope = hello,
            onConnected = {
                _session.value = _session.value.copy(statusMessage = "Synced via Wi-Fi")
                onJoined()
            },
            onError = { err ->
                _session.value = SyncSessionState()
                onFailure(err)
            }
        )
    }

    fun joinBluetoothDevice(
        address: String,
        deviceNameRemote: String,
        deviceId: String,
        deviceName: String,
        asCoScorer: Boolean,
        onJoined: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        stopSession()
        val role = if (asCoScorer) SyncRole.CO_SCORER else SyncRole.VIEWER
        _session.value = SyncSessionState(
            isActive = true,
            isHost = false,
            bluetoothReady = true,
            activeTransports = setOf(SyncTransportType.BLUETOOTH),
            myDeviceId = deviceId,
            myDeviceName = deviceName,
            myRole = role,
            statusMessage = "Connecting to $deviceNameRemote..."
        )
        val hello = SyncEnvelope(
            type = PacketType.HELLO,
            senderDeviceId = deviceId,
            senderName = deviceName,
            senderRole = role
        )
        bluetoothTransport.connectToDevice(
            address = address,
            helloEnvelope = hello,
            onConnected = {
                _session.value = _session.value.copy(statusMessage = "Synced via Bluetooth")
                onJoined()
            },
            onError = { err ->
                _session.value = SyncSessionState()
                onFailure(err)
            }
        )
    }

    fun publishMatchUpdate(match: Match) {
        currentHostMatch = match
        val sess = _session.value
        if (!sess.isActive) return

        val envelope = SyncEnvelope(
            type = PacketType.STATE_SYNC,
            roomCode = sess.roomCode,
            senderDeviceId = sess.myDeviceId,
            senderName = sess.myDeviceName,
            senderRole = sess.myRole,
            activeScorerDeviceId = sess.activeScorerDeviceId,
            activeScorerName = sess.activeScorerName,
            allowCoScoring = sess.allowCoScoring,
            peers = sess.peers,
            matchJson = MatchJsonSerializer.toJson(match)
        )
        wifiTransport.broadcastOrSend(envelope)
        bluetoothTransport.broadcastOrSend(envelope)

        if (sess.cloudActive && sess.roomCode.isNotBlank()) {
            scope.launch {
                val res = firestoreRepository.pushMatchStateToLiveRoom(sess.roomCode, match)
                if (res.isFailure) {
                    offlineQueuedMatch = match
                } else {
                    offlineQueuedMatch = null
                }
            }
        }
    }

    fun setAllowCoScoring(allow: Boolean) {
        val sess = _session.value
        if (!sess.isActive || !sess.isHost) return
        val updated = sess.copy(allowCoScoring = allow)
        _session.value = updated
        val envelope = SyncEnvelope(
            type = PacketType.ALLOW_CO_SCORING,
            roomCode = updated.roomCode,
            senderDeviceId = updated.myDeviceId,
            senderName = updated.myDeviceName,
            activeScorerDeviceId = updated.activeScorerDeviceId,
            activeScorerName = updated.activeScorerName,
            allowCoScoring = allow,
            peers = updated.peers
        )
        wifiTransport.broadcastOrSend(envelope)
        bluetoothTransport.broadcastOrSend(envelope)
        if (updated.cloudActive) {
            scope.launch {
                firestoreRepository.setAllowCoScoring(updated.roomCode, allow)
            }
        }
    }

    fun requestOrClaimScorerControl() {
        val sess = _session.value
        if (!sess.isActive) return
        if (sess.isHost) {
            // Host reclaims scorer lock
            grantScorerControl(sess.myDeviceId, sess.myDeviceName)
            return
        }
        if (!sess.allowCoScoring) {
            _syncError.value = "Host has not enabled co-scoring"
            return
        }
        if (sess.cloudActive) {
            scope.launch {
                val res = firestoreRepository.claimScorerLock(sess.roomCode, sess.myDeviceName)
                if (res.isFailure) {
                    _syncError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to claim control"
                }
            }
        } else {
            val packet = SyncEnvelope(
                type = PacketType.REQUEST_CONTROL,
                roomCode = sess.roomCode,
                senderDeviceId = sess.myDeviceId,
                senderName = sess.myDeviceName,
                senderRole = SyncRole.CO_SCORER
            )
            wifiTransport.broadcastOrSend(packet)
            bluetoothTransport.broadcastOrSend(packet)
        }
    }

    fun grantScorerControl(targetDeviceId: String, targetName: String) {
        val sess = _session.value
        if (!sess.isHost) return
        val updated = sess.copy(
            activeScorerDeviceId = targetDeviceId,
            activeScorerName = targetName
        )
        _session.value = updated
        val packet = SyncEnvelope(
            type = PacketType.GRANT_CONTROL,
            roomCode = updated.roomCode,
            senderDeviceId = updated.myDeviceId,
            senderName = updated.myDeviceName,
            activeScorerDeviceId = targetDeviceId,
            activeScorerName = targetName,
            allowCoScoring = updated.allowCoScoring,
            peers = updated.peers
        )
        wifiTransport.broadcastOrSend(packet)
        bluetoothTransport.broadcastOrSend(packet)
        currentHostMatch?.let { publishMatchUpdate(it) }
    }

    private fun handleIncomingP2pPacket(packet: SyncEnvelope, transport: SyncTransportType) {
        val sess = _session.value
        when (packet.type) {
            PacketType.HELLO -> {
                if (sess.isHost) {
                    val peer = ConnectedPeer(
                        deviceId = packet.senderDeviceId,
                        displayName = packet.senderName.ifBlank { "Device" },
                        role = packet.senderRole,
                        transport = transport
                    )
                    val newPeers = sess.peers.filterNot { it.deviceId == peer.deviceId } + peer
                    _session.value = sess.copy(peers = newPeers)
                    // Send full state immediately to newly connected peer
                    currentHostMatch?.let { publishMatchUpdate(it) }
                }
            }
            PacketType.STATE_SYNC -> {
                val decodedMatch = packet.matchJson?.let { MatchJsonSerializer.fromJson(it) }
                if (decodedMatch != null) {
                    currentHostMatch = decodedMatch
                    _remoteMatchUpdates.tryEmit(decodedMatch)
                }
                if (!sess.isHost) {
                    _session.value = sess.copy(
                        roomCode = packet.roomCode.ifBlank { sess.roomCode },
                        activeScorerDeviceId = packet.activeScorerDeviceId,
                        activeScorerName = packet.activeScorerName,
                        allowCoScoring = packet.allowCoScoring,
                        peers = if (packet.peers.isNotEmpty()) packet.peers else sess.peers
                    )
                } else {
                    // Relay co-scorer update to any other connected P2P peers
                    wifiTransport.broadcastOrSend(packet)
                    bluetoothTransport.broadcastOrSend(packet)
                }
            }
            PacketType.REQUEST_CONTROL -> {
                if (sess.isHost && sess.allowCoScoring) {
                    grantScorerControl(packet.senderDeviceId, packet.senderName)
                }
            }
            PacketType.GRANT_CONTROL, PacketType.ALLOW_CO_SCORING -> {
                if (!sess.isHost) {
                    _session.value = sess.copy(
                        activeScorerDeviceId = packet.activeScorerDeviceId.ifBlank { sess.activeScorerDeviceId },
                        activeScorerName = packet.activeScorerName.ifBlank { sess.activeScorerName },
                        allowCoScoring = packet.allowCoScoring,
                        peers = if (packet.peers.isNotEmpty()) packet.peers else sess.peers
                    )
                }
            }
        }
    }

    private fun observeCloudRoom(roomCode: String, isHost: Boolean) {
        cloudObserverJob?.cancel()
        cloudObserverJob = scope.launch {
            firestoreRepository.observeLiveRoom(roomCode)
                .catch { e ->
                    _syncError.value = e.localizedMessage ?: "Cloud sync interrupted"
                }
                .collect { doc ->
                    if (doc == null) return@collect
                    val sess = _session.value
                    _session.value = sess.copy(
                        allowCoScoring = doc.allowCoScoring,
                        activeScorerDeviceId = doc.activeScorerUid,
                        activeScorerName = doc.activeScorerName,
                        peers = parseFirestorePeers(doc),
                        statusMessage = if (doc.roomStatus == "ENDED") "Room ended by host" else "Cloud Live ($roomCode)"
                    )
                    if (!isHost || doc.activeScorerUid != sess.myDeviceId) {
                        val match = firestoreRepository.roomDocToMatch(doc)
                        currentHostMatch = match
                        _remoteMatchUpdates.tryEmit(match)
                    }
                    // Flush offline queue if any
                    val queued = offlineQueuedMatch
                    if (queued != null && doc.activeScorerUid == sess.myDeviceId) {
                        offlineQueuedMatch = null
                        firestoreRepository.pushMatchStateToLiveRoom(roomCode, queued)
                    }
                }
        }
    }

    private fun parseFirestorePeers(doc: LiveRoomDoc): List<ConnectedPeer> {
        return doc.peers.map { map ->
            val roleStr = (map["role"] as? String) ?: "VIEWER"
            val role = enumValues<SyncRole>().firstOrNull { it.name == roleStr } ?: SyncRole.VIEWER
            ConnectedPeer(
                deviceId = (map["uid"] as? String).orEmpty(),
                displayName = (map["name"] as? String) ?: "Player",
                role = role,
                transport = SyncTransportType.CLOUD
            )
        }
    }

    fun clearSyncError() {
        _syncError.value = null
    }

    fun stopSession() {
        val sess = _session.value
        if (sess.isHost && sess.cloudActive && sess.roomCode.isNotBlank()) {
            scope.launch {
                firestoreRepository.endLiveRoom(sess.roomCode)
            }
        }
        cloudObserverJob?.cancel()
        cloudObserverJob = null
        wifiTransport.stopAll()
        bluetoothTransport.stopAll()
        _session.value = SyncSessionState()
    }
}
