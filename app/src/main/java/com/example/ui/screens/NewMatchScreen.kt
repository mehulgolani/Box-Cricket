package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BoxRules
import com.example.domain.model.TossChoice
import com.example.domain.model.TossWinner
import com.example.ui.theme.LocalBoxCricketColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewMatchScreen(
    savedTeams: List<Pair<String, List<String>>>,
    onBack: () -> Unit,
    onStartMatch: (
        teamAName: String,
        teamBName: String,
        teamAPlayers: List<String>,
        teamBPlayers: List<String>,
        rules: BoxRules,
        tossWinner: TossWinner,
        tossChoice: TossChoice,
        openingStrikerIndex: Int,
        openingNonStrikerIndex: Int,
        openingBowlerIndex: Int
    ) -> Unit
) {
    val customColors = LocalBoxCricketColors.current

    var teamAName by remember { mutableStateOf("Warriors") }
    var teamBName by remember { mutableStateOf("Kings") }
    val teamAPlayers = remember { mutableStateListOf<String>() }
    val teamBPlayers = remember { mutableStateListOf<String>() }

    var overs by remember { mutableIntStateOf(6) }
    var playersPerTeam by remember { mutableIntStateOf(6) }

    var rulesExpanded by remember { mutableStateOf(false) }
    var wideRuns by remember { mutableIntStateOf(1) }
    var wideRebowl by remember { mutableStateOf(true) }
    var noBallRuns by remember { mutableIntStateOf(1) }
    var noBallRebowl by remember { mutableStateOf(true) }
    var noBallFreeHit by remember { mutableStateOf(true) }
    var netHitCountsRuns by remember { mutableStateOf(true) }
    var lastManBats by remember { mutableStateOf(true) }
    var retireAndReturn by remember { mutableStateOf(true) }
    var maxOversPerBowler by remember { mutableIntStateOf(0) }

    var tossWinner by remember { mutableStateOf(TossWinner.A) }
    var tossChoice by remember { mutableStateOf(TossChoice.BAT) }

    var showOpeners by remember { mutableStateOf(false) }
    var strikerIdx by remember { mutableIntStateOf(0) }
    var nonStrikerIdx by remember { mutableIntStateOf(1) }
    var bowlerIdx by remember { mutableIntStateOf(0) }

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
                title = { Text(stringResource(R.string.new_match), style = MaterialTheme.typography.titleLarge) }
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = {
                        val rules = BoxRules(
                            oversPerInnings = overs,
                            playersPerTeam = playersPerTeam,
                            wideRuns = wideRuns,
                            wideRebowl = wideRebowl,
                            noBallRuns = noBallRuns,
                            noBallRebowl = noBallRebowl,
                            noBallFreeHit = noBallFreeHit,
                            netHitCountsRuns = netHitCountsRuns,
                            lastManBats = lastManBats,
                            retireAndReturn = retireAndReturn,
                            maxOversPerBowler = maxOversPerBowler
                        )
                        onStartMatch(
                            teamAName,
                            teamBName,
                            teamAPlayers.toList(),
                            teamBPlayers.toList(),
                            rules,
                            tossWinner,
                            tossChoice,
                            strikerIdx.coerceIn(0, playersPerTeam - 1),
                            nonStrikerIdx.coerceIn(0, playersPerTeam - 1),
                            bowlerIdx.coerceIn(0, playersPerTeam - 1)
                        )
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = customColors.emerald,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("start_match_button")
                ) {
                    Text(
                        text = stringResource(R.string.start_match),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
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
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TeamSetupCard(
                    label = "Team A",
                    teamName = teamAName,
                    onTeamNameChange = { teamAName = it },
                    players = teamAPlayers,
                    savedTeams = savedTeams,
                    onApplySavedTeam = { name, savedPlayers ->
                        teamAName = name
                        teamAPlayers.clear()
                        teamAPlayers.addAll(savedPlayers)
                    },
                    testTagPrefix = "team_a"
                )

                TeamSetupCard(
                    label = "Team B",
                    teamName = teamBName,
                    onTeamNameChange = { teamBName = it },
                    players = teamBPlayers,
                    savedTeams = savedTeams,
                    onApplySavedTeam = { name, savedPlayers ->
                        teamBName = name
                        teamBPlayers.clear()
                        teamBPlayers.addAll(savedPlayers)
                    },
                    testTagPrefix = "team_b"
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StepperRow(
                            label = "Overs per innings",
                            value = overs,
                            min = 1,
                            max = 25,
                            onValueChange = { overs = it }
                        )
                        StepperRow(
                            label = "Players per team",
                            value = playersPerTeam,
                            min = 2,
                            max = 12,
                            onValueChange = {
                                playersPerTeam = it
                                if (strikerIdx >= it) strikerIdx = 0
                                if (nonStrikerIdx >= it) nonStrikerIdx = 1.coerceAtMost(it - 1)
                                if (bowlerIdx >= it) bowlerIdx = 0
                            }
                        )
                    }
                }

                // Collapsible Box Rules
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { rulesExpanded = !rulesExpanded }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Box Rules", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Wd=$wideRuns${if (wideRebowl) "+rebowl" else ""}, Nb Free Hit=${if (noBallFreeHit) "On" else "Off"}, Last man=${if (lastManBats) "On" else "Off"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = customColors.muted
                                )
                            }
                            Icon(
                                imageVector = if (rulesExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = "Toggle Box Rules"
                            )
                        }

                        AnimatedVisibility(visible = rulesExpanded) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StepperRow(
                                    label = "Wide runs",
                                    value = wideRuns,
                                    min = 0,
                                    max = 2,
                                    onValueChange = { wideRuns = it }
                                )
                                RuleSwitchRow("Wide re-bowl", wideRebowl) { wideRebowl = it }
                                StepperRow(
                                    label = "No-ball runs",
                                    value = noBallRuns,
                                    min = 0,
                                    max = 2,
                                    onValueChange = { noBallRuns = it }
                                )
                                RuleSwitchRow("No-ball re-bowl", noBallRebowl) { noBallRebowl = it }
                                RuleSwitchRow("Free hit on No-ball", noBallFreeHit) { noBallFreeHit = it }
                                RuleSwitchRow("Net / wall-hit runs", netHitCountsRuns) { netHitCountsRuns = it }
                                RuleSwitchRow("Last man bats solo", lastManBats) { lastManBats = it }
                                RuleSwitchRow("Retire & return", retireAndReturn) { retireAndReturn = it }
                                StepperRow(
                                    label = "Max overs / bowler (0 = unlimited)",
                                    value = maxOversPerBowler,
                                    min = 0,
                                    max = overs,
                                    onValueChange = { maxOversPerBowler = it }
                                )
                            }
                        }
                    }
                }

                // Toss Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Toss", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChip(
                                selected = tossWinner == TossWinner.A,
                                onClick = { tossWinner = TossWinner.A },
                                label = { Text(teamAName.ifBlank { "Team A" }) }
                            )
                            FilterChip(
                                selected = tossWinner == TossWinner.B,
                                onClick = { tossWinner = TossWinner.B },
                                label = { Text(teamBName.ifBlank { "Team B" }) }
                            )
                        }
                        Text("Elected to", style = MaterialTheme.typography.labelMedium, color = customColors.muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChip(
                                selected = tossChoice == TossChoice.BAT,
                                onClick = { tossChoice = TossChoice.BAT },
                                label = { Text("Bat") }
                            )
                            FilterChip(
                                selected = tossChoice == TossChoice.BOWL,
                                onClick = { tossChoice = TossChoice.BOWL },
                                label = { Text("Bowl") }
                            )
                        }
                    }
                }

                // Optional Opening Players Picker
                val teamABatsFirst = (tossWinner == TossWinner.A && tossChoice == TossChoice.BAT) ||
                    (tossWinner == TossWinner.B && tossChoice == TossChoice.BOWL)
                val battingNames = (0 until playersPerTeam).map { idx ->
                    val list = if (teamABatsFirst) teamAPlayers else teamBPlayers
                    list.getOrNull(idx)?.ifBlank { "P${idx + 1}" } ?: "P${idx + 1}"
                }
                val bowlingNames = (0 until playersPerTeam).map { idx ->
                    val list = if (teamABatsFirst) teamBPlayers else teamAPlayers
                    list.getOrNull(idx)?.ifBlank { "P${idx + 1}" } ?: "P${idx + 1}"
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showOpeners = !showOpeners }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Opening Players", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${battingNames.getOrElse(strikerIdx) { "P1" }}* & ${battingNames.getOrElse(nonStrikerIdx) { "P2" }} • Bowl: ${bowlingNames.getOrElse(bowlerIdx) { "P1" }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = customColors.muted
                                )
                            }
                            Icon(
                                imageVector = if (showOpeners) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = "Select opening players"
                            )
                        }
                        AnimatedVisibility(visible = showOpeners) {
                            Column(
                                modifier = Modifier.padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Striker", style = MaterialTheme.typography.labelMedium, color = customColors.muted)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    battingNames.forEachIndexed { i, name ->
                                        FilterChip(
                                            selected = strikerIdx == i,
                                            onClick = {
                                                strikerIdx = i
                                                if (nonStrikerIdx == i) {
                                                    nonStrikerIdx = (i + 1) % playersPerTeam
                                                }
                                            },
                                            label = { Text(name) }
                                        )
                                    }
                                }
                                Text("Non-Striker", style = MaterialTheme.typography.labelMedium, color = customColors.muted)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    battingNames.forEachIndexed { i, name ->
                                        FilterChip(
                                            selected = nonStrikerIdx == i,
                                            enabled = i != strikerIdx,
                                            onClick = { nonStrikerIdx = i },
                                            label = { Text(name) }
                                        )
                                    }
                                }
                                Text("Opening Bowler", style = MaterialTheme.typography.labelMedium, color = customColors.muted)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    bowlingNames.forEachIndexed { i, name ->
                                        FilterChip(
                                            selected = bowlerIdx == i,
                                            onClick = { bowlerIdx = i },
                                            label = { Text(name) }
                                        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamSetupCard(
    label: String,
    teamName: String,
    onTeamNameChange: (String) -> Unit,
    players: MutableList<String>,
    savedTeams: List<Pair<String, List<String>>>,
    onApplySavedTeam: (String, List<String>) -> Unit,
    testTagPrefix: String
) {
    val customColors = LocalBoxCricketColors.current
    var newPlayerInput by remember { mutableStateOf("") }

    fun commitPlayer() {
        val parts = newPlayerInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
        parts.forEach { p ->
            if (!players.contains(p) && players.size < 15) {
                players.add(p)
            }
        }
        newPlayerInput = ""
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = teamName,
                onValueChange = onTeamNameChange,
                label = { Text(label) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_name_input")
            )

            val matchingSaved = savedTeams.filter { (savedName, _) ->
                teamName.isBlank() || savedName.contains(teamName, ignoreCase = true)
            }.take(4)

            if (matchingSaved.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    matchingSaved.forEach { (savedName, savedPlayers) ->
                        SuggestionChip(
                            onClick = { onApplySavedTeam(savedName, savedPlayers) },
                            label = { Text("$savedName (${savedPlayers.size})") }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newPlayerInput,
                    onValueChange = { newPlayerInput = it },
                    placeholder = { Text("Add player (or skip for P1, P2...)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { commitPlayer() }),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { commitPlayer() },
                    enabled = newPlayerInput.isNotBlank()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add player", tint = customColors.emerald)
                }
            }

            if (players.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    players.forEachIndexed { idx, p ->
                        InputChip(
                            selected = false,
                            onClick = { players.removeAt(idx) },
                            label = { Text(p) },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove $p",
                                    modifier = Modifier.padding(2.dp)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { if (value > min) onValueChange(value - 1) },
                enabled = value > min
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease $label")
            }
            Text(
                text = if (label.contains("0 = unlimited") && value == 0) "∞" else "$value",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(36.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            IconButton(
                onClick = { if (value < max) onValueChange(value + 1) },
                enabled = value < max
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Increase $label")
            }
        }
    }
}

@Composable
private fun RuleSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
