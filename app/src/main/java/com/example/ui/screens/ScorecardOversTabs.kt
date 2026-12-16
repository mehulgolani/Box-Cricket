package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.BallEvent
import com.example.domain.model.ComputedInnings
import com.example.domain.model.ComputedMatch
import com.example.ui.components.BallChip
import com.example.ui.components.RunsPerOverBarChart
import com.example.ui.components.WormComparisonChart
import com.example.ui.theme.LocalBoxCricketColors
import com.example.ui.theme.TabularStatStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScorecardTabContent(computed: ComputedMatch) {
    val customColors = LocalBoxCricketColors.current
    val inningsList = computed.inningsList
    var selectedInningsIdx by remember(computed.match.id, inningsList.size) {
        mutableIntStateOf(computed.match.currentInningsIndex.coerceIn(0, (inningsList.size - 1).coerceAtLeast(0)))
    }
    val innings = inningsList.getOrNull(selectedInningsIdx) ?: computed.currentInnings

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .testTag("scorecard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (inningsList.size > 1) {
            item(key = "innings_switcher") {
                InningsSwitcherRow(
                    inningsList = inningsList,
                    selectedIndex = selectedInningsIdx,
                    onSelect = { selectedInningsIdx = it }
                )
            }
        }

        // Team Total Header
        item(key = "team_header") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = innings.battingTeam.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = customColors.emerald
                        )
                        Text(
                            text = "CRR ${"%.1f".format(innings.currentRunRate)}" +
                                (innings.target?.let { " • Target $it" } ?: ""),
                            style = MaterialTheme.typography.labelMedium,
                            color = customColors.muted
                        )
                    }
                    Text(
                        text = "${innings.totalRuns}/${innings.wickets} (${innings.oversDisplay})",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Batting Table
        item(key = "batting_table") {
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
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Batter", style = MaterialTheme.typography.labelMedium, color = customColors.muted, modifier = Modifier.weight(2.2f))
                        StatHeader("R", Modifier.weight(0.7f))
                        StatHeader("B", Modifier.weight(0.7f))
                        StatHeader("4s", Modifier.weight(0.6f))
                        StatHeader("6s", Modifier.weight(0.6f))
                        StatHeader("SR", Modifier.weight(0.95f))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    innings.batterStats.forEachIndexed { idx, b ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (b.isStriker && !b.isOut) "${b.name}*" else b.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (b.isOnCrease) FontWeight.Bold else FontWeight.Medium,
                                    color = if (b.isOnCrease) customColors.emerald else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(2.2f)
                                )
                                StatCell("${b.runs}", Modifier.weight(0.7f), bold = true)
                                StatCell("${b.ballsFaced}", Modifier.weight(0.7f))
                                StatCell("${b.fours}", Modifier.weight(0.6f))
                                StatCell("${b.sixes}", Modifier.weight(0.6f))
                                StatCell("${b.strikeRate.toInt()}", Modifier.weight(0.95f))
                            }
                            Text(
                                text = b.dismissalText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (b.isOut) customColors.red else customColors.muted
                            )
                        }
                        if (idx < innings.batterStats.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Extras", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${innings.extras.total} (Wd ${innings.extras.wides}, Nb ${innings.extras.noBalls}, B ${innings.extras.byes}, Lb ${innings.extras.legByes}, Ot ${innings.extras.overthrows})",
                            style = MaterialTheme.typography.bodySmall,
                            color = customColors.muted
                        )
                    }
                }
            }
        }

        // Fall of Wickets
        if (innings.fallOfWickets.isNotEmpty()) {
            item(key = "fow") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Fall of Wickets", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            innings.fallOfWickets.forEach { fow ->
                                Surface(
                                    color = customColors.surfaceElevated,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = "${fow.wicketNumber}-${fow.scoreAtFall} (${fow.batterName}, ${fow.overDisplay})",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bowling Table
        if (innings.bowlerStats.isNotEmpty()) {
            item(key = "bowling_table") {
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
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Bowler", style = MaterialTheme.typography.labelMedium, color = customColors.muted, modifier = Modifier.weight(2.2f))
                            StatHeader("O", Modifier.weight(0.8f))
                            StatHeader("R", Modifier.weight(0.75f))
                            StatHeader("W", Modifier.weight(0.7f))
                            StatHeader("Econ", Modifier.weight(0.95f))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                        innings.bowlerStats.forEachIndexed { idx, bw ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bw.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (bw.playerId == innings.currentBowlerId) FontWeight.Bold else FontWeight.Medium,
                                    color = if (bw.playerId == innings.currentBowlerId) customColors.blue else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(2.2f)
                                )
                                StatCell(bw.oversDisplay, Modifier.weight(0.8f))
                                StatCell("${bw.runsConceded}", Modifier.weight(0.75f))
                                StatCell("${bw.wickets}", Modifier.weight(0.7f), bold = true)
                                StatCell("%.1f".format(bw.economy), Modifier.weight(0.95f))
                            }
                            if (idx < innings.bowlerStats.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            }
                        }
                    }
                }
            }
        }

        // Partnerships
        if (innings.partnerships.isNotEmpty()) {
            item(key = "partnerships") {
                val maxPartnership = (innings.partnerships.maxOfOrNull { it.runs } ?: 1).coerceAtLeast(1)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Partnerships", style = MaterialTheme.typography.titleMedium)
                        innings.partnerships.forEach { p ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${p.batter1Name} & ${p.batter2Name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${p.runs} (${p.balls})",
                                        style = TabularStatStyle,
                                        color = customColors.emerald
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (p.runs.toFloat() / maxPartnership.toFloat()).coerceIn(0.04f, 1f) },
                                    color = customColors.emerald,
                                    trackColor = customColors.surfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OversTabContent(
    computed: ComputedMatch,
    canEdit: Boolean,
    onBallClick: (BallEvent) -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    val inningsList = computed.inningsList
    var selectedInningsIdx by remember(computed.match.id, inningsList.size) {
        mutableIntStateOf(computed.match.currentInningsIndex.coerceIn(0, (inningsList.size - 1).coerceAtLeast(0)))
    }
    var chartMode by remember { mutableIntStateOf(0) } // 0 = Bar, 1 = Worm
    val innings = inningsList.getOrNull(selectedInningsIdx) ?: computed.currentInnings

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .testTag("overs_review_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (inningsList.size > 1) {
            item(key = "overs_innings_switcher") {
                InningsSwitcherRow(
                    inningsList = inningsList,
                    selectedIndex = selectedInningsIdx,
                    onSelect = { selectedInningsIdx = it }
                )
            }
        }

        if (innings.overs.isEmpty()) {
            item(key = "no_overs") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No balls bowled in this innings yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = customColors.muted
                        )
                    }
                }
            }
        } else {
            val reversedOvers = innings.overs.reversed()
            item(key = "overs_timeline_card") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Table Column Header: Over | Balls | Runs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(customColors.surfaceElevated.copy(alpha = 0.75f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Over",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = customColors.muted,
                                modifier = Modifier.width(56.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Balls",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = customColors.muted
                                )
                                if (canEdit) {
                                    Text(
                                        text = "Tap ball to edit",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = customColors.muted
                                    )
                                }
                            }
                            Text(
                                text = "Runs",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = customColors.muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(44.dp)
                            )
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            thickness = 1.dp
                        )

                        reversedOvers.forEachIndexed { idx, over ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .padding(start = 12.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left Column: Ov X + cumulative score
                                Column(
                                    modifier = Modifier
                                        .width(56.dp)
                                        .padding(vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Ov ${over.overNumber}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${over.cumulativeScore}-${over.cumulativeWickets}",
                                        style = TabularStatStyle,
                                        color = customColors.muted
                                    )
                                }

                                // Middle Column: Bowler to Batters + compact rounded-square balls
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val matchupText = if (over.battersSummary.isNotBlank()) {
                                        "${over.bowlerName} to ${over.battersSummary}"
                                    } else {
                                        over.bowlerName
                                    }
                                    Text(
                                        text = matchupText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = customColors.muted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        over.balls.forEach { chip ->
                                            BallChip(
                                                ball = chip,
                                                chipSize = 26.dp,
                                                compactSquare = true,
                                                onClick = if (canEdit) {
                                                    { onBallClick(chip.event) }
                                                } else {
                                                    null
                                                }
                                            )
                                        }
                                    }
                                }

                                // Vertical separator before Runs column
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                )

                                // Right Column: Runs in over
                                Box(
                                    modifier = Modifier
                                        .width(44.dp)
                                        .fillMaxHeight(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${over.runsInOver}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            if (idx < reversedOvers.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                    thickness = 1.dp
                                )
                            }
                        }
                    }
                }
            }

            // Chart Card (Run-rate / Worm)
            item(key = "charts_card") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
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
                            Text("Innings Progression", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = chartMode == 0,
                                    onClick = { chartMode = 0 },
                                    label = { Text("Per Over") }
                                )
                                FilterChip(
                                    selected = chartMode == 1,
                                    onClick = { chartMode = 1 },
                                    label = { Text("Worm") }
                                )
                            }
                        }

                        if (chartMode == 0) {
                            RunsPerOverBarChart(overs = innings.overs)
                        } else {
                            val inn1 = inningsList.getOrNull(0)
                            val inn2 = inningsList.getOrNull(1)
                            WormComparisonChart(
                                innings1Overs = inn1?.overs.orEmpty(),
                                innings2Overs = inn2?.overs.orEmpty(),
                                team1Name = inn1?.battingTeam?.name ?: "Innings 1",
                                team2Name = inn2?.battingTeam?.name
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun InningsSwitcherRow(
    inningsList: List<ComputedInnings>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val customColors = LocalBoxCricketColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        inningsList.forEachIndexed { idx, inn ->
            val selected = selectedIndex == idx
            val innTag = when {
                inn.setup.superOver -> "SO"
                idx == 0 -> "1st inn"
                else -> "2nd inn"
            }
            Surface(
                selected = selected,
                onClick = { onSelect(idx) },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) customColors.emeraldContainer.copy(alpha = if (customColors.isDark) 0.45f else 0.55f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) customColors.emerald else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(
                        text = "${inn.battingTeam.name} ($innTag)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) customColors.emerald else customColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StatHeader(text: String, modifier: Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = LocalBoxCricketColors.current.muted,
        textAlign = TextAlign.End,
        modifier = modifier
    )
}

@Composable
private fun StatCell(text: String, modifier: Modifier, bold: Boolean = false) {
    Text(
        text = text,
        style = TabularStatStyle,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.End,
        modifier = modifier
    )
}
