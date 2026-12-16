package com.example.sync

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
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
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

class BluetoothSyncTransport(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private var serverSocket: BluetoothServerSocket? = null
    private var acceptJob: Job? = null
    private var clientSocket: BluetoothSocket? = null
    private var clientWriter: BufferedWriter? = null
    private var clientReadJob: Job? = null
    private var discoveryReceiver: BroadcastReceiver? = null

    private val clientWriters = CopyOnWriteArrayList<BtConnection>()

    private val _incomingPackets = MutableSharedFlow<SyncEnvelope>(extraBufferCapacity = 32)
    val incomingPackets: SharedFlow<SyncEnvelope> = _incomingPackets.asSharedFlow()

    private val _devices = MutableStateFlow<List<DiscoveredBluetoothDevice>>(emptyList())
    val devices: StateFlow<List<DiscoveredBluetoothDevice>> = _devices.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    data class BtConnection(
        val socket: BluetoothSocket,
        val writer: BufferedWriter
    )

    fun isBluetoothAvailable(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH) &&
            adapter != null
    }

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun startHostServer(onStarted: (Boolean) -> Unit) {
        stopAll()
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled || !hasConnectPermission()) {
            onStarted(false)
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                val server = btAdapter.listenUsingRfcommWithServiceRecord(SERVICE_NAME, SERVICE_UUID)
                serverSocket = server
                onStarted(true)
                acceptJob = scope.launch(Dispatchers.IO) {
                    while (true) {
                        try {
                            val socket = server.accept()
                            _isConnected.value = true
                            handleAcceptedSocket(socket)
                        } catch (e: Exception) {
                            Log.w(TAG, "BT accept stopped: ${e.message}")
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start BT server: ${e.message}")
                onStarted(false)
            }
        }
    }

    private fun handleAcceptedSocket(socket: BluetoothSocket) {
        scope.launch(Dispatchers.IO) {
            val writer = BufferedWriter(OutputStreamWriter(socket.outputStream))
            val conn = BtConnection(socket, writer)
            clientWriters.add(conn)
            try {
                val reader = BufferedReader(InputStreamReader(socket.inputStream))
                while (socket.isConnected) {
                    val line = reader.readLine() ?: break
                    val packet = SyncJsonCodec.decode(line) ?: continue
                    _incomingPackets.tryEmit(packet)
                }
            } catch (e: Exception) {
                Log.w(TAG, "BT peer disconnected: ${e.message}")
            } finally {
                clientWriters.remove(conn)
                runCatching { socket.close() }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedAndScan() {
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled || !hasConnectPermission()) return

        val paired = runCatching {
            btAdapter.bondedDevices.map { dev ->
                DiscoveredBluetoothDevice(
                    name = dev.name?.ifBlank { dev.address } ?: dev.address,
                    address = dev.address,
                    isPaired = true
                )
            }
        }.getOrDefault(emptyList())
        _devices.value = paired

        if (!hasScanPermission()) return

        unregisterDiscoveryReceiver()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == BluetoothDevice.ACTION_FOUND) {
                    @Suppress("DEPRECATION")
                    val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    if (device != null) {
                        val name = runCatching { device.name }.getOrNull()?.ifBlank { device.address }
                            ?: device.address
                        val entry = DiscoveredBluetoothDevice(
                            name = name,
                            address = device.address,
                            isPaired = false
                        )
                        val existing = _devices.value.filterNot { it.address == entry.address }
                        _devices.value = existing + entry
                    }
                }
            }
        }
        discoveryReceiver = receiver
        val filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        runCatching {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
            btAdapter.startDiscovery()
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(
        address: String,
        helloEnvelope: SyncEnvelope,
        onConnected: () -> Unit,
        onError: (String) -> Unit
    ) {
        stopClient()
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled || !hasConnectPermission()) {
            onError("Bluetooth is disabled or permission is missing")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                if (hasScanPermission() && btAdapter.isDiscovering) {
                    runCatching { btAdapter.cancelDiscovery() }
                }
                val device = btAdapter.getRemoteDevice(address)
                val socket = device.createRfcommSocketToServiceRecord(SERVICE_UUID)
                socket.connect()
                clientSocket = socket
                val writer = BufferedWriter(OutputStreamWriter(socket.outputStream))
                clientWriter = writer
                _isConnected.value = true

                sendRawLine(writer, SyncJsonCodec.encode(helloEnvelope))
                onConnected()

                clientReadJob = scope.launch(Dispatchers.IO) {
                    try {
                        val reader = BufferedReader(InputStreamReader(socket.inputStream))
                        while (socket.isConnected) {
                            val line = reader.readLine() ?: break
                            val packet = SyncJsonCodec.decode(line) ?: continue
                            _incomingPackets.tryEmit(packet)
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "BT host connection closed: ${e.message}")
                    } finally {
                        _isConnected.value = false
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "BT connect failed", e)
                _isConnected.value = false
                onError(e.localizedMessage ?: "Unable to connect via Bluetooth")
            }
        }
    }

    fun broadcastOrSend(envelope: SyncEnvelope) {
        val line = SyncJsonCodec.encode(envelope)
        scope.launch(Dispatchers.IO) {
            for (conn in clientWriters) {
                if (!sendRawLine(conn.writer, line)) {
                    clientWriters.remove(conn)
                }
            }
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
        } catch (_: Exception) {
            false
        }
    }

    private fun unregisterDiscoveryReceiver() {
        discoveryReceiver?.let {
            runCatching { context.unregisterReceiver(it) }
        }
        discoveryReceiver = null
    }

    fun stopClient() {
        clientReadJob?.cancel()
        clientReadJob = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientWriter = null
        _isConnected.value = false
    }

    @SuppressLint("MissingPermission")
    fun stopAll() {
        unregisterDiscoveryReceiver()
        if (hasScanPermission()) {
            runCatching {
                if (adapter?.isDiscovering == true) adapter?.cancelDiscovery()
            }
        }
        stopClient()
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

    companion object {
        private const val TAG = "BluetoothSync"
        private const val SERVICE_NAME = "BoxCricketSync"
        val SERVICE_UUID: UUID = UUID.fromString("8e2c4a90-7d1e-4b35-a9f8-6c1234567890")
    }
}
