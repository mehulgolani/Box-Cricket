package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsCricket
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.domain.engine.ScoringEngine
import com.example.domain.model.Match
import com.example.domain.model.MatchStatus
import com.example.ui.BoxCricketViewModel
import com.example.ui.auth.signOutUser
import com.example.ui.theme.LocalBoxCricketColors
import com.example.ui.theme.TabularStatStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboardScreen(
    viewModel: BoxCricketViewModel,
    matches: List<Match>,
    darkTheme: Boolean,
    soundEnabled: Boolean,
    onNewMatch: () -> Unit,
    onJoinLiveMatch: () -> Unit,
    onOpenMatch: (Match) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var matchPendingDelete by remember { mutableStateOf<Match?>(null) }

    val customColors = LocalBoxCricketColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(customColors.emeraldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SportsCricket,
                                contentDescription = null,
                                tint = customColors.emerald,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = when (selectedTab) {
                                0 -> stringResource(R.string.app_name)
                                1 -> stringResource(R.string.nav_history)
                                else -> stringResource(R.string.nav_stats)
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleTheme() },
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Toggle Light or Dark Theme"
                        )
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings"
                        )
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                Text(
                    text = stringResource(R.string.made_with_love_credit),
                    style = MaterialTheme.typography.labelSmall,
                    color = customColors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = {
                            Icon(
                                if (selectedTab == 0) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = stringResource(R.string.nav_home)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_home)) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = {
                            Icon(
                                if (selectedTab == 1) Icons.Filled.History else Icons.Outlined.History,
                                contentDescription = stringResource(R.string.nav_history)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_history)) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = {
                            Icon(
                                if (selectedTab == 2) Icons.Filled.BarChart else Icons.Outlined.BarChart,
                                contentDescription = stringResource(R.string.nav_stats)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_stats)) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (selectedTab) {
                0 -> HomeTabContent(
                    matches = matches,
                    onNewMatch = onNewMatch,
                    onJoinLiveMatch = onJoinLiveMatch,
                    onOpenMatch = onOpenMatch
                )
                1 -> HistoryTabContent(
                    matches = matches,
                    onOpenMatch = onOpenMatch,
                    onDeleteRequest = { matchPendingDelete = it }
                )
                else -> StatsTabContent(matches = matches)
            }
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Signed in as ${viewModel.currentUserDisplayName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = customColors.muted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            if (darkTheme) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                            contentDescription = null
                        )
                        Column {
                            Text("Dark Mode (Floodlights)", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "High-contrast dark UI saves battery outdoors",
                                style = MaterialTheme.typography.labelMedium,
                                color = customColors.muted
                            )
                        }
                    }
                    Switch(
                        checked = darkTheme,
                        onCheckedChange = { viewModel.toggleTheme() }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            if (soundEnabled) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff,
                            contentDescription = null
                        )
                        Column {
                            Text("Boundary & Wicket Sound", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Subtle audio cue on 4s, 6s, and wickets",
                                style = MaterialTheme.typography.labelMedium,
                                color = customColors.muted
                            )
                        }
                    }
                    Switch(
                        checked = soundEnabled,
                        onCheckedChange = { viewModel.toggleSound() }
                    )
                }

                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        viewModel.syncCoordinator.stopSession()
                        signOutUser(credentialManager, scope)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }

                Text(
                    text = stringResource(R.string.made_with_love_credit),
                    style = MaterialTheme.typography.labelMedium,
                    color = customColors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    matchPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { matchPendingDelete = null },
            title = { Text("Delete Match?") },
            text = { Text("Remove ${target.teamA.name} vs ${target.teamB.name} from local history? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMatch(target.id)
                        matchPendingDelete = null
                    }
                ) {
                    Text("Delete", color = customColors.red)
                }
            },
            dismissButton = {
                TextButton(onClick = { matchPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HomeTabContent(
    matches: List<Match>,
    onNewMatch: () -> Unit,
    onJoinLiveMatch: () -> Unit,
    onOpenMatch: (Match) -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    val activeMatches = remember(matches) {
        matches.filter { it.status != MatchStatus.COMPLETED }
    }
    val completedMatches = remember(matches) {
        matches.filter { it.status == MatchStatus.COMPLETED }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (activeMatches.isNotEmpty()) {
            val latest = activeMatches.first()
            item(key = "resume_${latest.id}") {
                val computed = remember(latest) { ScoringEngine.compute(latest) }
                val curr = computed.currentInnings
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenMatch(latest) }
                        .testTag("resume_match_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(customColors.emerald)
                            )
                            Text(
                                text = stringResource(R.string.resume_match).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = customColors.emerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${latest.teamA.name} vs ${latest.teamB.name}",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "${curr.totalRuns}/${curr.wickets}",
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "(${curr.oversDisplay} / ${curr.maxOvers} ov) • ${curr.battingTeam.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = customColors.muted,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onNewMatch,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = customColors.emerald,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("new_match_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.new_match),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onJoinLiveMatch,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("join_live_match_button")
                ) {
                    Icon(
                        Icons.Outlined.WifiTethering,
                        contentDescription = null,
                        tint = customColors.blue
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.join_live_match),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        item(key = "recent_header") {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.recent_matches),
                style = MaterialTheme.typography.titleMedium,
                color = customColors.muted
            )
        }

        if (matches.isEmpty()) {
            item(key = "empty") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SportsCricket,
                            contentDescription = null,
                            tint = customColors.muted,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.empty_matches),
                            style = MaterialTheme.typography.bodyMedium,
                            color = customColors.muted
                        )
                    }
                }
            }
        } else {
            val recentList = (completedMatches + activeMatches.drop(1)).take(6)
            items(recentList, key = { it.id }) { match ->
                MatchSummaryListCard(match = match, onClick = { onOpenMatch(match) })
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    matches: List<Match>,
    onOpenMatch: (Match) -> Unit,
    onDeleteRequest: (Match) -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    if (matches.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.empty_matches),
                style = MaterialTheme.typography.bodyLarge,
                color = customColors.muted
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(matches, key = { it.id }) { match ->
            MatchSummaryListCard(
                match = match,
                onClick = { onOpenMatch(match) },
                onDelete = { onDeleteRequest(match) }
            )
        }
    }
}

@Composable
private fun MatchSummaryListCard(
    match: Match,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val customColors = LocalBoxCricketColors.current
    val computed = remember(match) { ScoringEngine.compute(match) }
    val dateStr = remember(match.updatedAtMillis) {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(match.updatedAtMillis))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${match.teamA.name} vs ${match.teamB.name}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val scoreSummary = computed.inningsList.joinToString(" • ") {
                    "${it.battingTeam.name} ${it.totalRuns}/${it.wickets} (${it.oversDisplay})"
                }
                Text(
                    text = scoreSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = customColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val statusLabel = computed.resultText ?: if (match.status == MatchStatus.INNINGS_BREAK) "Innings Break" else "In Progress"
                Text(
                    text = "$statusLabel • $dateStr",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (computed.resultText != null) customColors.emerald else customColors.amber
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete match",
                        tint = customColors.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsTabContent(matches: List<Match>) {
    val customColors = LocalBoxCricketColors.current
    val computedList = remember(matches) { matches.map { ScoringEngine.compute(it) } }

    val totalRuns = computedList.sumOf { cm -> cm.inningsList.sumOf { it.totalRuns } }
    val totalWickets = computedList.sumOf { cm -> cm.inningsList.sumOf { it.wickets } }
    val totalSixes = computedList.sumOf { cm -> cm.inningsList.sumOf { inn -> inn.batterStats.sumOf { it.sixes } } }

    val topBatters = remember(computedList) {
        computedList.flatMap { it.inningsList }
            .flatMap { it.batterStats }
            .groupBy { it.name }
            .map { (name, list) ->
                Triple(name, list.sumOf { it.runs }, list.sumOf { it.ballsFaced })
            }
            .filter { it.second > 0 || it.third > 0 }
            .sortedByDescending { it.second }
            .take(5)
    }

    val topBowlers = remember(computedList) {
        computedList.flatMap { it.inningsList }
            .flatMap { it.bowlerStats }
            .groupBy { it.name }
            .map { (name, list) ->
                Triple(name, list.sumOf { it.wickets }, list.sumOf { it.runsConceded })
            }
            .filter { it.second > 0 || it.third > 0 }
            .sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenBy { it.third })
            .take(5)
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "overview") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatPillCard("Matches", "${matches.size}", Modifier.weight(1f))
                StatPillCard("Runs", "$totalRuns", Modifier.weight(1f))
                StatPillCard("Wickets", "$totalWickets", Modifier.weight(1f))
                StatPillCard("Sixes", "$totalSixes", Modifier.weight(1f))
            }
        }

        if (topBatters.isNotEmpty()) {
            item(key = "top_batters") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Top Run Scorers", style = MaterialTheme.typography.titleMedium)
                        topBatters.forEachIndexed { idx, (name, runs, balls) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${idx + 1}. $name", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "$runs ($balls)",
                                    style = TabularStatStyle,
                                    color = customColors.emerald
                                )
                            }
                        }
                    }
                }
            }
        }

        if (topBowlers.isNotEmpty()) {
            item(key = "top_bowlers") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Top Wicket Takers", style = MaterialTheme.typography.titleMedium)
                        topBowlers.forEachIndexed { idx, (name, wickets, runs) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${idx + 1}. $name", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "$wickets wkts • $runs runs",
                                    style = TabularStatStyle,
                                    color = customColors.blue
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPillCard(label: String, value: String, modifier: Modifier = Modifier) {
    val customColors = LocalBoxCricketColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = customColors.muted
            )
        }
    }
}
