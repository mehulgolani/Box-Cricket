package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.example.R
import com.example.domain.model.BallEvent
import com.example.domain.model.ComputedInnings
import com.example.domain.model.ComputedMatch
import com.example.domain.model.ExtraType
import com.example.domain.model.Match
import com.example.domain.model.MatchStatus
import com.example.domain.model.WicketType
import com.example.sync.SyncSessionState
import com.example.ui.BoxCricketViewModel
import com.example.ui.auth.findActivity
import com.example.ui.components.BallChip
import com.example.ui.theme.LocalBoxCricketColors
import com.example.ui.theme.ScoreHeroTextStyle
import com.example.ui.theme.TabularStatStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MatchWorkspaceScreen(
    viewModel: BoxCricketViewModel,
    computed: ComputedMatch,
    syncSession: SyncSessionState,
    endOfOverNumber: Int?,
    snackbarMessage: String?,
    onBack: () -> Unit,
    onOpenSyncSheet: () -> Unit,
    onOpenResult: () -> Unit
) {
    val context = LocalContext.current
    val customColors = LocalBoxCricketColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Keep screen awake during live scoring
    DisposableEffect(Unit) {
        val window = (context.findActivity() as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage)
            viewModel.clearSnackbar()
        }
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Live, 1 = Scorecard, 2 = Overs
    var showExtrasSheet by remember { mutableStateOf(false) }
    var showWicketSheet by remember { mutableStateOf(false) }
    var showBowlerSheet by remember { mutableStateOf(false) }
    var showAddPlayersSheet by remember { mutableStateOf(false) }
    var addPlayersDefaultTeamId by remember { mutableStateOf<String?>(null) }
    var editingBall by remember { mutableStateOf<BallEvent?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<String?>(null) } // "end_innings" | "end_match"
    var celebration by remember { mutableStateOf<CelebrationPulse?>(null) }

    fun triggerCelebration(emoji: String, label: String, accentColor: Color) {
        celebration = CelebrationPulse(
            id = System.nanoTime(),
            emoji = emoji,
            label = label,
            accentColor = accentColor
        )
    }

    val match = computed.match
    val current = computed.currentInnings
    val canScore = syncSession.canScoreHere && !current.isCompleted && match.status == MatchStatus.IN_PROGRESS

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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "${match.teamA.name} vs ${match.teamB.name}",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val innLabel = when {
                            current.setup.superOver -> "Super Over"
                            current.setup.inningsIndex == 0 -> "1st Innings • ${current.maxOvers} ov"
                            else -> "2nd Innings • ${current.maxOvers} ov"
                        }
                        Text(
                            text = innLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = customColors.muted
                        )
                    }
                },
                actions = {
                    if (syncSession.canScoreHere && match.balls.any { it.inningsIndex == match.currentInningsIndex }) {
                        IconButton(
                            onClick = { viewModel.undoLastBall() },
                            modifier = Modifier.testTag("undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = stringResource(R.string.undo)
                            )
                        }
                    }

                    // Sync indicator pill (48dp touch target wrapper)
                    Surface(
                        onClick = onOpenSyncSheet,
                        shape = RoundedCornerShape(50),
                        color = if (syncSession.isActive) customColors.emeraldContainer else customColors.surfaceElevated,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .height(40.dp)
                            .testTag("sync_status_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (syncSession.isActive) customColors.emerald else customColors.muted)
                            )
                            Icon(
                                imageVector = Icons.Outlined.WifiTethering,
                                contentDescription = "Live Sync",
                                modifier = Modifier.size(16.dp),
                                tint = if (syncSession.isActive) customColors.emerald else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (syncSession.isActive) "${syncSession.peers.size}" else "Sync",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Match options")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            if (match.status != MatchStatus.COMPLETED && syncSession.canScoreHere) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                                    text = { Text("Add Players") },
                                    onClick = {
                                        showMenu = false
                                        addPlayersDefaultTeamId = current.battingTeam.id
                                        showAddPlayersSheet = true
                                    }
                                )
                            }
                            if (match.status == MatchStatus.IN_PROGRESS && syncSession.canScoreHere) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.end_innings)) },
                                    onClick = {
                                        showMenu = false
                                        confirmAction = "end_innings"
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.end_match)) },
                                    onClick = {
                                        showMenu = false
                                        confirmAction = "end_match"
                                    }
                                )
                            }
                            if (match.status == MatchStatus.COMPLETED) {
                                DropdownMenuItem(
                                    text = { Text("Match Result & Share") },
                                    onClick = {
                                        showMenu = false
                                        onOpenResult()
                                    }
                                )
                            }
                        }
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
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                )
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        icon = { Icon(Icons.Filled.SportsCricket, contentDescription = "Live") },
                        label = { Text(stringResource(R.string.live_tab)) }
                    )
                    NavigationBarItem(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        icon = { Icon(Icons.Filled.Assessment, contentDescription = "Scorecard") },
                        label = { Text(stringResource(R.string.scorecard_tab)) }
                    )
                    NavigationBarItem(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        icon = { Icon(Icons.Filled.FormatListBulleted, contentDescription = "Overs") },
                        label = { Text(stringResource(R.string.overs_tab)) }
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
            when (activeTab) {
                0 -> LiveScoringTabContent(
                    viewModel = viewModel,
                    computed = computed,
                    current = current,
                    syncSession = syncSession,
                    canScore = canScore,
                    onOpenExtras = { showExtrasSheet = true },
                    onOpenWicket = { showWicketSheet = true },
                    onOpenBowlerPicker = { showBowlerSheet = true },
                    onOpenResult = onOpenResult,
                    onTriggerCelebration = ::triggerCelebration
                )
                1 -> ScorecardTabContent(computed = computed)
                else -> OversTabContent(
                    computed = computed,
                    canEdit = syncSession.canScoreHere,
                    onBallClick = { ball -> editingBall = ball }
                )
            }

            AnimatedEmojiCelebrationOverlay(
                pulse = celebration,
                onFinished = { celebration = null },
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }

    // Extras Bottom Sheet
    if (showExtrasSheet) {
        ExtrasBottomSheet(
            rules = match.rules,
            onDismiss = { showExtrasSheet = false },
            onAddExtra = { type, additional, netHit ->
                showExtrasSheet = false
                if (additional == 6) {
                    triggerCelebration("🚀", "SIX!", customColors.emerald)
                } else if (additional == 4) {
                    triggerCelebration("🔥", "FOUR!", customColors.blue)
                }
                viewModel.recordExtra(type, additional, netHit)
            }
        )
    }

    // Wicket Bottom Sheet
    if (showWicketSheet) {
        WicketBottomSheet(
            current = current,
            onDismiss = { showWicketSheet = false },
            onAddNewBatter = { playerName ->
                viewModel.addPlayersToTeam(current.battingTeam.id, listOf(playerName))
            },
            onConfirmWicket = { type, fielderId, runsCompleted, whoOutId, nextBatterId, pendingNewBatterName ->
                showWicketSheet = false
                triggerCelebration("☝️", "WICKET!", customColors.red)
                viewModel.recordWicketWithNewBatter(
                    wicketType = type,
                    fielderId = fielderId,
                    runsCompleted = runsCompleted,
                    whoIsOutId = whoOutId,
                    nextBatterId = nextBatterId,
                    newBatterName = pendingNewBatterName
                )
            }
        )
    }

    // Change Bowler Sheet
    if (showBowlerSheet) {
        ChangeBowlerSheet(
            current = current,
            title = "Select Bowler",
            onDismiss = { showBowlerSheet = false },
            onSelectBowler = { bowlerId ->
                showBowlerSheet = false
                viewModel.changeBowler(bowlerId)
            },
            onAddBowlerClick = {
                showBowlerSheet = false
                addPlayersDefaultTeamId = current.bowlingTeam.id
                showAddPlayersSheet = true
            }
        )
    }

    // Add Players Bottom Sheet (1 or 2 players mid-match)
    if (showAddPlayersSheet) {
        AddPlayersBottomSheet(
            match = match,
            initialTeamId = addPlayersDefaultTeamId ?: current.battingTeam.id,
            onDismiss = { showAddPlayersSheet = false },
            onAddPlayers = { teamId, names ->
                showAddPlayersSheet = false
                viewModel.addPlayersToTeam(teamId, names)
            }
        )
    }

    // End of Over Summary Auto Popup
    if (endOfOverNumber != null && syncSession.canScoreHere) {
        val overSummary = current.overs.firstOrNull { it.overNumber == endOfOverNumber }
        var selectedNextBowler by remember(endOfOverNumber) {
            mutableStateOf(current.availableBowlers.firstOrNull()?.id ?: current.currentBowlerId)
        }
        AlertDialog(
            onDismissRequest = { viewModel.dismissEndOfOverDialog() },
            title = { Text("End of Over $endOfOverNumber") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (overSummary != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            overSummary.balls.forEach { b -> BallChip(ball = b, chipSize = 30.dp) }
                        }
                        Text(
                            text = "Runs ${overSummary.runsInOver} • Wkts ${overSummary.wicketsInOver} • Total ${overSummary.cumulativeScore}/${overSummary.cumulativeWickets}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = customColors.muted
                        )
                    }
                    Text("Next Bowler", style = MaterialTheme.typography.labelLarge)
                    Column(
                        modifier = Modifier
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        current.availableBowlers.forEach { bowler ->
                            val stats = current.bowlerStats.firstOrNull { it.playerId == bowler.id }
                            val info = if (stats != null) "${stats.wickets}-${stats.runsConceded} (${stats.oversDisplay})" else "0-0 (0.0)"
                            FilterChip(
                                selected = selectedNextBowler == bowler.id,
                                onClick = { selectedNextBowler = bowler.id },
                                label = { Text("${bowler.name}  $info") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.changeBowler(selectedNextBowler) },
                    colors = ButtonDefaults.buttonColors(containerColor = customColors.emerald)
                ) {
                    Text("Start Over ${endOfOverNumber + 1}")
                }
            }
        )
    }

    // Edit Past Ball Sheet
    editingBall?.let { ball ->
        EditBallSheet(
            ball = ball,
            onDismiss = { editingBall = null },
            onSave = { runsBat, extraType, extraRuns, netHit, wicket ->
                editingBall = null
                viewModel.editBall(
                    seq = ball.seq,
                    runsBat = runsBat,
                    extraType = extraType,
                    extraRuns = extraRuns,
                    netHit = netHit,
                    wicket = wicket,
                    nextBatterId = ball.nextBatterId
                )
            }
        )
    }

    // Confirm irreversible actions (end innings / end match)
    confirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(if (action == "end_innings") "End Innings?" else "End Match?") },
            text = {
                Text(
                    if (action == "end_innings") {
                        "Close the current innings and proceed?"
                    } else {
                        "Finish this match and lock the result?"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmAction = null
                        if (action == "end_innings") {
                            viewModel.endInningsManually()
                        } else {
                            viewModel.endMatchManually()
                            onOpenResult()
                        }
                    }
                ) {
                    Text("Confirm", color = customColors.red)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveScoringTabContent(
    viewModel: BoxCricketViewModel,
    computed: ComputedMatch,
    current: ComputedInnings,
    syncSession: SyncSessionState,
    canScore: Boolean,
    onOpenExtras: () -> Unit,
    onOpenWicket: () -> Unit,
    onOpenBowlerPicker: () -> Unit,
    onOpenResult: () -> Unit,
    onTriggerCelebration: (String, String, Color) -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    val haptic = LocalHapticFeedback.current
    var netHitArmed by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Multi-device Sync Lock / Viewer banner
        if (syncSession.isActive && !syncSession.canScoreHere) {
            Surface(
                color = customColors.blueContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = customColors.blue)
                        Column {
                            Text(
                                text = "Live Sync (${syncSession.myRole.label})",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "Active scorer: ${syncSession.activeScorerName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = customColors.muted
                            )
                        }
                    }
                    if (syncSession.isHost || syncSession.allowCoScoring) {
                        TextButton(
                            onClick = { viewModel.syncCoordinator.requestOrClaimScorerControl() }
                        ) {
                            Text(if (syncSession.isHost) "Reclaim" else "Take Control")
                        }
                    }
                }
            }
        }

        // Hero Score Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(customColors.emerald)
                        )
                        Text(
                            text = current.battingTeam.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = customColors.emerald
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (current.isFreeHitActive) {
                            Surface(
                                color = customColors.amber,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = stringResource(R.string.free_hit),
                                    color = Color(0xFF1F1300),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (current.isLastManSolo) {
                            Surface(
                                color = customColors.blueContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "SOLO BATTER",
                                    color = customColors.blue,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AnimatedContent(
                            targetState = "${current.totalRuns} / ${current.wickets}",
                            transitionSpec = {
                                fadeIn(tween(120)) togetherWith fadeOut(tween(100))
                            },
                            label = "score_tick"
                        ) { scoreText ->
                            Text(
                                text = scoreText,
                                style = ScoreHeroTextStyle.copy(fontSize = 52.sp, lineHeight = 56.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("hero_score_text")
                            )
                        }
                        Surface(
                            color = customColors.surfaceElevated.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Overs ${current.oversDisplay} / ${current.maxOvers}",
                                    style = TabularStatStyle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "CRR ${"%.1f".format(current.currentRunRate)} • Proj ${current.projectedScore}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = customColors.muted
                                )
                            }
                        }
                    }

                    if (current.target != null && !current.isCompleted) {
                        Surface(
                            color = customColors.emeraldContainer.copy(alpha = if (customColors.isDark) 0.35f else 0.5f),
                            border = BorderStroke(1.dp, customColors.emerald.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val rrrStr = current.requiredRunRate?.let { " • RRR ${"%.1f".format(it)}" } ?: ""
                            Text(
                                text = "Target ${current.target} • Need ${current.runsNeeded} off ${current.ballsRemaining} balls$rrrStr",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = customColors.emerald,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Batters & Bowler Card
        val striker = current.batterStats.firstOrNull { it.playerId == current.strikerId }
        val nonStriker = current.batterStats.firstOrNull { it.playerId == current.nonStrikerId }
        val bowler = current.bowlerStats.firstOrNull { it.playerId == current.currentBowlerId }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Batters Header Row: Batter | R (B) | 4s | 6s | SR
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1.9f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Batter",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = customColors.muted
                        )
                        if (canScore && current.nonStrikerId.isNotBlank()) {
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.swapStrike()
                                },
                                shape = RoundedCornerShape(50),
                                color = customColors.surfaceElevated
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapVert,
                                        contentDescription = "Swap strike",
                                        tint = customColors.muted,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Swap",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = customColors.muted
                                    )
                                }
                            }
                        }
                    }
                    LiveStatHeader("R (B)", Modifier.weight(0.95f))
                    LiveStatHeader("4s", Modifier.weight(0.5f))
                    LiveStatHeader("6s", Modifier.weight(0.5f))
                    LiveStatHeader("SR", Modifier.weight(0.85f))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = canScore && current.nonStrikerId.isNotBlank()) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.swapStrike()
                        },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        color = customColors.emeraldContainer.copy(alpha = if (customColors.isDark) 0.42f else 0.48f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            BatterLineRow(
                                name = striker?.name ?: "Batter 1",
                                runs = striker?.runs ?: 0,
                                balls = striker?.ballsFaced ?: 0,
                                fours = striker?.fours ?: 0,
                                sixes = striker?.sixes ?: 0,
                                strikeRate = striker?.strikeRate ?: 0.0,
                                isStriker = true
                            )
                        }
                    }
                    if (current.nonStrikerId.isNotBlank()) {
                        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)) {
                            BatterLineRow(
                                name = nonStriker?.name ?: "Batter 2",
                                runs = nonStriker?.runs ?: 0,
                                balls = nonStriker?.ballsFaced ?: 0,
                                fours = nonStriker?.fours ?: 0,
                                sixes = nonStriker?.sixes ?: 0,
                                strikeRate = nonStriker?.strikeRate ?: 0.0,
                                isStriker = false
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    thickness = 1.dp
                )

                // Bowler Section Header: Bowler | O | R | W | ECO
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bowler",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = customColors.muted,
                        modifier = Modifier.weight(1.9f)
                    )
                    LiveStatHeader("O", Modifier.weight(0.65f))
                    LiveStatHeader("R", Modifier.weight(0.6f))
                    LiveStatHeader("W", Modifier.weight(0.55f))
                    LiveStatHeader("ECO", Modifier.weight(0.95f))
                }

                Surface(
                    onClick = { onOpenBowlerPicker() },
                    enabled = canScore,
                    color = customColors.surfaceElevated.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1.9f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(customColors.blue)
                            )
                            Text(
                                text = bowler?.name ?: "Select",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LiveStatCell(bowler?.oversDisplay ?: "0.0", Modifier.weight(0.65f))
                        LiveStatCell("${bowler?.runsConceded ?: 0}", Modifier.weight(0.6f))
                        LiveStatCell("${bowler?.wickets ?: 0}", Modifier.weight(0.55f), bold = true)
                        LiveStatCell(
                            text = "%.1f".format(bowler?.economy ?: 0.0),
                            modifier = Modifier.weight(0.95f),
                            color = customColors.blue
                        )
                    }
                }
            }
        }

        // This Over Ball Chips
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "This over",
                    style = MaterialTheme.typography.labelLarge,
                    color = customColors.muted
                )
                if (computed.match.rules.netHitCountsRuns && canScore) {
                    FilterChip(
                        selected = netHitArmed,
                        onClick = { netHitArmed = !netHitArmed },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Net Hit") }
                    )
                }
            }
            if (current.currentOverBalls.isEmpty()) {
                Text(
                    text = "No balls bowled in this over yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = customColors.muted
                )
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    current.currentOverBalls.forEach { chip ->
                        BallChip(ball = chip, chipSize = 32.dp)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Innings Break / Match Completed Callout OR Run Pad
        if (computed.match.status == MatchStatus.INNINGS_BREAK) {
            Card(
                colors = CardDefaults.cardColors(containerColor = customColors.emeraldContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Innings Break • ${current.completionReason ?: "Completed"}",
                        style = MaterialTheme.typography.titleLarge,
                        color = customColors.emerald
                    )
                    Text(
                        text = "${current.battingTeam.name} scored ${current.totalRuns}/${current.wickets} (${current.oversDisplay} ov). Target: ${current.totalRuns + 1}",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    if (syncSession.canScoreHere) {
                        Button(
                            onClick = {
                                if (current.setup.superOver) {
                                    viewModel.startNextSuperOverInnings()
                                } else {
                                    viewModel.startSecondInnings()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = customColors.emerald),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("start_second_innings_button")
                        ) {
                            Text(
                                text = if (current.setup.superOver) "Start Super Over Chase" else "Start 2nd Innings",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else if (computed.match.status == MatchStatus.COMPLETED) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = computed.resultText ?: "Match Completed",
                        style = MaterialTheme.typography.titleLarge,
                        color = customColors.emerald
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenResult,
                            colors = ButtonDefaults.buttonColors(containerColor = customColors.emerald),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Text("Match Result & Share", fontWeight = FontWeight.Bold)
                        }
                        if (computed.isTied && syncSession.canScoreHere) {
                            OutlinedButton(
                                onClick = { viewModel.startSuperOver() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("Super Over")
                            }
                        }
                    }
                }
            }
        } else if (canScore) {
            // One-Thumb 3x2 Run Pad + Extras/Wicket (58dp+ targets)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RunPadButton(
                        label = "0",
                        containerColor = customColors.runNeutralBg,
                        contentColor = customColors.runNeutralFg,
                        modifier = Modifier.weight(1f).testTag("run_btn_0"),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.recordRun(0, netHitArmed)
                            netHitArmed = false
                        }
                    )
                    RunPadButton(
                        label = "1",
                        containerColor = customColors.runNeutralBg,
                        contentColor = customColors.runNeutralFg,
                        modifier = Modifier.weight(1f).testTag("run_btn_1"),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.recordRun(1, netHitArmed)
                            netHitArmed = false
                        }
                    )
                    RunPadButton(
                        label = "2",
                        containerColor = customColors.runNeutralBg,
                        contentColor = customColors.runNeutralFg,
                        modifier = Modifier.weight(1f).testTag("run_btn_2"),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.recordRun(2, netHitArmed)
                            netHitArmed = false
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RunPadButton(
                        label = "3",
                        containerColor = customColors.runNeutralBg,
                        contentColor = customColors.runNeutralFg,
                        modifier = Modifier.weight(1f).testTag("run_btn_3"),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.recordRun(3, netHitArmed)
                            netHitArmed = false
                        }
                    )
                    RunPadButton(
                        label = "4",
                        containerColor = customColors.runFourBg,
                        contentColor = customColors.runFourFg,
                        modifier = Modifier.weight(1f).testTag("run_btn_4"),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTriggerCelebration("🔥", "FOUR!", customColors.blue)
                            viewModel.recordRun(4, netHitArmed)
                            netHitArmed = false
                        }
                    )
                    RunPadButton(
                        label = "6",
                        containerColor = customColors.runSixBg,
                        contentColor = customColors.runSixFg,
                        modifier = Modifier.weight(1f).testTag("run_btn_6"),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTriggerCelebration("🚀", "SIX!", customColors.emerald)
                            viewModel.recordRun(6, netHitArmed)
                            netHitArmed = false
                        }
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenExtras,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = customColors.extrasBg,
                            contentColor = customColors.extrasFg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("extras_button")
                    ) {
                        Text(
                            text = stringResource(R.string.extras),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenWicket()
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = customColors.wicketBg,
                            contentColor = customColors.wicketFg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("wicket_button")
                    ) {
                        Text(
                            text = stringResource(R.string.wicket),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun LiveStatHeader(text: String, modifier: Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = LocalBoxCricketColors.current.muted,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = modifier
    )
}

@Composable
private fun LiveStatCell(
    text: String,
    modifier: Modifier,
    bold: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = text,
        style = TabularStatStyle,
        fontSize = 13.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = modifier
    )
}

@Composable
private fun BatterLineRow(
    name: String,
    runs: Int,
    balls: Int,
    fours: Int,
    sixes: Int,
    strikeRate: Double,
    isStriker: Boolean
) {
    val customColors = LocalBoxCricketColors.current
    val textColor = if (isStriker) MaterialTheme.colorScheme.onSurface else customColors.muted
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1.9f)
        ) {
            if (isStriker) {
                Icon(
                    imageVector = Icons.Filled.SportsCricket,
                    contentDescription = "On strike",
                    tint = customColors.emerald,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Spacer(Modifier.size(16.dp))
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isStriker) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        LiveStatCell("$runs ($balls)", Modifier.weight(0.95f), bold = isStriker, color = textColor)
        LiveStatCell("$fours", Modifier.weight(0.5f), color = textColor)
        LiveStatCell("$sixes", Modifier.weight(0.5f), color = textColor)
        LiveStatCell("%.1f".format(strikeRate), Modifier.weight(0.85f), color = textColor)
    }
}

@Composable
private fun RunPadButton(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = modifier.height(64.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExtrasBottomSheet(
    rules: com.example.domain.model.BoxRules,
    onDismiss: () -> Unit,
    onAddExtra: (ExtraType, Int, Boolean) -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    var selectedType by remember { mutableStateOf(ExtraType.WIDE) }
    var additionalRuns by remember { mutableIntStateOf(0) }
    var netHit by remember { mutableStateOf(false) }

    val isRunsOnlyExtra = selectedType == ExtraType.BYE ||
        selectedType == ExtraType.LEGBYE ||
        selectedType == ExtraType.OVERTHROW
    val isOverthrow = selectedType == ExtraType.OVERTHROW
    val totalRunsForPreview = when (selectedType) {
        ExtraType.WIDE -> rules.wideRuns + additionalRuns
        ExtraType.NOBALL -> rules.noBallRuns + additionalRuns
        ExtraType.BYE, ExtraType.LEGBYE, ExtraType.OVERTHROW -> additionalRuns
        ExtraType.NONE -> additionalRuns
    }
    val previewBadgeText = when (selectedType) {
        ExtraType.WIDE -> "+$totalRunsForPreview${if (rules.wideRebowl) " • Re-bowl" else ""}"
        ExtraType.NOBALL -> "+$totalRunsForPreview${if (rules.noBallFreeHit) " • Free Hit" else ""}"
        ExtraType.BYE -> "+$additionalRuns Bye"
        ExtraType.LEGBYE -> "+$additionalRuns L-bye"
        ExtraType.OVERTHROW -> "+$additionalRuns OT • Same ball"
        ExtraType.NONE -> ""
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Extras",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isOverthrow) "Adds runs to previous ball" else "Select type & additional runs",
                        style = MaterialTheme.typography.bodySmall,
                        color = customColors.muted
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isOverthrow) customColors.blueContainer else customColors.emeraldContainer
                ) {
                    Text(
                        text = previewBadgeText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOverthrow) customColors.blue else customColors.emerald,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Single-row selector for all 5 extra options
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    ExtraType.WIDE to "Wide",
                    ExtraType.NOBALL to "No-ball",
                    ExtraType.BYE to "Bye",
                    ExtraType.LEGBYE to "L-bye",
                    ExtraType.OVERTHROW to "OT"
                ).forEach { (type, label) ->
                    val selected = selectedType == type
                    Surface(
                        selected = selected,
                        onClick = {
                            selectedType = type
                            val needsMinOne = type == ExtraType.BYE ||
                                type == ExtraType.LEGBYE ||
                                type == ExtraType.OVERTHROW
                            if (needsMinOne && additionalRuns == 0) {
                                additionalRuns = 1
                            }
                            if (type == ExtraType.OVERTHROW && additionalRuns > 4) {
                                additionalRuns = 4
                            }
                            if (type == ExtraType.OVERTHROW) {
                                netHit = false
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            customColors.surfaceElevated
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = customColors.surfaceElevated.copy(alpha = 0.7f),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                isOverthrow -> "Runs (max 4)"
                                isRunsOnlyExtra -> "Runs (max 6)"
                                else -> "Additional runs (max 6)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = customColors.muted
                        )
                        if (!isRunsOnlyExtra) {
                            val baseRuns = if (selectedType == ExtraType.WIDE) rules.wideRuns else rules.noBallRuns
                            Text(
                                text = "+$baseRuns base",
                                style = MaterialTheme.typography.labelMedium,
                                color = customColors.muted
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = when {
                            isOverthrow -> listOf(1, 2, 3, 4)
                            isRunsOnlyExtra -> listOf(1, 2, 3, 4, 6)
                            else -> listOf(0, 1, 2, 3, 4, 6)
                        }
                        options.forEach { r ->
                            val selected = additionalRuns == r
                            Surface(
                                selected = selected,
                                onClick = { additionalRuns = r },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = "$r",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSecondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (rules.netHitCountsRuns && !isOverthrow) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = customColors.surfaceElevated.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Net / wall hit", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = netHit, onCheckedChange = { netHit = it })
                    }
                }
            }

            Button(
                onClick = { onAddExtra(selectedType, additionalRuns, netHit) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_extra_button")
            ) {
                Text(
                    text = if (isOverthrow) {
                        "Add OT (+$additionalRuns)"
                    } else {
                        "Add Extra (+$totalRunsForPreview)"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WicketBottomSheet(
    current: ComputedInnings,
    onDismiss: () -> Unit,
    onAddNewBatter: (String) -> Unit,
    onConfirmWicket: (
        type: WicketType,
        fielderId: String?,
        runsCompleted: Int,
        whoOutId: String?,
        nextBatterId: String?,
        pendingNewBatterName: String?
    ) -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    val allowedTypes = remember(current.isFreeHitActive) {
        if (current.isFreeHitActive) {
            listOf(WicketType.RUN_OUT, WicketType.RETIRED)
        } else {
            WicketType.entries.toList()
        }
    }

    var selectedType by remember { mutableStateOf(allowedTypes.first()) }
    var selectedFielderId by remember { mutableStateOf<String?>(null) }
    var runsCompleted by remember { mutableIntStateOf(0) }
    var whoOutId by remember { mutableStateOf(current.strikerId) }
    var nextBatterId by remember { mutableStateOf(current.availableBatters.firstOrNull()?.id) }
    var showAddBatterInput by remember { mutableStateOf(false) }
    var newBatterName by remember { mutableStateOf("") }
    var pendingSelectLatest by remember { mutableStateOf(false) }

    LaunchedEffect(current.availableBatters) {
        if (pendingSelectLatest && current.availableBatters.isNotEmpty()) {
            nextBatterId = current.availableBatters.last().id
            pendingSelectLatest = false
        } else if (nextBatterId == null || current.availableBatters.none { it.id == nextBatterId }) {
            nextBatterId = current.availableBatters.firstOrNull()?.id
        }
    }

    val canAddMorePlayers = true

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Wicket", style = MaterialTheme.typography.titleLarge)
                if (current.isFreeHitActive) {
                    Text(
                        "Free Hit: Run Out / Retired only",
                        style = MaterialTheme.typography.labelMedium,
                        color = customColors.amber
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allowedTypes.forEach { wt ->
                    FilterChip(
                        selected = selectedType == wt,
                        onClick = { selectedType = wt },
                        label = { Text(wt.label) }
                    )
                }
            }

            if (selectedType == WicketType.CAUGHT || selectedType == WicketType.RUN_OUT || selectedType == WicketType.STUMPED) {
                Text("Fielder (optional)", style = MaterialTheme.typography.labelLarge, color = customColors.muted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(current.bowlingTeam.players) { p ->
                        FilterChip(
                            selected = selectedFielderId == p.id,
                            onClick = { selectedFielderId = if (selectedFielderId == p.id) null else p.id },
                            label = { Text(p.name) }
                        )
                    }
                }
            }

            AnimatedVisibility(visible = selectedType == WicketType.RUN_OUT) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Runs completed", style = MaterialTheme.typography.labelLarge, color = customColors.muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 1, 2, 3).forEach { r ->
                            FilterChip(
                                selected = runsCompleted == r,
                                onClick = { runsCompleted = r },
                                label = { Text("$r") }
                            )
                        }
                    }
                    if (current.nonStrikerId.isNotBlank()) {
                        Text("Who is out?", style = MaterialTheme.typography.labelLarge, color = customColors.muted)
                        val strikerName = current.batterStats.firstOrNull { it.playerId == current.strikerId }?.name ?: "Striker"
                        val nonStrikerName = current.batterStats.firstOrNull { it.playerId == current.nonStrikerId }?.name ?: "Non-Striker"
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = whoOutId == current.strikerId,
                                onClick = { whoOutId = current.strikerId },
                                label = { Text("$strikerName (Striker)") }
                            )
                            FilterChip(
                                selected = whoOutId == current.nonStrikerId,
                                onClick = { whoOutId = current.nonStrikerId },
                                label = { Text(nonStrikerName) }
                            )
                        }
                    }
                }
            }

            if (current.availableBatters.isNotEmpty()) {
                Text("Next batter", style = MaterialTheme.typography.labelLarge, color = customColors.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    current.availableBatters.forEach { batter ->
                        val isReturning = current.batterStats.firstOrNull { it.playerId == batter.id }?.isRetired == true
                        FilterChip(
                            selected = nextBatterId == batter.id,
                            onClick = { nextBatterId = batter.id },
                            label = { Text(if (isReturning) "${batter.name} (Ret)" else batter.name) }
                        )
                    }
                    if (canAddMorePlayers) {
                        FilterChip(
                            selected = showAddBatterInput,
                            onClick = { showAddBatterInput = !showAddBatterInput },
                            leadingIcon = {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("+ New Player") }
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = customColors.surfaceElevated.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (current.nonStrikerId.isNotBlank()) {
                                "No bench batters left — last man continues solo if enabled"
                            } else {
                                "Final wicket — no batters left"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = customColors.muted
                        )
                        if (canAddMorePlayers && !showAddBatterInput) {
                            OutlinedButton(
                                onClick = { showAddBatterInput = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("wicket_add_new_player_button")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Add New Player to Bat", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showAddBatterInput && canAddMorePlayers) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newBatterName,
                        onValueChange = { newBatterName = it },
                        label = { Text("New player name") },
                        placeholder = { Text("P${current.battingTeam.players.size + 1}") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wicket_new_player_input")
                    )
                    FilledTonalButton(
                        onClick = {
                            val clean = newBatterName.trim().ifBlank { "P${current.battingTeam.players.size + 1}" }
                            pendingSelectLatest = true
                            onAddNewBatter(clean)
                            newBatterName = ""
                            showAddBatterInput = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Add", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Button(
                onClick = {
                    val pendingName = if (showAddBatterInput && newBatterName.isNotBlank()) {
                        newBatterName.trim()
                    } else {
                        null
                    }
                    onConfirmWicket(
                        selectedType,
                        selectedFielderId,
                        if (selectedType == WicketType.RUN_OUT) runsCompleted else 0,
                        if (selectedType == WicketType.RUN_OUT) whoOutId else current.strikerId,
                        if (pendingName != null) null else nextBatterId,
                        pendingName
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = customColors.red),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_wicket_button")
            ) {
                Text("Confirm Wicket", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangeBowlerSheet(
    current: ComputedInnings,
    title: String,
    onDismiss: () -> Unit,
    onSelectBowler: (String) -> Unit,
    onAddBowlerClick: () -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                current.availableBowlers.forEach { bowler ->
                    val stats = current.bowlerStats.firstOrNull { it.playerId == bowler.id }
                    val subtitle = if (stats != null) "${stats.wickets}-${stats.runsConceded} (${stats.oversDisplay})" else "0-0 (0.0)"
                    Surface(
                        onClick = { onSelectBowler(bowler.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (bowler.id == current.currentBowlerId) customColors.emeraldContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(bowler.name, style = MaterialTheme.typography.titleMedium)
                            Text(subtitle, style = TabularStatStyle)
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onAddBowlerClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add New Bowler", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddPlayersBottomSheet(
    match: Match,
    initialTeamId: String,
    onDismiss: () -> Unit,
    onAddPlayers: (teamId: String, names: List<String>) -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    var selectedTeamId by remember(initialTeamId) { mutableStateOf(initialTeamId) }
    val playerInputs = remember { mutableStateListOf("") }

    val selectedTeam = if (selectedTeamId == match.teamA.id) match.teamA else match.teamB

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Add Players to Match",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Add late-arriving players to either team",
                    style = MaterialTheme.typography.bodySmall,
                    color = customColors.muted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(match.teamA, match.teamB).forEach { team ->
                    val selected = selectedTeamId == team.id
                    Surface(
                        selected = selected,
                        onClick = { selectedTeamId = team.id },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else customColors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(
                                text = "${team.name} (${team.players.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            playerInputs.forEachIndexed { index, value ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { playerInputs[index] = it },
                        label = { Text("Player ${index + 1} name") },
                        placeholder = { Text("P${selectedTeam.players.size + index + 1}") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_player_${index + 1}_input")
                    )
                    if (playerInputs.size > 1) {
                        IconButton(
                            onClick = { playerInputs.removeAt(index) }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove player row"
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { playerInputs.add("") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Another")
                }

                FilterChip(
                    selected = false,
                    onClick = {
                        val blankIdx = playerInputs.indexOfFirst { it.isBlank() }
                        if (blankIdx >= 0) {
                            playerInputs[blankIdx] = "P${selectedTeam.players.size + blankIdx + 1}"
                        } else {
                            val nextIdx = playerInputs.size
                            playerInputs.add("P${selectedTeam.players.size + nextIdx + 1}")
                        }
                    },
                    label = { Text("Quick P${selectedTeam.players.size + playerInputs.count { it.isNotBlank() } + 1}") }
                )
            }

            val namesToAdd = playerInputs
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            Button(
                onClick = { onAddPlayers(selectedTeamId, namesToAdd) },
                enabled = namesToAdd.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_add_players_button")
            ) {
                val count = namesToAdd.size.coerceAtLeast(1)
                Text(
                    text = if (count == 1) {
                        "Add Player to ${selectedTeam.name}"
                    } else {
                        "Add $count Players to ${selectedTeam.name}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditBallSheet(
    ball: BallEvent,
    onDismiss: () -> Unit,
    onSave: (runsBat: Int, extraType: ExtraType, extraRuns: Int, netHit: Boolean, wicket: com.example.domain.model.WicketInfo?) -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    var extraType by remember { mutableStateOf(ball.extraType) }
    var runsValue by remember {
        mutableIntStateOf(
            when (ball.extraType) {
                ExtraType.NONE -> ball.runsBat
                ExtraType.NOBALL -> ball.runsBat
                ExtraType.WIDE -> (ball.extraRuns - 1).coerceAtLeast(0)
                ExtraType.BYE, ExtraType.LEGBYE, ExtraType.OVERTHROW -> ball.extraRuns
            }
        )
    }
    var hasWicket by remember { mutableStateOf(ball.wicket != null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Edit Ball (Over ${ball.overIndex + 1})", style = MaterialTheme.typography.titleLarge)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExtraType.entries.forEach { et ->
                    FilterChip(
                        selected = extraType == et,
                        onClick = { extraType = et },
                        label = {
                            Text(
                                when (et) {
                                    ExtraType.NONE -> "Normal"
                                    ExtraType.WIDE -> "Wide"
                                    ExtraType.NOBALL -> "No-ball"
                                    ExtraType.BYE -> "Bye"
                                    ExtraType.LEGBYE -> "L-bye"
                                    ExtraType.OVERTHROW -> "OT"
                                }
                            )
                        }
                    )
                }
            }

            Text("Runs", style = MaterialTheme.typography.labelLarge, color = customColors.muted)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0, 1, 2, 3, 4, 6).forEach { r ->
                    FilterChip(
                        selected = runsValue == r,
                        onClick = { runsValue = r },
                        label = { Text("$r") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (ball.wicket != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Keep wicket on this ball", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = hasWicket, onCheckedChange = { hasWicket = it })
                }
            }

            Button(
                onClick = {
                    val (bat, extra) = when (extraType) {
                        ExtraType.NONE -> runsValue to 0
                        ExtraType.WIDE -> 0 to (1 + runsValue)
                        ExtraType.NOBALL -> runsValue to 1
                        ExtraType.BYE, ExtraType.LEGBYE, ExtraType.OVERTHROW -> 0 to runsValue
                    }
                    onSave(
                        bat,
                        extraType,
                        extra,
                        ball.netHit,
                        if (hasWicket) ball.wicket else null
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = customColors.emerald),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text("Save & Recalculate", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private data class CelebrationPulse(
    val id: Long,
    val emoji: String,
    val label: String,
    val accentColor: Color
)

@Composable
private fun AnimatedEmojiCelebrationOverlay(
    pulse: CelebrationPulse?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (pulse == null) return

    val scale = remember(pulse.id) { Animatable(0.35f) }
    val alpha = remember(pulse.id) { Animatable(0f) }
    val offsetY = remember(pulse.id) { Animatable(40f) }

    androidx.compose.runtime.LaunchedEffect(pulse.id) {
        coroutineScope {
            launch { alpha.animateTo(1f, tween(durationMillis = 180, easing = FastOutSlowInEasing)) }
            launch {
                scale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = spring(
                        dampingRatio = 0.55f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                )
            }
        }

        offsetY.animateTo(
            targetValue = -18f,
            animationSpec = tween(durationMillis = 420, easing = LinearEasing)
        )

        coroutineScope {
            launch { alpha.animateTo(0f, tween(durationMillis = 280, easing = FastOutLinearInEasing)) }
            launch { scale.animateTo(0.85f, tween(durationMillis = 280, easing = FastOutLinearInEasing)) }
            launch { offsetY.animateTo(-54f, tween(durationMillis = 280, easing = FastOutLinearInEasing)) }
        }
        onFinished()
    }

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            this.alpha = alpha.value
            translationY = offsetY.value
        },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 10.dp,
            border = BorderStroke(2.dp, pulse.accentColor.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = pulse.emoji,
                    fontSize = 58.sp
                )
                Text(
                    text = pulse.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = pulse.accentColor
                )
            }
        }
    }
}
