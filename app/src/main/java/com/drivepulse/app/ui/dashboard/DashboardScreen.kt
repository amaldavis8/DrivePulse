package com.drivepulse.app.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.data.local.Journey
import com.drivepulse.app.data.local.PairedCarConfig
import com.drivepulse.app.domain.SafetyRating
import com.drivepulse.app.service.LiveTelemetryState
import com.drivepulse.app.ui.theme.AmberWarning
import com.drivepulse.app.ui.theme.CoralDanger
import com.drivepulse.app.ui.theme.CyanAccent
import com.drivepulse.app.ui.theme.EmeraldAccent
import com.drivepulse.app.ui.theme.ObsidianBg
import com.drivepulse.app.ui.theme.SlateBorder
import com.drivepulse.app.ui.theme.SlateSurface
import com.drivepulse.app.ui.theme.SlateSurfaceElevated
import com.drivepulse.app.ui.theme.TextPrimary
import com.drivepulse.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    pairedBluetoothDevices: List<BluetoothDeviceItem>,
    onSelectSummaryRange: (SummaryRange) -> Unit,
    onOpenTripDetail: (Long) -> Unit,
    onOpenJourneyDetail: (Long) -> Unit,
    onCreateJourneyFromTrips: (String, List<Long>) -> Unit,
    onStartActiveJourney: (String) -> Unit,
    onFinishActiveJourney: () -> Unit,
    onRefreshBluetoothDevices: () -> Unit,
    onSelectPairedCar: (String?, String?) -> Unit,
    onToggleRequireAndroidAuto: (Boolean) -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onToggleLiveTracking: () -> Unit
) {
    var showSettingsSheet by remember { mutableStateOf(false) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedTripIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var showStartJourneyDialog by remember { mutableStateOf(false) }
    var journeyNameInput by remember { mutableStateOf("") }

    val needsPermissionAttention =
        !uiState.readiness.hasBackgroundLocation || !uiState.readiness.isBatteryUnrestricted

    Scaffold(
        containerColor = ObsidianBg,
        bottomBar = {
            if (isSelectionMode) {
                Surface(
                    color = SlateSurfaceElevated,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedTripIds.size} selected",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    isSelectionMode = false
                                    selectedTripIds = emptySet()
                                }
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                enabled = selectedTripIds.isNotEmpty(),
                                onClick = {
                                    journeyNameInput = ""
                                    showGroupDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldAccent,
                                    contentColor = ObsidianBg
                                )
                            ) {
                                Text("Club into Journey", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                DashboardHeader(
                    monthTitle = uiState.currentMonthTitle,
                    totalTrips = uiState.totalTripsLogged,
                    isTracking = uiState.liveTelemetry.isTracking || uiState.liveTelemetry.awaitingAndroidAuto,
                    onToggleLiveTracking = onToggleLiveTracking,
                    onOpenSettings = {
                        onRefreshBluetoothDevices()
                        showSettingsSheet = true
                    }
                )
            }

            item {
                AnimatedVisibility(
                    visible = uiState.liveTelemetry.isTracking || uiState.liveTelemetry.awaitingAndroidAuto
                ) {
                    LiveTrackingBanner(live = uiState.liveTelemetry)
                }
            }

            uiState.activeJourney?.let { activeJourney ->
                item {
                    ActiveJourneyBanner(
                        journey = activeJourney,
                        onFinish = onFinishActiveJourney
                    )
                }
            }

            if (needsPermissionAttention) {
                item {
                    PermissionWarningBanner(
                        readiness = uiState.readiness,
                        onOpenLocationSettings = onOpenLocationSettings,
                        onOpenBatterySettings = onOpenBatterySettings
                    )
                }
            }

            item {
                SummaryRangeSelector(
                    selected = uiState.selectedRange,
                    onSelect = onSelectSummaryRange
                )
            }

            item {
                HeroSafetyCard(
                    rangeLabel = uiState.selectedRange.titleLabel,
                    score = uiState.overallSafetyScore,
                    rating = uiState.safetyRating,
                    tripCount = uiState.periodTripCount
                )
            }

            item {
                StatsRow(
                    distanceKm = uiState.totalDistanceKm,
                    hoursBehindWheel = uiState.totalHoursBehindWheel,
                    avgSpeedKmh = uiState.averageSpeedKmh
                )
            }

            uiState.longestTrip?.let { longest ->
                item {
                    LongestTripCard(
                        trip = longest,
                        rangeShortLabel = uiState.selectedRange.shortLabel,
                        onClick = { onOpenTripDetail(longest.id) }
                    )
                }
            }

            item {
                HabitBreakdownCard(
                    rangeLabel = uiState.selectedRange.titleLabel,
                    smoothBrakingRatio = uiState.smoothBrakingRatio,
                    harshBrakes = uiState.totalHarshBrakes,
                    smoothAccelerationRatio = uiState.smoothAccelerationRatio,
                    rapidAccelerations = uiState.totalRapidAccelerations,
                    focusRatio = uiState.focusRatio,
                    distractions = uiState.totalDistractions
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Drives",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                journeyNameInput = ""
                                showStartJourneyDialog = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Road Trip", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                isSelectionMode = !isSelectionMode
                                if (!isSelectionMode) selectedTripIds = emptySet()
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(if (isSelectionMode) "Done" else "Club", fontSize = 12.sp)
                        }
                    }
                }
            }

            items(
                items = uiState.feedItems,
                key = { item ->
                    when (item) {
                        is DriveFeedItem.SingleTrip -> "trip_${item.trip.id}"
                        is DriveFeedItem.JourneyGroup -> "journey_${item.summary.journey.id}"
                    }
                }
            ) { feedItem ->
                when (feedItem) {
                    is DriveFeedItem.JourneyGroup -> {
                        JourneyGroupCard(
                            summary = feedItem.summary,
                            onClick = { onOpenJourneyDetail(feedItem.summary.journey.id) }
                        )
                    }
                    is DriveFeedItem.SingleTrip -> {
                        val isChecked = selectedTripIds.contains(feedItem.trip.id)
                        RecentDriveCard(
                            trip = feedItem.trip,
                            selectionMode = isSelectionMode,
                            selected = isChecked,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedTripIds = if (isChecked) {
                                        selectedTripIds - feedItem.trip.id
                                    } else {
                                        selectedTripIds + feedItem.trip.id
                                    }
                                } else {
                                    onOpenTripDetail(feedItem.trip.id)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showGroupDialog) {
        AlertDialog(
            onDismissRequest = { showGroupDialog = false },
            containerColor = SlateSurface,
            title = { Text("Name This Journey") },
            text = {
                OutlinedTextField(
                    value = journeyNameInput,
                    onValueChange = { journeyNameInput = it },
                    placeholder = { Text("e.g., Munnar Trip") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = journeyNameInput.isNotBlank(),
                    onClick = {
                        onCreateJourneyFromTrips(journeyNameInput.trim(), selectedTripIds.toList())
                        showGroupDialog = false
                        isSelectionMode = false
                        selectedTripIds = emptySet()
                    }
                ) {
                    Text("Save Journey")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGroupDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showStartJourneyDialog) {
        AlertDialog(
            onDismissRequest = { showStartJourneyDialog = false },
            containerColor = SlateSurface,
            title = { Text("Start Multi-Day Road Trip") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Every drive Android Auto logs will automatically be clubbed into this journey until you tap Finish.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = journeyNameInput,
                        onValueChange = { journeyNameInput = it },
                        placeholder = { Text("e.g., Munnar Trip") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = journeyNameInput.isNotBlank(),
                    onClick = {
                        onStartActiveJourney(journeyNameInput.trim())
                        showStartJourneyDialog = false
                    }
                ) {
                    Text("Start Journey")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartJourneyDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = SlateSurface
        ) {
            SettingsBottomSheet(
                carConfig = uiState.pairedCarConfig,
                readiness = uiState.readiness,
                devices = pairedBluetoothDevices,
                tripCount = uiState.totalTripsLogged,
                onSelectCar = { name, address -> onSelectPairedCar(name, address) },
                onToggleRequireAndroidAuto = onToggleRequireAndroidAuto,
                onOpenLocationSettings = onOpenLocationSettings,
                onOpenBatterySettings = onOpenBatterySettings,
                onExportCsv = {
                    showSettingsSheet = false
                    onExportCsv()
                },
                onImportCsv = {
                    showSettingsSheet = false
                    onImportCsv()
                }
            )
        }
    }
}

@Composable
private fun ActiveJourneyBanner(
    journey: Journey,
    onFinish: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Luggage, contentDescription = null, tint = EmeraldAccent)
                Column {
                    Text(
                        text = "Active Road Trip: ${journey.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldAccent
                    )
                    Text(
                        text = "Auto-clubbing all new drives",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            OutlinedButton(
                onClick = onFinish,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("Finish", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun JourneyGroupCard(
    summary: JourneySummary,
    onClick: () -> Unit
) {
    val badgeColor = scoreColorFor(summary.combinedSafetyScore)
    val dateFmt = SimpleDateFormat("MMM d", Locale.getDefault())

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = badgeColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = summary.combinedSafetyScore.toString(),
                        color = badgeColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Luggage,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = summary.journey.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${summary.legs.size} legs • ${dateFmt.format(Date(summary.earliestStartMillis))} – ${dateFmt.format(Date(summary.latestStartMillis))}",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanAccent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format(
                        Locale.US,
                        "%.1f km  •  %d min  •  Avg %.0f km/h",
                        summary.totalDistanceKm,
                        summary.totalDurationMinutes,
                        summary.avgSpeedKmh
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open journey summary",
                tint = TextSecondary
            )
        }
    }
}

@Composable
private fun DashboardHeader(
    monthTitle: String,
    totalTrips: Int,
    isTracking: Boolean,
    onToggleLiveTracking: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "DRIVEPULSE",
                color = CyanAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Text(text = monthTitle, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "$totalTrips total trips logged offline",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalButton(
                onClick = onToggleLiveTracking,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = if (isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = if (isTracking) "Stop" else "Drive")
            }

            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings & Export",
                    tint = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun PermissionWarningBanner(
    readiness: ReadinessStatus,
    onOpenLocationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Background auto-drive permissions needed",
                style = MaterialTheme.typography.labelMedium,
                color = AmberWarning
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!readiness.hasBackgroundLocation) {
                    ReadinessFixChip(
                        label = "Allow All-Time Location",
                        onClick = onOpenLocationSettings,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!readiness.isBatteryUnrestricted) {
                    ReadinessFixChip(
                        label = "Unrestricted Battery",
                        onClick = onOpenBatterySettings,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadinessFixChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AmberWarning.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(16.dp))
            Text(text = label, color = AmberWarning, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LongestTripCard(
    trip: DriveSession,
    rangeShortLabel: String,
    onClick: () -> Unit
) {
    val label = trip.tripName.ifBlank {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(trip.startTimeMillis))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Longest Trip ($rangeShortLabel)", style = MaterialTheme.typography.labelMedium, color = CyanAccent)
                Text(text = label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = String.format(Locale.US, "%.1f km", trip.distanceKm),
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    fontSize = 15.sp
                )
                Text(text = "${trip.durationMinutes} min • Score ${trip.safetyScore}", style = MaterialTheme.typography.labelMedium)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SettingsBottomSheet(
    carConfig: PairedCarConfig,
    readiness: ReadinessStatus,
    devices: List<BluetoothDeviceItem>,
    tripCount: Int,
    onSelectCar: (String?, String?) -> Unit,
    onToggleRequireAndroidAuto: (Boolean) -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(text = "DrivePulse Settings", style = MaterialTheme.typography.titleLarge)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onExportCsv,
                enabled = tripCount > 0,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = ObsidianBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export CSV", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onImportCsv,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import CSV")
            }
        }

        HorizontalDivider(color = SlateBorder)

        Text(text = "Background Readiness", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (readiness.hasBackgroundLocation) EmeraldAccent.copy(alpha = 0.14f) else AmberWarning.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenLocationSettings)
            ) {
                Text(
                    text = if (readiness.hasBackgroundLocation) "All-Time Location ✓" else "Fix Location",
                    color = if (readiness.hasBackgroundLocation) EmeraldAccent else AmberWarning,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Surface(
                color = if (readiness.isBatteryUnrestricted) EmeraldAccent.copy(alpha = 0.14f) else AmberWarning.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenBatterySettings)
            ) {
                Text(
                    text = if (readiness.isBatteryUnrestricted) "Battery Unrestricted ✓" else "Fix Battery",
                    color = if (readiness.isBatteryUnrestricted) EmeraldAccent else AmberWarning,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        HorizontalDivider(color = SlateBorder)

        Text(text = "Auto-Drive Car Trigger", style = MaterialTheme.typography.titleMedium)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SlateSurfaceElevated)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Require Android Auto", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Works with both wired USB and wireless Android Auto",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Switch(checked = carConfig.requireAndroidAuto, onCheckedChange = onToggleRequireAndroidAuto)
        }

        BluetoothDeviceRow(
            title = "Auto-detect any Car Bluetooth",
            subtitle = "Default handsfree/car audio filter",
            selected = carConfig.deviceAddress == null,
            onClick = { onSelectCar(null, null) }
        )

        if (devices.isEmpty()) {
            Text(
                text = "No paired Bluetooth devices found (check Bluetooth & Nearby Devices permission).",
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            devices.forEach { device ->
                BluetoothDeviceRow(
                    title = device.name,
                    subtitle = device.address,
                    selected = carConfig.deviceAddress.equals(device.address, ignoreCase = true),
                    onClick = { onSelectCar(device.name, device.address) }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SummaryRangeSelector(
    selected: SummaryRange,
    onSelect: (SummaryRange) -> Unit
) {
    Surface(
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SummaryRange.entries.forEach { range ->
                val isSelected = range == selected
                Surface(
                    color = if (isSelected) EmeraldAccent else Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(range) }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = range.shortLabel,
                            color = if (isSelected) ObsidianBg else TextSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BluetoothDeviceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(if (selected) EmeraldAccent.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(text = subtitle, style = MaterialTheme.typography.labelMedium)
        }
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) EmeraldAccent else TextSecondary
        )
    }
}

@Composable
private fun LiveTrackingBanner(live: LiveTelemetryState) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurfaceElevated),
        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = when {
                        live.awaitingAndroidAuto -> "Waiting for Android Auto..."
                        live.isAndroidAutoConnected -> "Live Trip (Android Auto • GPS)"
                        else -> "Live Trip Recording (GPS)"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = CyanAccent
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "%.1f km  •  %.0f km/h  •  %d harsh",
                        live.distanceKm,
                        live.currentSpeedKmh,
                        live.harshBrakes + live.rapidAccelerations
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (live.awaitingAndroidAuto) AmberWarning else EmeraldAccent)
            )
        }
    }
}

@Composable
private fun HeroSafetyCard(
    rangeLabel: String,
    score: Int,
    rating: SafetyRating,
    tripCount: Int
) {
    val scoreColor = scoreColorFor(score)
    val animatedSweep by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "SafetyScoreArc"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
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
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(124.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(SlateBorder, 0f, 360f, false, style = stroke)
                    drawArc(scoreColor, -90f, animatedSweep, false, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = score.toString(), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                    Text(text = "/ 100", style = MaterialTheme.typography.labelMedium)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(text = "$rangeLabel Safety Score", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Surface(color = scoreColor.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = rating.label,
                        color = scoreColor,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Based on $tripCount trips using GPS speed & focus telemetry.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun StatsRow(
    distanceKm: Float,
    hoursBehindWheel: Float,
    avgSpeedKmh: Float
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CompactMetricCard(Icons.Rounded.Route, "Distance", String.format(Locale.US, "%.1f km", distanceKm), CyanAccent, Modifier.weight(1f))
        CompactMetricCard(Icons.Rounded.Schedule, "Behind Wheel", String.format(Locale.US, "%.1f hrs", hoursBehindWheel), EmeraldAccent, Modifier.weight(1f))
        CompactMetricCard(Icons.Rounded.Speed, "Avg Speed", String.format(Locale.US, "%.0f km/h", avgSpeedKmh), AmberWarning, Modifier.weight(1f))
    }
}

@Composable
private fun CompactMetricCard(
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
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun HabitBreakdownCard(
    rangeLabel: String,
    smoothBrakingRatio: Float,
    harshBrakes: Int,
    smoothAccelerationRatio: Float,
    rapidAccelerations: Int,
    focusRatio: Float,
    distractions: Int
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(text = "Habit Breakdown ($rangeLabel)", style = MaterialTheme.typography.titleLarge)
            HabitBarRow("Smooth Braking", "$harshBrakes harsh brakes", smoothBrakingRatio, EmeraldAccent)
            HabitBarRow("Acceleration Smoothness", "$rapidAccelerations rapid accels", smoothAccelerationRatio, CyanAccent)
            HabitBarRow("Screen Focus", "$distractions unlocks >15 km/h", focusRatio, AmberWarning)
        }
    }
}

@Composable
private fun HabitBarRow(
    title: String,
    subtitle: String,
    ratio: Float,
    color: Color
) {
    val animatedProgress by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = title
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(text = "${(ratio * 100).roundToInt()}%  •  $subtitle", style = MaterialTheme.typography.labelMedium)
        }
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = SlateSurfaceElevated
        )
    }
}

@Composable
private fun RecentDriveCard(
    trip: DriveSession,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val badgeColor = scoreColorFor(trip.safetyScore)
    val dateFormat = SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault())
    val primaryTitle = trip.tripName.ifBlank { dateFormat.format(Date(trip.startTimeMillis)) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) EmeraldAccent.copy(alpha = 0.12f) else SlateSurface
        ),
        border = BorderStroke(1.dp, if (selected) EmeraldAccent else SlateBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = if (selected) EmeraldAccent else TextSecondary,
                    modifier = Modifier.padding(end = 12.dp)
                )
            }

            Surface(
                color = badgeColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = trip.safetyScore.toString(),
                        color = badgeColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (trip.tripName.isNotBlank()) {
                    Text(
                        text = dateFormat.format(Date(trip.startTimeMillis)),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format(
                        Locale.US,
                        "%.1f km  •  %d min  •  Top %.0f km/h",
                        trip.distanceKm,
                        trip.durationMinutes,
                        trip.topSpeedKmh
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (!selectionMode) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "View trip details",
                    tint = TextSecondary
                )
            }
        }
    }
}

private fun scoreColorFor(score: Int): Color = when {
    score >= 80 -> EmeraldAccent
    score >= 60 -> AmberWarning
    else -> CoralDanger
}
