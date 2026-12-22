package com.drivepulse.app.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivepulse.app.domain.SafetyScoreCalculator
import com.drivepulse.app.ui.theme.AmberWarning
import com.drivepulse.app.ui.theme.CoralDanger
import com.drivepulse.app.ui.theme.CyanAccent
import com.drivepulse.app.ui.theme.EmeraldAccent
import com.drivepulse.app.ui.theme.ObsidianBg
import com.drivepulse.app.ui.theme.SlateBorder
import com.drivepulse.app.ui.theme.SlateSurface
import com.drivepulse.app.ui.theme.TextPrimary
import com.drivepulse.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JourneyDetailScreen(
    summary: JourneySummary,
    onBack: () -> Unit,
    onOpenLeg: (Long) -> Unit,
    onUngroup: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scoreColor = when {
        summary.combinedSafetyScore >= 80 -> EmeraldAccent
        summary.combinedSafetyScore >= 60 -> AmberWarning
        else -> CoralDanger
    }
    val rating = SafetyScoreCalculator.ratingFor(summary.combinedSafetyScore)
    val rangeDateFmt = SimpleDateFormat("MMM d", Locale.getDefault())
    val legDateFmt = SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault())

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                title = { Text(summary.journey.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onUngroup) {
                        Icon(
                            imageVector = Icons.Rounded.LinkOff,
                            contentDescription = "Ungroup journey",
                            tint = AmberWarning
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ObsidianBg,
                    titleContentColor = TextPrimary,
                    navigationIconContentColor = TextPrimary
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(106.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(SlateBorder, 0f, 360f, false, style = stroke)
                                drawArc(
                                    color = scoreColor,
                                    startAngle = -90f,
                                    sweepAngle = (summary.combinedSafetyScore.coerceIn(0, 100) / 100f) * 360f,
                                    useCenter = false,
                                    style = stroke
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = summary.combinedSafetyScore.toString(),
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimary
                                )
                                Text(text = "/ 100", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${summary.legs.size} clubbed legs",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanAccent
                            )
                            Text(
                                text = "${rangeDateFmt.format(Date(summary.earliestStartMillis))} – ${rangeDateFmt.format(Date(summary.latestStartMillis))}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = scoreColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = rating.label,
                                    color = scoreColor,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        JourneyMetricTile(
                            icon = Icons.Rounded.Route,
                            label = "Total Distance",
                            value = String.format(Locale.US, "%.1f km", summary.totalDistanceKm),
                            tint = CyanAccent,
                            modifier = Modifier.weight(1f)
                        )
                        JourneyMetricTile(
                            icon = Icons.Rounded.Schedule,
                            label = "Total Time",
                            value = formatMinutes(summary.totalDurationMinutes),
                            tint = EmeraldAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        JourneyMetricTile(
                            icon = Icons.Rounded.Speed,
                            label = "Avg Speed",
                            value = String.format(Locale.US, "%.1f km/h", summary.avgSpeedKmh),
                            tint = AmberWarning,
                            modifier = Modifier.weight(1f)
                        )
                        JourneyMetricTile(
                            icon = Icons.Rounded.TrendingUp,
                            label = "Top Speed",
                            value = String.format(Locale.US, "%.1f km/h", summary.topSpeedKmh),
                            tint = CoralDanger,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Individual Legs (${summary.legs.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            items(items = summary.legs, key = { it.id }) { leg ->
                val legColor = when {
                    leg.safetyScore >= 80 -> EmeraldAccent
                    leg.safetyScore >= 60 -> AmberWarning
                    else -> CoralDanger
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenLeg(leg.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = legColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = leg.safetyScore.toString(),
                                    color = legColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = leg.tripName.ifBlank { legDateFmt.format(Date(leg.startTimeMillis)) },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.1f km • %d min • Top %.0f km/h",
                                    leg.distanceKm,
                                    leg.durationMinutes,
                                    leg.topSpeedKmh
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JourneyMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun formatMinutes(minutes: Int): String {
    val hrs = minutes / 60
    val rem = minutes % 60
    return if (hrs > 0) "${hrs}h ${rem}m" else "${rem} min"
}
