package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ComputedMatch
import com.example.ui.theme.LocalBoxCricketColors
import com.example.ui.theme.TabularStatStyle
import com.example.util.ShareExportHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchResultScreen(
    computed: ComputedMatch,
    canScoreHere: Boolean,
    onBack: () -> Unit,
    onViewScorecard: () -> Unit,
    onStartSuperOver: () -> Unit,
    onNewMatch: () -> Unit,
    onBackHome: () -> Unit
) {
    val context = LocalContext.current
    val customColors = LocalBoxCricketColors.current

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
                title = { Text("Match Result", style = MaterialTheme.typography.titleLarge) }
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
                // Winner Hero Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(customColors.emeraldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "Match Trophy",
                                tint = customColors.emerald,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = computed.resultText ?: "Match Completed",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = customColors.emerald,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("match_result_banner")
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            computed.inningsList.forEach { inn ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(customColors.surfaceElevated)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (inn.setup.superOver) "${inn.battingTeam.name} (SO)" else inn.battingTeam.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${inn.totalRuns}/${inn.wickets} (${inn.oversDisplay} ov)",
                                        style = TabularStatStyle,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Tie -> Optional Super Over
                if (computed.isTied && canScoreHere) {
                    Button(
                        onClick = onStartSuperOver,
                        colors = ButtonDefaults.buttonColors(containerColor = customColors.amber),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("play_super_over_button")
                    ) {
                        Icon(Icons.Outlined.Replay, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Play 1-Over Super Over",
                            color = MaterialTheme.colorScheme.onTertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Top Performers
                computed.topBatter?.let { top ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "TOP BATTER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = customColors.emerald,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(top.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${top.fours} fours • ${top.sixes} sixes • SR ${top.strikeRate.toInt()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = customColors.muted
                                )
                            }
                            Text(
                                text = "${top.runs} (${top.ballsFaced})",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = customColors.emerald
                            )
                        }
                    }
                }

                computed.bestBowler?.let { best ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "BEST BOWLER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = customColors.blue,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(best.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Econ ${"%.1f".format(best.economy)} • ${best.oversDisplay} overs",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = customColors.muted
                                )
                            }
                            Text(
                                text = "${best.wickets}-${best.runsConceded}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = customColors.blue
                            )
                        }
                    }
                }

                // Share & Export Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { ShareExportHelper.shareMatchSummaryImage(context, computed) },
                        colors = ButtonDefaults.buttonColors(containerColor = customColors.emerald),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("share_image_button")
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.share_image), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { ShareExportHelper.exportMatchPdf(context, computed) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.export_pdf), fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onViewScorecard,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("view_scorecard_button")
                ) {
                    Icon(Icons.Outlined.Assessment, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("View Full Scorecard")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onNewMatch,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text(stringResource(R.string.new_match))
                    }
                    OutlinedButton(
                        onClick = onBackHome,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Icon(Icons.Outlined.Home, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.nav_home))
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
