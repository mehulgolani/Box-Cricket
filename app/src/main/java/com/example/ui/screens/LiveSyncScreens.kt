package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.sync.DiscoveredBluetoothDevice
import com.example.sync.DiscoveredWifiRoom
import com.example.sync.SyncRole
import com.example.sync.SyncSessionState
import com.example.ui.BoxCricketViewModel
import com.example.ui.components.QrCodeCard
import com.example.ui.theme.LocalBoxCricketColors

private fun requiredNearbyPermissions(includeWifi: Boolean, includeBluetooth: Boolean): Array<String> {
    val perms = linkedSetOf<String>()
    if (includeWifi && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        perms.add(Manifest.permission.NEARBY_WIFI_DEVICES)
    }
    if (includeBluetooth) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
            perms.add(Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    return perms.toTypedArray()
}

private fun hasAllPermissions(context: android.content.Context, perms: Array<String>): Boolean {
    return perms.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostLiveSyncScreen(
    viewModel: BoxCricketViewModel,
    syncSession: SyncSessionState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val customColors = LocalBoxCricketColors.current

    var enableCloud by remember { mutableStateOf(true) }
    var enableWifi by remember { mutableStateOf(true) }
    var enableBluetooth by remember { mutableStateOf(true) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.startHostingLiveMatch(
            enableWifi = enableWifi,
            enableBluetooth = enableBluetooth,
            enableCloud = enableCloud
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Share Live Match", style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!syncSession.isActive) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text("Choose Sync Transports", style = MaterialTheme.typography.titleMedium)
                            TransportToggleRow(
                                icon = Icons.Outlined.Cloud,
                                title = "Cloud Room Code",
                                subtitle = "Real-time sync over internet with 6-char code",
                                checked = enableCloud,
                                onCheckedChange = { enableCloud = it }
                            )
                            TransportToggleRow(
                                icon = Icons.Outlined.Wifi,
                                title = "Local Wi-Fi / Hotspot",
                                subtitle = "Sub-second LAN sync on same Wi-Fi network",
                                checked = enableWifi,
                                onCheckedChange = { enableWifi = it }
                            )
                            TransportToggleRow(
                                icon = Icons.Outlined.Bluetooth,
                                title = "Bluetooth P2P",
                                subtitle = "Offline phone-to-phone sync without internet",
                                checked = enableBluetooth,
                                onCheckedChange = { enableBluetooth = it }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val needed = requiredNearbyPermissions(enableWifi, enableBluetooth)
                            if (needed.isNotEmpty() && !hasAllPermissions(context, needed)) {
                                permLauncher.launch(needed)
                            } else {
                                viewModel.startHostingLiveMatch(enableWifi, enableBluetooth, enableCloud)
                            }
                        },
                        enabled = enableCloud || enableWifi || enableBluetooth,
                        colors = ButtonDefaults.buttonColors(containerColor = customColors.emerald),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("start_live_sync_button")
                    ) {
                        Icon(Icons.Outlined.WifiTethering, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start Live Sharing", fontWeight = FontWeight.Bold)
                    }
                } else {
                    // Active Host Session Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val qrPayload = "boxcricket://join?code=${syncSession.roomCode}" +
                                (syncSession.wifiEndpoint?.let { "&wifi=$it" } ?: "")
                            QrCodeCard(payload = qrPayload)

                            Text(
                                text = "ROOM CODE",
                                style = MaterialTheme.typography.labelMedium,
                                color = customColors.muted
                            )
                            Text(
                                text = syncSession.roomCode,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 6.sp,
                                color = customColors.emerald,
                                modifier = Modifier.testTag("host_room_code_text")
                            )
                            Text(
                                text = syncSession.statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = customColors.blue,
                                textAlign = TextAlign.Center
                            )
                            if (syncSession.wifiEndpoint != null) {
                                Surface(
                                    color = customColors.surfaceElevated,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = "Wi-Fi Endpoint: ${syncSession.wifiEndpoint}",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Co-Scoring & Scorer Lock Controls
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Allow Co-Scoring", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "One active scorer at a time; co-scorers can request control",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = customColors.muted
                                    )
                                }
                                Switch(
                                    checked = syncSession.allowCoScoring,
                                    onCheckedChange = { viewModel.syncCoordinator.setAllowCoScoring(it) }
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                            Text(
                                text = "Connected Devices (${syncSession.peers.size})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            syncSession.peers.forEach { peer ->
                                val isActiveScorer = peer.deviceId == syncSession.activeScorerDeviceId
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(if (isActiveScorer) customColors.emerald else customColors.blue)
                                        )
                                        Column {
                                            Text(
                                                text = peer.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "${peer.role.label} • ${peer.transport.label}" +
                                                    if (isActiveScorer) " • Active Lock" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isActiveScorer) customColors.emerald else customColors.muted
                                            )
                                        }
                                    }
                                    if (syncSession.isHost && !isActiveScorer && syncSession.allowCoScoring) {
                                        TextButton(
                                            onClick = {
                                                viewModel.syncCoordinator.grantScorerControl(peer.deviceId, peer.displayName)
                                            }
                                        ) {
                                            Text("Pass Lock")
                                        }
                                    }
                                }
                            }

                            if (syncSession.isHost && !syncSession.canScoreHere) {
                                OutlinedButton(
                                    onClick = { viewModel.syncCoordinator.requestOrClaimScorerControl() },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Reclaim Scorer Lock")
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.syncCoordinator.stopSession() },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("stop_sharing_button")
                    ) {
                        Text("Stop Sharing", color = customColors.red, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinLiveMatchScreen(
    viewModel: BoxCricketViewModel,
    discoveredWifiRooms: List<DiscoveredWifiRoom>,
    discoveredBtDevices: List<DiscoveredBluetoothDevice>,
    snackbarMessage: String?,
    onBack: () -> Unit,
    onJoinedNavigateToMatch: () -> Unit
) {
    val context = LocalContext.current
    val customColors = LocalBoxCricketColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    var roomCodeInput by remember { mutableStateOf("") }
    var manualEndpoint by remember { mutableStateOf("") }
    var joinAsCoScorer by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.startDiscovery()
    }

    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(Unit) {
        val needed = requiredNearbyPermissions(includeWifi = true, includeBluetooth = true)
        if (needed.isEmpty() || hasAllPermissions(context, needed)) {
            viewModel.startDiscovery()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopDiscovery() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Join Live Match", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(
                        onClick = {
                            val needed = requiredNearbyPermissions(includeWifi = true, includeBluetooth = true)
                            if (needed.isNotEmpty() && !hasAllPermissions(context, needed)) {
                                permLauncher.launch(needed)
                            } else {
                                viewModel.startDiscovery()
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Scan Nearby Devices")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Role Selection
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Join As", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChip(
                                selected = !joinAsCoScorer,
                                onClick = { joinAsCoScorer = false },
                                label = { Text("Viewer (Read-only)") }
                            )
                            FilterChip(
                                selected = joinAsCoScorer,
                                onClick = { joinAsCoScorer = true },
                                label = { Text("Co-Scorer") }
                            )
                        }
                    }
                }

                // Cloud Room Code Join
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Cloud, contentDescription = null, tint = customColors.emerald)
                            Text("Cloud Room Code or QR Link", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = roomCodeInput,
                            onValueChange = { raw ->
                                // Support pasting full QR URI e.g. boxcricket://join?code=ABC123
                                val extracted = if (raw.contains("code=")) {
                                    raw.substringAfter("code=").substringBefore("&").uppercase().take(6)
                                } else {
                                    raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                                }
                                roomCodeInput = extracted
                            },
                            label = { Text("6-character Room Code") },
                            placeholder = { Text("e.g. K7F9Q2") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_room_code_input")
                        )
                        Button(
                            onClick = {
                                viewModel.joinCloudRoom(
                                    roomCode = roomCodeInput,
                                    asCoScorer = joinAsCoScorer,
                                    onJoined = onJoinedNavigateToMatch
                                )
                            },
                            enabled = roomCodeInput.length >= 4,
                            colors = ButtonDefaults.buttonColors(containerColor = customColors.emerald),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("join_cloud_room_button")
                        ) {
                            Text("Join Cloud Room", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Wi-Fi LAN Rooms + Manual IP:Port
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Wifi, contentDescription = null, tint = customColors.blue)
                                Text("Nearby Wi-Fi Matches", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(
                                onClick = {
                                    val needed = requiredNearbyPermissions(includeWifi = true, includeBluetooth = true)
                                    if (needed.isNotEmpty() && !hasAllPermissions(context, needed)) {
                                        permLauncher.launch(needed)
                                    } else {
                                        viewModel.startDiscovery()
                                    }
                                }
                            ) {
                                Text("Scan")
                            }
                        }

                        if (discoveredWifiRooms.isEmpty()) {
                            Text(
                                text = "No nearby Wi-Fi hosts discovered yet. Both phones must share the same Wi-Fi or hotspot.",
                                style = MaterialTheme.typography.bodySmall,
                                color = customColors.muted
                            )
                        } else {
                            discoveredWifiRooms.forEach { room ->
                                Surface(
                                    color = customColors.surfaceElevated,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            viewModel.joinWifiRoom(
                                                host = room.hostAddress,
                                                port = room.port,
                                                roomCode = room.roomCode,
                                                asCoScorer = joinAsCoScorer,
                                                onJoined = onJoinedNavigateToMatch
                                            )
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("Room ${room.roomCode}", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${room.hostAddress}:${room.port}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = customColors.muted
                                            )
                                        }
                                        Text("Connect", color = customColors.blue, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualEndpoint,
                                onValueChange = { manualEndpoint = it },
                                label = { Text("Direct Wi-Fi IP:Port") },
                                placeholder = { Text("192.168.1.10:42311") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val parts = manualEndpoint.trim().split(":")
                                    val host = parts.getOrNull(0).orEmpty()
                                    val port = parts.getOrNull(1)?.toIntOrNull()
                                    if (host.isNotBlank() && port != null) {
                                        viewModel.joinWifiRoom(
                                            host = host,
                                            port = port,
                                            roomCode = roomCodeInput.ifBlank { "LAN" },
                                            asCoScorer = joinAsCoScorer,
                                            onJoined = onJoinedNavigateToMatch
                                        )
                                    }
                                },
                                enabled = manualEndpoint.contains(":"),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("Join")
                            }
                        }
                    }
                }

                // Bluetooth Devices Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Bluetooth, contentDescription = null, tint = customColors.blue)
                            Text("Bluetooth Devices", style = MaterialTheme.typography.titleMedium)
                        }

                        if (discoveredBtDevices.isEmpty()) {
                            Text(
                                text = "Pair with the host phone or tap Scan to grant Bluetooth access and discover nearby scorers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = customColors.muted
                            )
                        } else {
                            discoveredBtDevices.forEach { dev ->
                                Surface(
                                    color = customColors.surfaceElevated,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            viewModel.joinBluetoothDevice(
                                                address = dev.address,
                                                remoteName = dev.name,
                                                asCoScorer = joinAsCoScorer,
                                                onJoined = onJoinedNavigateToMatch
                                            )
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(dev.name, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${dev.address} • ${if (dev.isPaired) "Paired" else "Nearby"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = customColors.muted
                                            )
                                        }
                                        Text("Connect", color = customColors.blue, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun TransportToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = customColors.blue)
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = customColors.muted)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
