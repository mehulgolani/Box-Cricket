package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.BoxCricketViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.HostLiveSyncScreen
import com.example.ui.screens.JoinLiveMatchScreen
import com.example.ui.screens.MainDashboardScreen
import com.example.ui.screens.MatchResultScreen
import com.example.ui.screens.MatchWorkspaceScreen
import com.example.ui.screens.NewMatchScreen
import com.example.ui.theme.BoxCricketTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private const val ROUTE_HOME = "home"
private const val ROUTE_NEW_MATCH = "new_match"
private const val ROUTE_MATCH_WORKSPACE = "match_workspace"
private const val ROUTE_HOST_SYNC = "host_sync"
private const val ROUTE_JOIN_SYNC = "join_sync"
private const val ROUTE_MATCH_RESULT = "match_result"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BoxCricketRootApp()
        }
    }
}

@Composable
private fun BoxCricketRootApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        BoxCricketTheme(darkTheme = true) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
    } else {
        key(signedInUser.uid) {
            val context = LocalContext.current
            val displayName = signedInUser.displayName?.takeIf { it.isNotBlank() }
                ?: signedInUser.email?.substringBefore("@")
                ?: "Scorer"

            val viewModel: BoxCricketViewModel = viewModel(
                key = signedInUser.uid,
                factory = viewModelFactory {
                    initializer {
                        BoxCricketViewModel.create(
                            context = context,
                            userId = signedInUser.uid,
                            displayName = displayName
                        )
                    }
                }
            )

            val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
            val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
            val matches by viewModel.matches.collectAsStateWithLifecycle()
            val savedTeams by viewModel.savedTeams.collectAsStateWithLifecycle()
            val computedActiveMatch by viewModel.computedActiveMatch.collectAsStateWithLifecycle()
            val syncSession by viewModel.syncSession.collectAsStateWithLifecycle()
            val endOfOverNumber by viewModel.showEndOfOverForOverNumber.collectAsStateWithLifecycle()
            val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
            val discoveredWifiRooms by viewModel.discoveredWifiRooms.collectAsStateWithLifecycle()
            val discoveredBtDevices by viewModel.discoveredBluetoothDevices.collectAsStateWithLifecycle()

            val navController = rememberNavController()

            BoxCricketTheme(darkTheme = darkTheme) {
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME
                ) {
                    composable(ROUTE_HOME) {
                        MainDashboardScreen(
                            viewModel = viewModel,
                            matches = matches,
                            darkTheme = darkTheme,
                            soundEnabled = soundEnabled,
                            onNewMatch = { navController.navigate(ROUTE_NEW_MATCH) },
                            onJoinLiveMatch = { navController.navigate(ROUTE_JOIN_SYNC) },
                            onOpenMatch = { match ->
                                viewModel.selectMatch(match.id)
                                navController.navigate(ROUTE_MATCH_WORKSPACE)
                            }
                        )
                    }

                    composable(ROUTE_NEW_MATCH) {
                        NewMatchScreen(
                            savedTeams = savedTeams,
                            onBack = { navController.popBackStack() },
                            onStartMatch = { teamA, teamB, playersA, playersB, rules, tossWinner, tossChoice, striker, nonStriker, bowler ->
                                viewModel.createAndStartMatch(
                                    teamAName = teamA,
                                    teamBName = teamB,
                                    teamAPlayers = playersA,
                                    teamBPlayers = playersB,
                                    rules = rules,
                                    tossWinner = tossWinner,
                                    tossChoice = tossChoice,
                                    openingStrikerIndex = striker,
                                    openingNonStrikerIndex = nonStriker,
                                    openingBowlerIndex = bowler
                                ) {
                                    navController.navigate(ROUTE_MATCH_WORKSPACE) {
                                        popUpTo(ROUTE_NEW_MATCH) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    composable(ROUTE_MATCH_WORKSPACE) {
                        val computed = computedActiveMatch
                        if (computed == null) {
                            WaitingForSyncPlaceholder(
                                statusText = syncSession.statusMessage.ifBlank { "Loading match..." },
                                onBack = { navController.popBackStack(ROUTE_HOME, inclusive = false) }
                            )
                        } else {
                            MatchWorkspaceScreen(
                                viewModel = viewModel,
                                computed = computed,
                                syncSession = syncSession,
                                endOfOverNumber = endOfOverNumber,
                                snackbarMessage = snackbarMessage,
                                onBack = { navController.popBackStack(ROUTE_HOME, inclusive = false) },
                                onOpenSyncSheet = { navController.navigate(ROUTE_HOST_SYNC) },
                                onOpenResult = { navController.navigate(ROUTE_MATCH_RESULT) }
                            )
                        }
                    }

                    composable(ROUTE_HOST_SYNC) {
                        HostLiveSyncScreen(
                            viewModel = viewModel,
                            syncSession = syncSession,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_JOIN_SYNC) {
                        JoinLiveMatchScreen(
                            viewModel = viewModel,
                            discoveredWifiRooms = discoveredWifiRooms,
                            discoveredBtDevices = discoveredBtDevices,
                            snackbarMessage = snackbarMessage,
                            onBack = { navController.popBackStack() },
                            onJoinedNavigateToMatch = {
                                navController.navigate(ROUTE_MATCH_WORKSPACE) {
                                    popUpTo(ROUTE_JOIN_SYNC) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(ROUTE_MATCH_RESULT) {
                        val computed = computedActiveMatch
                        if (computed == null) {
                            WaitingForSyncPlaceholder(
                                statusText = "Loading match summary...",
                                onBack = { navController.popBackStack(ROUTE_HOME, inclusive = false) }
                            )
                        } else {
                            MatchResultScreen(
                                computed = computed,
                                canScoreHere = syncSession.canScoreHere,
                                onBack = { navController.popBackStack() },
                                onViewScorecard = { navController.popBackStack() },
                                onStartSuperOver = {
                                    viewModel.startSuperOver()
                                    navController.popBackStack()
                                },
                                onNewMatch = {
                                    navController.navigate(ROUTE_NEW_MATCH) {
                                        popUpTo(ROUTE_HOME) { inclusive = false }
                                    }
                                },
                                onBackHome = {
                                    navController.popBackStack(ROUTE_HOME, inclusive = false)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WaitingForSyncPlaceholder(
    statusText: String,
    onBack: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(text = statusText, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onBack) {
                Text("Cancel")
            }
        }
    }
}
