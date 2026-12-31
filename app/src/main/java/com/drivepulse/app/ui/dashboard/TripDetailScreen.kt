package com.drivepulse.app.ui.dashboard

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.domain.RouteComparison
import com.drivepulse.app.domain.SafetyScoreCalculator
import com.drivepulse.app.domain.TelemetryFilters
import com.drivepulse.app.domain.TripNameResolver
import com.drivepulse.app.ui.theme.ActionButtonBorder
import com.drivepulse.app.ui.theme.ActionButtonFill
import com.drivepulse.app.ui.theme.AmberWarning
import com.drivepulse.app.ui.theme.CoolSilver
import com.drivepulse.app.ui.theme.CoralMuted
import com.drivepulse.app.ui.theme.CoralSoft
import com.drivepulse.app.ui.theme.HairlineBorder
import com.drivepulse.app.ui.theme.IndigoSurfaceElevated
import com.drivepulse.app.ui.theme.LavenderAccent
import com.drivepulse.app.ui.theme.NeutralBarFill
import com.drivepulse.app.ui.theme.ObsidianBg
import com.drivepulse.app.ui.theme.OrchidSoft
import com.drivepulse.app.ui.theme.QuietMutedGrey
import com.drivepulse.app.ui.theme.SageMint
import com.drivepulse.app.ui.theme.SlateControlBorder
import com.drivepulse.app.ui.theme.SlateControlFill
import com.drivepulse.app.ui.theme.TextMuted
import com.drivepulse.app.ui.theme.TextPrimary
import com.drivepulse.app.ui.theme.TextSecondary
import com.drivepulse.app.ui.theme.UnlitBarTrack
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripDetailScreen(
    trip: DriveSession,
    events: List<DriveEvent>,
    routeComparison: RouteComparison?,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onUpdateTripNameAndNote: (name: String, note: String) -> Unit,
    onSavePlace: (name: String, lat: Double, lng: Double) -> Unit = { _, _, _ -> }
) {
    BackHandler(onBack = onBack)

    var showEditDialog by remember { mutableStateOf(false) }
    var editName by remember(trip.id, trip.tripName) { mutableStateOf(trip.tripName) }
    var editNote by remember(trip.id, trip.note) { mutableStateOf(trip.note) }
    var pendingSavePlaceTarget by remember { mutableStateOf<Triple<String, Double, Double>?>(null) }
    var placeNameInput by remember { mutableStateOf("") }

    val breakdown = SafetyScoreCalculator.calculateBreakdown(
        distanceKm = trip.distanceKm,
        harshBrakeCount = trip.harshBrakeCount,
        rapidAccelerationCount = trip.rapidAccelerationCount,
        screenDistractionCount = trip.screenDistractionCount
    )
    val rating = SafetyScoreCalculator.ratingFor(trip.safetyScore)
    val scoreColor = scoreAccentColor(trip.safetyScore)

    val titleText = TripNameResolver.displayTitle(trip.tripName, trip.startTimeMillis)
    val subtitleText = remember(trip.startTimeMillis, trip.endTimeMillis) {
        TripNameResolver.formatTripTimeRangeSubtitle(trip.startTimeMillis, trip.endTimeMillis)
    }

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

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = titleText,
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        IconButton(
                            onClick = {
                                editName = trip.tripName
                                editNote = trip.note
                                showEditDialog = true
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit trip name and note",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = subtitleText,
                        color = TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                    if (trip.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = trip.note,
                            color = CoolSilver,
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete trip",
                        tint = CoralSoft.copy(alpha = 0.9f)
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
            contentPadding = PaddingValues(top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Editorial Pulse Hero — full width so the soft radial glow never clips at horizontal padding
            item {
                PulseAmbientHeroBox(
                    score = trip.safetyScore,
                    centerXFraction = 0.5f,
                    centerYFraction = 0.42f,
                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = trip.safetyScore.toString(),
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

                        ScoreStatusPill(rating = rating, score = trip.safetyScore)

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
                                score = trip.safetyScore,
                                segmentCount = 24,
                                barHeight = 24.dp
                            )
                        }
                    }
                }
            }

            // Unified 4-metric Trip Computer strip
            item {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    UnifiedTripComputerStrip(
                        metrics = listOf(
                            String.format(Locale.US, "%.1f km", trip.distanceKm) to "Distance",
                            TelemetryFilters.formatDurationMinutes(trip.durationMinutes, compact = false) to "Duration",
                            String.format(Locale.US, "%.0f km/h", trip.avgSpeedKmh) to "Avg",
                            String.format(Locale.US, "%.0f km/h", trip.topSpeedKmh) to "Top"
                        )
                    )
                }
            }

            // Slim Moving vs Traffic bar
            if (trip.movingSeconds > 0 || trip.stoppedSeconds > 0) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                        TrafficSplitSection(
                            movingSeconds = trip.movingSeconds,
                            stoppedSeconds = trip.stoppedSeconds,
                            stopCount = trip.stopCount,
                            longestStopSeconds = trip.longestStopSeconds
                        )
                    }
                }
            }

            // Route Intelligence
            routeComparison?.let { comparison ->
                item {
                    Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                        RouteIntelligenceSection(
                            tripDurationMin = trip.durationMinutes,
                            comparison = comparison
                        )
                    }
                }
            }

            // Driving Event Timeline
            item {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    EventTimelineSection(events = events)
                }
            }

            // Score Breakdown
            item {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    TonalSectionCard(verticalSpacing = 12.dp) {
                        SectionMicroHeader(
                            icon = Icons.Rounded.Shield,
                            title = "Score Breakdown"
                        )

                        BreakdownRow("Base Score", "Starting score", "+100 pts", TextPrimary)
                        BreakdownRow(
                            "Harsh Brakes",
                            "${trip.harshBrakeCount} events (-5 / 10 km)",
                            formatDeduction(breakdown.harshBrakeDeduction),
                            if (breakdown.harshBrakeDeduction > 0.05f) CoralMuted else QuietMutedGrey
                        )
                        BreakdownRow(
                            "Rapid Accelerations",
                            "${trip.rapidAccelerationCount} events (-3 / 10 km)",
                            formatDeduction(breakdown.rapidAccelDeduction),
                            if (breakdown.rapidAccelDeduction > 0.05f) CoralMuted else QuietMutedGrey
                        )
                        BreakdownRow(
                            "Screen Unlocks (>15 km/h)",
                            "${trip.screenDistractionCount} events (-2 each)",
                            formatDeduction(breakdown.distractionDeduction),
                            if (breakdown.distractionDeduction > 0.05f) CoralMuted else QuietMutedGrey
                        )

                        HorizontalDivider(color = HairlineBorder)

                        val finalScoreColor = when {
                            trip.safetyScore == 100 -> SageMint
                            trip.safetyScore >= 80 -> TextPrimary
                            else -> AmberWarning
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Final Safety Score",
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${trip.safetyScore} / 100",
                                style = TabularStyle.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = finalScoreColor
                                )
                            )
                        }
                    }
                }
            }

            // Driving Insight
            item {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    TonalSectionCard(verticalSpacing = 8.dp) {
                        SectionMicroHeader(
                            icon = Icons.Rounded.Lightbulb,
                            title = "Driving Insight"
                        )
                        Text(
                            text = buildCoachingTip(trip),
                            color = TextSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        val hasStartCoords = trip.startLat != null && trip.startLng != null
        val hasEndCoords = trip.endLat != null && trip.endLng != null
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = IndigoSurfaceElevated,
            titleContentColor = TextPrimary,
            title = { Text("Edit Trip", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Trip name", color = TextSecondary) },
                        placeholder = { Text("e.g., Chitilappilly → Thrissur", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = OrchidSoft,
                            unfocusedBorderColor = HairlineBorder,
                            cursorColor = LavenderAccent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNote,
                        onValueChange = { editNote = it.replace("\n", " ").take(120) },
                        label = { Text("1-line note (optional)", color = TextSecondary) },
                        placeholder = { Text("e.g., Heavy rain near Round", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = OrchidSoft,
                            unfocusedBorderColor = HairlineBorder,
                            cursorColor = LavenderAccent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (hasStartCoords || hasEndCoords) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (hasStartCoords) {
                                OutlinedButton(
                                    onClick = {
                                        val suggested = editName.split("→").firstOrNull()?.trim()
                                            ?.takeIf { it.isNotBlank() && !it.startsWith("Drive around") }
                                            ?: ""
                                        placeNameInput = suggested
                                        pendingSavePlaceTarget = Triple("Start", trip.startLat!!, trip.startLng!!)
                                        showEditDialog = false
                                    },
                                    border = BorderStroke(1.dp, ActionButtonBorder),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = ActionButtonFill,
                                        contentColor = TextPrimary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddLocationAlt,
                                        contentDescription = null,
                                        tint = CoolSilver,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Save Start as Place", fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                            if (hasEndCoords) {
                                OutlinedButton(
                                    onClick = {
                                        val suggested = editName.split("→").getOrNull(1)?.trim()
                                            ?.takeIf { it.isNotBlank() }
                                            ?: ""
                                        placeNameInput = suggested
                                        pendingSavePlaceTarget = Triple("End", trip.endLat!!, trip.endLng!!)
                                        showEditDialog = false
                                    },
                                    border = BorderStroke(1.dp, ActionButtonBorder),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = ActionButtonFill,
                                        contentColor = TextPrimary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddLocationAlt,
                                        contentDescription = null,
                                        tint = CoolSilver,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Save End as Place", fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateTripNameAndNote(editName, editNote)
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SlateControlFill,
                        contentColor = TextPrimary
                    ),
                    border = BorderStroke(1.dp, SlateControlBorder),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    pendingSavePlaceTarget?.let { (endpointLabel, lat, lng) ->
        AlertDialog(
            onDismissRequest = { pendingSavePlaceTarget = null },
            containerColor = IndigoSurfaceElevated,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Save $endpointLabel as Place", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = String.format(Locale.US, "Matches trips starting or ending within 300 m of %.4f, %.4f.", lat, lng),
                        fontSize = 12.5.sp,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = placeNameInput,
                        onValueChange = { placeNameInput = it.take(40) },
                        label = { Text("Place name", color = TextSecondary) },
                        placeholder = { Text("e.g., Chitilappilly, Office", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = SlateControlBorder,
                            unfocusedBorderColor = HairlineBorder,
                            cursorColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = placeNameInput.isNotBlank(),
                    onClick = {
                        onSavePlace(placeNameInput.trim(), lat, lng)
                        pendingSavePlaceTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SlateControlFill,
                        contentColor = TextPrimary
                    ),
                    border = BorderStroke(1.dp, SlateControlBorder),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Place", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSavePlaceTarget = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun TrafficSplitSection(
    movingSeconds: Int,
    stoppedSeconds: Int,
    stopCount: Int,
    longestStopSeconds: Int
) {
    val total = (movingSeconds + stoppedSeconds).coerceAtLeast(1)
    val movingFraction = (movingSeconds.toFloat() / total).coerceIn(0.04f, 0.96f)
    val stoppedPct = ((stoppedSeconds.toFloat() / total) * 100f).roundToInt()
    val movingLabel = formatCompactMinutes(movingSeconds)
    val trafficLabel = formatCompactMinutes(stoppedSeconds)

    val stopsDetail = buildString {
        if (stopCount > 0) {
            append("$stopCount ${if (stopCount == 1) "stop" else "stops"}")
        }
        if (longestStopSeconds > 0) {
            if (isNotEmpty()) append(" · ")
            append("longest ${formatStopDuration(longestStopSeconds)}")
        }
    }

    TonalSectionCard(verticalSpacing = 10.dp) {
        SectionMicroHeader(
            icon = Icons.Rounded.DirectionsCar,
            title = "Moving vs. Traffic"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$movingLabel moving",
                style = TabularStyle.copy(
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = "$trafficLabel traffic ($stoppedPct%)",
                style = TabularStyle.copy(
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(UnlitBarTrack)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(movingFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(NeutralBarFill)
            )
        }

        if (stopsDetail.isNotEmpty()) {
            Text(
                text = stopsDetail,
                style = TabularStyle.copy(
                    color = TextMuted,
                    fontSize = 12.sp
                )
            )
        }
    }
}

private fun formatStopDuration(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return when {
        mins > 0 && secs > 0 -> "${mins}m ${secs}s"
        mins > 0 -> "${mins}m"
        else -> "${secs}s"
    }
}

@Composable
private fun RouteIntelligenceSection(
    tripDurationMin: Int,
    comparison: RouteComparison
) {
    val deltaText = when {
        comparison.durationDeltaMinutes > 0 -> "(+${comparison.durationDeltaMinutes} min)"
        comparison.durationDeltaMinutes < 0 -> "(${comparison.durationDeltaMinutes} min)"
        else -> "(on average)"
    }
    val deltaColor = when {
        comparison.durationDeltaMinutes > 0 -> CoralMuted
        comparison.durationDeltaMinutes < 0 -> SageMint
        else -> TextSecondary
    }

    TonalSectionCard(verticalSpacing = 6.dp) {
        SectionMicroHeader(
            icon = Icons.Rounded.Route,
            title = "Route Intelligence"
        )
        Text(
            text = "${comparison.tripCount} drives on this route",
            color = TextMuted,
            fontSize = 12.5.sp
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "$tripDurationMin min this trip vs ${comparison.avgDurationMinutes} min avg",
                style = TabularStyle.copy(
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Text(
                text = deltaText,
                style = TabularStyle.copy(
                    color = deltaColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
        Text(
            text = String.format(
                Locale.US,
                "Avg %.0f km/h  ·  Avg Stopped %dm  ·  Avg Score %d",
                comparison.avgSpeedKmh,
                comparison.avgStoppedMinutes,
                comparison.avgSafetyScore
            ),
            style = TabularStyle.copy(color = TextSecondary, fontSize = 12.5.sp)
        )
    }
}

@Composable
private fun EventTimelineSection(events: List<DriveEvent>) {
    val context = LocalContext.current
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val hasAnyLocation = events.any { it.latitude != null && it.longitude != null }

    TonalSectionCard(verticalSpacing = 6.dp) {
        SectionMicroHeader(
            icon = Icons.Rounded.Timeline,
            title = "Driving Event Timeline"
        )
        if (hasAnyLocation) {
            Text(
                text = "Tap any pin to open in Google Maps",
                color = TextMuted,
                fontSize = 12.sp
            )
        }

        if (events.isEmpty()) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircleOutline,
                    contentDescription = null,
                    tint = CoolSilver,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp)
                )
                Text(
                    text = "Clean drive — no harsh braking, rapid acceleration, or screen-unlock events recorded.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            events.forEachIndexed { idx, ev ->
                if (idx > 0) {
                    HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
                }

                val (label, dotColor, detail) = when (ev.eventType) {
                    "HARSH_BRAKE" -> Triple(
                        "Harsh Brake",
                        CoralSoft,
                        String.format(
                            Locale.US,
                            "%.0f → %.0f km/h (%.1f m/s²)",
                            ev.speedBeforeKmh,
                            ev.speedAfterKmh,
                            ev.deltaMps2
                        )
                    )
                    "RAPID_ACCEL" -> Triple(
                        "Rapid Acceleration",
                        AmberWarning,
                        String.format(
                            Locale.US,
                            "%.0f → %.0f km/h (+%.1f m/s²)",
                            ev.speedBeforeKmh,
                            ev.speedAfterKmh,
                            ev.deltaMps2
                        )
                    )
                    else -> Triple(
                        "Screen Unlock",
                        LavenderAccent,
                        String.format(Locale.US, "Phone unlocked at %.0f km/h", ev.speedAfterKmh)
                    )
                }

                val lat = ev.latitude
                val lng = ev.longitude
                val hasLocation = lat != null && lng != null
                val timeLabel = timeFmt.format(Date(ev.timestampMillis)).lowercase(Locale.getDefault())

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (hasLocation) {
                                Modifier.clickable {
                                    openEventInMaps(
                                        context = context,
                                        lat = lat,
                                        lng = lng,
                                        label = "$label ($timeLabel)"
                                    )
                                }
                            } else {
                                Modifier
                            }
                        )
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = label,
                            color = TextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = detail,
                            style = TabularStyle.copy(color = TextSecondary, fontSize = 12.5.sp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            style = TabularStyle.copy(color = TextMuted, fontSize = 12.sp)
                        )
                        if (hasLocation) {
                            Icon(
                                imageVector = Icons.Rounded.Place,
                                contentDescription = "Open in Google Maps",
                                tint = CoralSoft.copy(alpha = 0.92f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun openEventInMaps(
    context: Context,
    lat: Double,
    lng: Double,
    label: String
) {
    val encodedLabel = Uri.encode(label)
    val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
    val googleMapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    try {
        context.startActivity(googleMapsIntent)
        return
    } catch (_: ActivityNotFoundException) {
        // Fallback to any installed maps app
    }

    val genericMapsIntent = Intent(Intent.ACTION_VIEW, geoUri)
    try {
        context.startActivity(genericMapsIntent)
        return
    } catch (_: ActivityNotFoundException) {
        // Fallback to web maps
    }

    val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lng")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No maps app available", Toast.LENGTH_SHORT).show()
    }
}

private fun formatCompactMinutes(seconds: Int): String {
    val mins = seconds / 60
    return if (mins > 0) "${mins}m" else "${seconds}s"
}

@Composable
private fun BreakdownRow(
    label: String,
    detail: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = detail, color = TextMuted, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = TabularStyle.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                color = valueColor
            )
        )
    }
}

private fun formatDeduction(points: Float): String {
    if (points <= 0.05f) return "0 pts"
    val rounded = String.format(Locale.US, "%.1f", points).removeSuffix(".0")
    return "-$rounded pts"
}

private fun buildCoachingTip(trip: DriveSession): String {
    val distText = String.format(Locale.US, "%.1f km", trip.distanceKm)
    val totalSecs = trip.movingSeconds + trip.stoppedSeconds
    val stoppedPct = if (totalSecs > 0) {
        ((trip.stoppedSeconds.toFloat() / totalSecs) * 100f).roundToInt()
    } else {
        null
    }
    val trafficClause = if (stoppedPct != null && stoppedPct > 0) {
        ", with $stoppedPct% spent in traffic stops"
    } else if (stoppedPct == 0) {
        ", with smooth free-flowing movement throughout"
    } else {
        ""
    }

    val issues = mutableListOf<String>()
    if (trip.harshBrakeCount > 0) {
        issues += "${trip.harshBrakeCount} harsh ${if (trip.harshBrakeCount == 1) "brake" else "brakes"}"
    }
    if (trip.rapidAccelerationCount > 0) {
        issues += "${trip.rapidAccelerationCount} rapid ${if (trip.rapidAccelerationCount == 1) "acceleration" else "accelerations"}"
    }
    if (trip.screenDistractionCount > 0) {
        issues += "${trip.screenDistractionCount} screen ${if (trip.screenDistractionCount == 1) "unlock" else "unlocks"} above 15 km/h"
    }

    if (issues.isEmpty()) {
        return "Zero harsh events across $distText$trafficClause."
    }

    val joinedIssues = when (issues.size) {
        1 -> issues[0]
        2 -> "${issues[0]} and ${issues[1]}"
        else -> "${issues[0]}, ${issues[1]}, and ${issues[2]}"
    }
    val actionTip = when {
        trip.screenDistractionCount > 0 ->
            "Keeping the phone locked while moving protects both focus and your score."
        trip.harshBrakeCount >= trip.rapidAccelerationCount ->
            "Leaving slightly more following distance helps you coast early and brake more gently."
        else ->
            "Easing smoothly onto the throttle from stops helps steady your pace."
    }
    return "Logged $joinedIssues over $distText$trafficClause. $actionTip"
}
