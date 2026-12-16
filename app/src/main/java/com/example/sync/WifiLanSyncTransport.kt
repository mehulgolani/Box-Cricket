package com.example.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList

class WifiLanSyncTransport(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val nsdManager: NsdManager? =
        context.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var clientReadJob: Job? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val clientWriters = CopyOnWriteArrayList<ClientConnection>()

    private val _incomingPackets = MutableSharedFlow<SyncEnvelope>(extraBufferCapacity = 32)
    val incomingPackets: SharedFlow<SyncEnvelope> = _incomingPackets.asSharedFlow()

    private val _discoveredRooms = MutableStateFlow<List<DiscoveredWifiRoom>>(emptyList())
    val discoveredRooms: StateFlow<List<DiscoveredWifiRoom>> = _discoveredRooms.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    data class ClientConnection(
        val socket: Socket,
        val writer: BufferedWriter,
        var deviceId: String = ""
    )

    fun startHost(roomCode: String, onEndpointReady: (String?) -> Unit) {
        stopAll()
        scope.launch(Dispatchers.IO) {
            try {
                val server = ServerSocket(0)
                serverSocket = server
                val port = server.localPort
                val localIp = findLocalIpv4Address()
                val endpoint = if (localIp != null) "$localIp:$port" else "Port $port"
                onEndpointReady(endpoint)
                _isConnected.value = true

                registerNsdService(roomCode, port)

                acceptJob = scope.launch(Dispatchers.IO) {
                    while (!server.isClosed) {
                        try {
                            val socket = server.accept()
                            handleAcceptedClient(socket)
                        } catch (e: Exception) {
                            if (!server.isClosed) {
                                Log.w(TAG, "Wi-Fi accept loop error: ${e.message}")
                            }
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start Wi-Fi host server", e)
                onEndpointReady(null)
            }
        }
    }

    private fun handleAcceptedClient(socket: Socket) {
        scope.launch(Dispatchers.IO) {
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
            val conn = ClientConnection(socket, writer)
            clientWriters.add(conn)
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                while (!socket.isClosed) {
                    val line = reader.readLine() ?: break
                    val packet = SyncJsonCodec.decode(line) ?: continue
                    if (packet.senderDeviceId.isNotBlank()) {
                        conn.deviceId = packet.senderDeviceId
                    }
                    _incomingPackets.tryEmit(packet)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Wi-Fi client disconnected: ${e.message}")
            } finally {
                clientWriters.remove(conn)
                runCatching { socket.close() }
            }
        }
    }

    fun connectToHost(
        hostAddress: String,
        port: Int,
        helloEnvelope: SyncEnvelope,
        onConnected: () -> Unit,
        onError: (String) -> Unit
    ) {
        stopClient()
        scope.launch(Dispatchers.IO) {
            try {
                val socket = Socket(hostAddress, port)
                clientSocket = socket
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
                clientWriter = writer
                _isConnected.value = true

                sendRawLine(writer, SyncJsonCodec.encode(helloEnvelope))
                onConnected()

                clientReadJob = scope.launch(Dispatchers.IO) {
                    try {
                        val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                        while (!socket.isClosed) {
                            val line = reader.readLine() ?: break
                            val packet = SyncJsonCodec.decode(line) ?: continue
                            _incomingPackets.tryEmit(packet)
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Wi-Fi host connection closed: ${e.message}")
                    } finally {
                        _isConnected.value = false
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Wi-Fi connect failed", e)
                _isConnected.value = false
                onError(e.localizedMessage ?: "Unable to connect over Wi-Fi")
            }
        }
    }

    fun broadcastOrSend(envelope: SyncEnvelope) {
        val line = SyncJsonCodec.encode(envelope)
        scope.launch(Dispatchers.IO) {
            // Host -> all connected clients
            for (conn in clientWriters) {
                if (!sendRawLine(conn.writer, line)) {
                    clientWriters.remove(conn)
                }
            }
            // Client -> host
            clientWriter?.let { w ->
                sendRawLine(w, line)
            }
        }
    }

    private fun sendRawLine(writer: BufferedWriter, line: String): Boolean {
        return try {
            synchronized(writer) {
                writer.write(line)
                writer.newLine()
                writer.flush()
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun startDiscovery() {
        val mgr = nsdManager ?: return
        stopDiscovery()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType.contains("_boxcricket")) {
                    @Suppress("DEPRECATION")
                    mgr.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val host = serviceInfo.host?.hostAddress ?: return
                            val port = serviceInfo.port
                            val code = serviceInfo.serviceName.removePrefix("BC_").take(6)
                            val room = DiscoveredWifiRoom(
                                roomCode = code,
                                serviceName = serviceInfo.serviceName,
                                hostAddress = host,
                                port = port
                            )
                            val current = _discoveredRooms.value.filterNot {
                                it.hostAddress == host && it.port == port
                            }
                            _discoveredRooms.value = current + room
                        }
                    })
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _discoveredRooms.value = _discoveredRooms.value.filterNot {
                    it.serviceName == service.serviceName
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { mgr.stopServiceDiscovery(this) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { mgr.stopServiceDiscovery(this) }
            }
        }
        discoveryListener = listener
        runCatching {
            mgr.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopDiscovery() {
        val mgr = nsdManager ?: return
        discoveryListener?.let {
            runCatching { mgr.stopServiceDiscovery(it) }
        }
        discoveryListener = null
    }

    private fun registerNsdService(roomCode: String, port: Int) {
        val mgr = nsdManager ?: return
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "BC_${roomCode.uppercase()}"
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        runCatching {
            mgr.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopClient() {
        clientReadJob?.cancel()
        clientReadJob = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientWriter = null
        _isConnected.value = false
    }

    fun stopAll() {
        stopDiscovery()
        stopClient()
        registrationListener?.let { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        registrationListener = null
        acceptJob?.cancel()
        acceptJob = null
        for (conn in clientWriters) {
            runCatching { conn.socket.close() }
        }
        clientWriters.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        _isConnected.value = false
    }

    private fun findLocalIpv4Address(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress
                        if (!host.isNullOrBlank()) return host
                    }
                }
            }
            null
        }.getOrNull()
    }

    companion object {
        private const val TAG = "WifiLanSync"
        private const val SERVICE_TYPE = "_boxcricket._tcp."
    }
}
