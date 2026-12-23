package com.drivepulse.app.ui.dashboard

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivepulse.app.domain.SafetyScoreCalculator
import com.drivepulse.app.ui.theme.AmberWarning
import com.drivepulse.app.ui.theme.HairlineBorder
import com.drivepulse.app.ui.theme.LavenderAccent
import com.drivepulse.app.ui.theme.ObsidianBg
import com.drivepulse.app.ui.theme.TextMuted
import com.drivepulse.app.ui.theme.TextPrimary
import com.drivepulse.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun JourneyDetailScreen(
    summary: JourneySummary,
    onBack: () -> Unit,
    onOpenLeg: (Long) -> Unit,
    onUngroup: () -> Unit
) {
    BackHandler(onBack = onBack)

    val rating = SafetyScoreCalculator.ratingFor(summary.combinedSafetyScore)
    val rangeDateFmt = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val legDateFmt = remember { SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()) }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBg)
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = summary.journey.name,
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${summary.legs.size} clubbed legs • ${rangeDateFmt.format(Date(summary.earliestStartMillis))} – ${rangeDateFmt.format(Date(summary.latestStartMillis))}",
                        color = LavenderAccent,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onUngroup) {
                    Icon(
                        imageVector = Icons.Rounded.LinkOff,
                        contentDescription = "Ungroup journey",
                        tint = AmberWarning
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                PulseAmbientHeroBox(
                    score = summary.combinedSafetyScore,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = summary.combinedSafetyScore.toString(),
                                style = TabularStyle.copy(
                                    color = TextPrimary,
                                    fontSize = 58.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 60.sp
                                )
                            )
                            Text(
                                text = "/ 100",
                                style = TabularStyle.copy(
                                    color = TextMuted,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }

                        ScoreStatusPill(rating = rating, score = summary.combinedSafetyScore)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "PULSE",
                                color = TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.4.sp
                            )
                            PulseSegmentedMeter(
                                score = summary.combinedSafetyScore,
                                segmentCount = 24,
                                barHeight = 24.dp
                            )
                        }
                    }
                }
            }

            item {
                UnifiedTripComputerStrip(
                    metrics = listOf(
                        String.format(Locale.US, "%.1f km", summary.totalDistanceKm) to "Distance",
                        formatMinutes(summary.totalDurationMinutes) to "Total Time",
                        String.format(Locale.US, "%.0f km/h", summary.avgSpeedKmh) to "Avg",
                        String.format(Locale.US, "%.0f km/h", summary.topSpeedKmh) to "Top"
                    )
                )
            }

            item {
                HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Individual Legs (${summary.legs.size})",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            itemsIndexed(
                items = summary.legs,
                key = { _, leg -> leg.id }
            ) { index, leg ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (index > 0) {
                        HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenLeg(leg.id) }
                            .padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ScoreEdgeAccentBar(
                            score = leg.safetyScore,
                            modifier = Modifier.height(38.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier.width(40.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = leg.safetyScore.toString(),
                                style = TabularStyle.copy(
                                    color = scoreAccentColor(leg.safetyScore),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = leg.tripName.ifBlank { legDateFmt.format(Date(leg.startTimeMillis)) },
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (leg.note.isNotBlank()) {
                                Text(
                                    text = leg.note,
                                    color = LavenderAccent.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    fontStyle = FontStyle.Italic,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.1f km  ·  %d min  ·  Top %.0f km/h",
                                    leg.distanceKm,
                                    leg.durationMinutes,
                                    leg.topSpeedKmh
                                ),
                                style = TabularStyle.copy(color = TextSecondary, fontSize = 12.5.sp)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open leg",
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatMinutes(minutes: Int): String {
    val hrs = minutes / 60
    val rem = minutes % 60
    return if (hrs > 0) "${hrs}h ${rem}m" else "${rem}m"
}
