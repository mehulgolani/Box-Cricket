package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BallChipKind
import com.example.domain.model.BallDisplay
import com.example.domain.model.OverSummary
import com.example.ui.theme.LocalBoxCricketColors
import com.example.util.ShareExportHelper

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.unit.Dp

@Composable
fun BallChip(
    ball: BallDisplay,
    onClick: (() -> Unit)? = null,
    chipSize: Dp = 32.dp,
    compactSquare: Boolean = false,
    modifier: Modifier = Modifier
) {
    val customColors = LocalBoxCricketColors.current

    val bgColor: Color
    val contentColor: Color
    val borderStroke: BorderStroke?

    when (ball.kind) {
        BallChipKind.DOT -> {
            bgColor = if (customColors.isDark) Color(0xFF232B38) else Color(0xFFE0E5EC)
            contentColor = customColors.muted
            borderStroke = BorderStroke(
                1.dp,
                if (customColors.isDark) Color(0xFF333D4D) else Color(0xFFC9D1DC)
            )
        }
        BallChipKind.RUN_1_TO_3 -> {
            bgColor = if (customColors.isDark) customColors.surfaceElevated else Color(0xFFDCE2EB)
            contentColor = MaterialTheme.colorScheme.onSurface
            borderStroke = BorderStroke(
                1.dp,
                if (customColors.isDark) Color(0xFF394456) else Color(0xFFBFC8D6)
            )
        }
        BallChipKind.FOUR -> {
            bgColor = customColors.blue
            contentColor = Color.White
            borderStroke = null
        }
        BallChipKind.SIX -> {
            bgColor = customColors.emerald
            contentColor = Color.White
            borderStroke = null
        }
        BallChipKind.WICKET -> {
            bgColor = customColors.red
            contentColor = Color.White
            borderStroke = null
        }
        BallChipKind.EXTRA -> {
            bgColor = com.example.ui.theme.AmberExtras
            contentColor = com.example.ui.theme.OnAmber
            borderStroke = null
        }
    }

    val displayText = if (compactSquare && ball.kind == BallChipKind.DOT) "•" else ball.label
    val isSingleUnit = displayText.length <= 2
    val chipShape = when {
        compactSquare -> RoundedCornerShape(6.dp)
        isSingleUnit -> CircleShape
        else -> RoundedCornerShape(50)
    }
    val baseModifier = if (isSingleUnit) {
        modifier.size(chipSize)
    } else {
        modifier
            .defaultMinSize(minWidth = chipSize, minHeight = chipSize)
            .height(chipSize)
    }

    val boxModifier = if (onClick != null) {
        modifier
            .minimumInteractiveComponentSize()
            .then(
                if (isSingleUnit) {
                    Modifier.size(chipSize)
                } else {
                    Modifier
                        .defaultMinSize(minWidth = chipSize, minHeight = chipSize)
                        .height(chipSize)
                }
            )
            .clip(chipShape)
            .clickable(onClick = onClick)
    } else {
        baseModifier.clip(chipShape)
    }

    Surface(
        modifier = boxModifier.semantics {
            contentDescription = "Ball ${ball.label}"
        },
        shape = chipShape,
        color = bgColor,
        border = borderStroke
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = if (isSingleUnit) 0.dp else 6.dp)
        ) {
            Text(
                text = displayText,
                color = contentColor,
                fontSize = when {
                    displayText.length > 3 -> 10.sp
                    displayText.length > 2 -> 11.sp
                    compactSquare -> 12.sp
                    else -> 12.sp
                },
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
fun QrCodeCard(
    payload: String,
    modifier: Modifier = Modifier
) {
    val bitmap: Bitmap? = remember(payload) {
        ShareExportHelper.generateQrBitmap(payload, 440)
    }
    if (bitmap != null) {
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(16.dp),
            modifier = modifier
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Room QR Code",
                modifier = Modifier
                    .padding(12.dp)
                    .size(164.dp)
            )
        }
    }
}

@Composable
fun RunsPerOverBarChart(
    overs: List<OverSummary>,
    modifier: Modifier = Modifier
) {
    val customColors = LocalBoxCricketColors.current
    if (overs.isEmpty()) return

    val maxRuns = (overs.maxOfOrNull { it.runsInOver } ?: 1).coerceAtLeast(6)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val count = overs.size
            val slotWidth = size.width / count.coerceAtLeast(1)
            val barWidth = (slotWidth * 0.56f).coerceIn(14f, 44f)

            // Subtle baseline
            drawLine(
                color = customColors.muted.copy(alpha = 0.25f),
                start = Offset(0f, size.height - 2f),
                end = Offset(size.width, size.height - 2f),
                strokeWidth = 2f
            )

            overs.forEachIndexed { idx, over ->
                val ratio = (over.runsInOver.toFloat() / maxRuns.toFloat()).coerceIn(0.06f, 1f)
                val barHeight = (size.height - 16f) * ratio
                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight
                val barColor = if (over.wicketsInOver > 0) customColors.amber else customColors.emerald
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            overs.forEach { over ->
                Text(
                    text = "O${over.overNumber}\n${over.runsInOver}",
                    style = MaterialTheme.typography.labelSmall,
                    color = customColors.muted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun WormComparisonChart(
    innings1Overs: List<OverSummary>,
    innings2Overs: List<OverSummary>,
    team1Name: String,
    team2Name: String?,
    modifier: Modifier = Modifier
) {
    val customColors = LocalBoxCricketColors.current
    if (innings1Overs.isEmpty() && innings2Overs.isEmpty()) return

    val totalOvers = maxOf(innings1Overs.size, innings2Overs.size).coerceAtLeast(1)
    val maxScore = maxOf(
        innings1Overs.maxOfOrNull { it.cumulativeScore } ?: 0,
        innings2Overs.maxOfOrNull { it.cumulativeScore } ?: 0,
        10
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val stepX = size.width / totalOvers.toFloat()

            // Horizontal guide lines
            for (g in 1..3) {
                val gy = size.height - (size.height * (g / 3f))
                drawLine(
                    color = customColors.muted.copy(alpha = 0.16f),
                    start = Offset(0f, gy),
                    end = Offset(size.width, gy),
                    strokeWidth = 1.5f
                )
            }

            fun drawSeries(series: List<OverSummary>, lineColor: Color) {
                if (series.isEmpty()) return
                val path = Path().apply {
                    moveTo(0f, size.height)
                    series.forEachIndexed { idx, over ->
                        val x = (idx + 1) * stepX
                        val y = size.height - (over.cumulativeScore.toFloat() / maxScore.toFloat()) * (size.height - 12f)
                        lineTo(x, y)
                    }
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
                series.forEachIndexed { idx, over ->
                    val x = (idx + 1) * stepX
                    val y = size.height - (over.cumulativeScore.toFloat() / maxScore.toFloat()) * (size.height - 12f)
                    drawCircle(color = lineColor, radius = 7f, center = Offset(x, y))
                    if (over.wicketsInOver > 0) {
                        drawCircle(color = customColors.red, radius = 9f, center = Offset(x, y - 14f))
                    }
                }
            }

            drawSeries(innings1Overs, customColors.blue)
            drawSeries(innings2Overs, customColors.emerald)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = customColors.blue, label = team1Name)
            if (team2Name != null && innings2Overs.isNotEmpty()) {
                LegendDot(color = customColors.emerald, label = team2Name)
            }
            LegendDot(color = customColors.red, label = "Wicket")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalBoxCricketColors.current.muted
        )
    }
}
