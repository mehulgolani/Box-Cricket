package com.example.sync

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

enum class SyncTransportType(val label: String) {
    CLOUD("Cloud"),
    WIFI_LAN("Wi-Fi"),
    BLUETOOTH("Bluetooth")
}

enum class SyncRole(val label: String) {
    SCORER("Scorer"),
    CO_SCORER("Co-Scorer"),
    VIEWER("Viewer")
}

@JsonClass(generateAdapter = true)
data class ConnectedPeer(
    val deviceId: String,
    val displayName: String,
    val role: SyncRole,
    val transport: SyncTransportType
)

data class DiscoveredWifiRoom(
    val roomCode: String,
    val serviceName: String,
    val hostAddress: String,
    val port: Int
)

data class DiscoveredBluetoothDevice(
    val name: String,
    val address: String,
    val isPaired: Boolean
)

enum class PacketType {
    HELLO,
    STATE_SYNC,
    REQUEST_CONTROL,
    GRANT_CONTROL,
    ALLOW_CO_SCORING
}

@JsonClass(generateAdapter = true)
data class SyncEnvelope(
    val type: PacketType,
    val roomCode: String = "",
    val senderDeviceId: String = "",
    val senderName: String = "",
    val senderRole: SyncRole = SyncRole.VIEWER,
    val activeScorerDeviceId: String = "",
    val activeScorerName: String = "",
    val allowCoScoring: Boolean = false,
    val peers: List<ConnectedPeer> = emptyList(),
    val matchJson: String? = null
)

object SyncJsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(SyncEnvelope::class.java)

    fun encode(envelope: SyncEnvelope): String = adapter.toJson(envelope)

    fun decode(line: String): SyncEnvelope? = runCatching { adapter.fromJson(line) }.getOrNull()
}

data class SyncSessionState(
    val isActive: Boolean = false,
    val isHost: Boolean = false,
    val roomCode: String = "",
    val wifiEndpoint: String? = null,
    val bluetoothReady: Boolean = false,
    val cloudActive: Boolean = false,
    val activeTransports: Set<SyncTransportType> = emptySet(),
    val myDeviceId: String = "",
    val myDeviceName: String = "",
    val myRole: SyncRole = SyncRole.SCORER,
    val allowCoScoring: Boolean = false,
    val activeScorerDeviceId: String = "",
    val activeScorerName: String = "",
    val peers: List<ConnectedPeer> = emptyList(),
    val statusMessage: String = "Offline"
) {
    val canScoreHere: Boolean
        get() = !isActive || activeScorerDeviceId == myDeviceId
}
