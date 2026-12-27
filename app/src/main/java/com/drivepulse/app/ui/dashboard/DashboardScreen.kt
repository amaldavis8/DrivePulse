package com.drivepulse.app.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.data.local.Journey
import com.drivepulse.app.data.local.PairedCarConfig
import com.drivepulse.app.domain.TripNameResolver
import com.drivepulse.app.service.LiveTelemetryState
import com.drivepulse.app.ui.theme.ActionButtonActiveBorder
import com.drivepulse.app.ui.theme.ActionButtonActiveFill
import com.drivepulse.app.ui.theme.ActionButtonBorder
import com.drivepulse.app.ui.theme.ActionButtonContent
import com.drivepulse.app.ui.theme.ActionButtonFill
import com.drivepulse.app.ui.theme.AmberWarning
import com.drivepulse.app.ui.theme.CoolSilver
import com.drivepulse.app.ui.theme.CoralSoft
import com.drivepulse.app.ui.theme.DrivePlumFill
import com.drivepulse.app.ui.theme.HairlineBorder
import com.drivepulse.app.ui.theme.IndigoSurface
import com.drivepulse.app.ui.theme.IndigoSurfaceElevated
import com.drivepulse.app.ui.theme.LavenderAccent
import com.drivepulse.app.ui.theme.NeutralBarFill
import com.drivepulse.app.ui.theme.ObsidianBg
import com.drivepulse.app.ui.theme.OrchidSoft
import com.drivepulse.app.ui.theme.PulseDriveRimBrush
import com.drivepulse.app.ui.theme.SlateControlBorder
import com.drivepulse.app.ui.theme.SlateControlFill
import com.drivepulse.app.ui.theme.TextMuted
import com.drivepulse.app.ui.theme.TextPrimary
import com.drivepulse.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class LogbookFilter(val label: String) {
    ALL("All"),
    ROAD_TRIPS("Road Trips"),
    BELOW_90("Score < 90")
}

private sealed interface LogbookRow {
    val key: String
    data class MonthHeader(
        val monthKey: String,
        val label: String,
        val driveCount: Int,
        val totalDistanceKm: Float,
        val expanded: Boolean
    ) : LogbookRow {
        override val key: String get() = "month_$monthKey"
    }
    data class DateHeader(
        val monthKey: String,
        val label: String,
        val driveCount: Int,
        val totalDistanceKm: Float
    ) : LogbookRow {
        override val key: String get() = "header_${monthKey}_$label"
    }
    data class FeedEntry(val item: DriveFeedItem, val showDividerAbove: Boolean) : LogbookRow {
        override val key: String
            get() = when (item) {
                is DriveFeedItem.SingleTrip -> "trip_${item.trip.id}"
                is DriveFeedItem.JourneyGroup -> "journey_${item.summary.journey.id}"
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    pairedBluetoothDevices: List<BluetoothDeviceItem>,
    onSelectSummaryRange: (SummaryRange) -> Unit,
    onSelectTab: (Int) -> Unit,
    onOpenTripDetail: (Long) -> Unit,
    onOpenJourneyDetail: (Long) -> Unit,
    onCreateJourneyFromTrips: (String, List<Long>) -> Unit,
    onMergeTrips: (List<Long>) -> Unit,
    onStartActiveJourney: (String) -> Unit,
    onFinishActiveJourney: () -> Unit,
    onRefreshBluetoothDevices: () -> Unit,
    diagnosticsText: String,
    onCopyDiagnostics: () -> Unit,
    onClearDiagnostics: () -> Unit,
    onSelectPairedCar: (String?, String?) -> Unit,
    onToggleRequireAndroidAuto: (Boolean) -> Unit,
    onToggleAutoMergeShortStops: (Boolean) -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onExportCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onRestoreJsonBackup: () -> Unit,
    onToggleLiveTracking: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = uiState.selectedTab, pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState.settledPage) {
        onSelectTab(pagerState.settledPage)
    }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedTripIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var showMergeConfirmDialog by remember { mutableStateOf(false) }
    var showStartJourneyDialog by remember { mutableStateOf(false) }
    var showDriveConfirmDialog by remember { mutableStateOf(false) }
    var journeyNameInput by remember { mutableStateOf("") }
    var logbookFilter by remember { mutableStateOf(LogbookFilter.ALL) }

    BackHandler(enabled = (pagerState.currentPage == 1 && isSelectionMode) || pagerState.currentPage != 0) {
        if (pagerState.currentPage == 1 && isSelectionMode) {
            isSelectionMode = false
            selectedTripIds = emptySet()
        } else {
            onSelectTab(0)
            coroutineScope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    val isTracking = uiState.liveTelemetry.isTracking || uiState.liveTelemetry.awaitingAndroidAuto
    val openSettings = {
        onRefreshBluetoothDevices()
        showSettingsSheet = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) { page ->
            when (page) {
                0 -> OverviewPage(
                    uiState = uiState,
                    isTracking = isTracking,
                    onOpenSettings = openSettings,
                    onSelectSummaryRange = onSelectSummaryRange,
                    onOpenTripDetail = onOpenTripDetail,
                    onOpenJourneyDetail = onOpenJourneyDetail,
                    onFinishActiveJourney = onFinishActiveJourney,
                    onOpenLocationSettings = onOpenLocationSettings,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onSeeAllTrips = {
                        onSelectTab(1)
                        coroutineScope.launch { pagerState.animateScrollToPage(1) }
                    }
                )
                1 -> TripsLogbookPage(
                    uiState = uiState,
                    isTracking = isTracking,
                    selectedFilter = logbookFilter,
                    onSelectFilter = { logbookFilter = it },
                    isSelectionMode = isSelectionMode,
                    selectedTripIds = selectedTripIds,
                    onToggleSelectionMode = {
                        isSelectionMode = !isSelectionMode
                        if (!isSelectionMode) selectedTripIds = emptySet()
                    },
                    onToggleTripSelection = { tripId ->
                        selectedTripIds = if (selectedTripIds.contains(tripId)) {
                            selectedTripIds - tripId
                        } else {
                            selectedTripIds + tripId
                        }
                    },
                    onOpenStartJourneyDialog = {
                        journeyNameInput = ""
                        showStartJourneyDialog = true
                    },
                    onFinishActiveJourney = onFinishActiveJourney,
                    onOpenSettings = openSettings,
                    onOpenTripDetail = onOpenTripDetail,
                    onOpenJourneyDetail = onOpenJourneyDetail
                )
            }
        }

        // Bottom overlay: subtle vertical scrim (#070811) behind floating dock / selection bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.38f to ObsidianBg.copy(alpha = 0.88f),
                        1.0f to ObsidianBg
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            if (isSelectionMode && pagerState.currentPage == 1) {
                SelectionActionBar(
                    selectedCount = selectedTripIds.size,
                    onCancel = {
                        isSelectionMode = false
                        selectedTripIds = emptySet()
                    },
                    onClub = {
                        journeyNameInput = ""
                        showGroupDialog = true
                    },
                    onMerge = {
                        showMergeConfirmDialog = true
                    }
                )
            } else {
                FloatingBottomDock(
                    currentPage = pagerState.currentPage,
                    isTracking = isTracking,
                    onSelectPage = { targetPage ->
                        if (targetPage != 1 && isSelectionMode) {
                            isSelectionMode = false
                            selectedTripIds = emptySet()
                        }
                        onSelectTab(targetPage)
                        coroutineScope.launch { pagerState.animateScrollToPage(targetPage) }
                    },
                    onDriveClick = { showDriveConfirmDialog = true }
                )
            }
        }
    }

    if (showDriveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDriveConfirmDialog = false },
            containerColor = IndigoSurfaceElevated,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    text = if (isTracking) "Stop Drive Tracking?" else "Start Manual Drive Tracking?",
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = if (isTracking) {
                        "Stop the active tracking session and save this trip if it is at least 0.2 km."
                    } else {
                        "Start recording speed, distance, and driving events offline using GPS."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDriveConfirmDialog = false
                        onToggleLiveTracking()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTracking) CoralSoft else OrchidSoft,
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (isTracking) "Stop Tracking" else "Start Tracking", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDriveConfirmDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showGroupDialog) {
        AlertDialog(
            onDismissRequest = { showGroupDialog = false },
            containerColor = IndigoSurfaceElevated,
            titleContentColor = TextPrimary,
            title = { Text("Name This Journey", fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = journeyNameInput,
                    onValueChange = { journeyNameInput = it },
                    placeholder = { Text("e.g., Munnar Trip", color = TextMuted) },
                    singleLine = true,
                    colors = midnightTextFieldColors(),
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
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OrchidSoft,
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Journey", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGroupDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showStartJourneyDialog) {
        AlertDialog(
            onDismissRequest = { showStartJourneyDialog = false },
            containerColor = IndigoSurfaceElevated,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Start Multi-Day Road Trip", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Every drive Android Auto logs will automatically be clubbed into this journey until you tap Finish.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = journeyNameInput,
                        onValueChange = { journeyNameInput = it },
                        placeholder = { Text("e.g., Munnar Trip", color = TextMuted) },
                        singleLine = true,
                        colors = midnightTextFieldColors(),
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
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OrchidSoft,
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Start Journey", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartJourneyDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showMergeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showMergeConfirmDialog = false },
            containerColor = IndigoSurfaceElevated,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Merge ${selectedTripIds.size} Trips into 1?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = "Combines the selected trips chronologically into a single trip, summing distance, duration, stops, and driving events, and deletes the absorbed rows. This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    enabled = selectedTripIds.size >= 2,
                    onClick = {
                        onMergeTrips(selectedTripIds.toList())
                        showMergeConfirmDialog = false
                        isSelectionMode = false
                        selectedTripIds = emptySet()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OrchidSoft,
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Merge Trips", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMergeConfirmDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = IndigoSurface,
            contentColor = TextPrimary
        ) {
            SettingsBottomSheet(
                carConfig = uiState.pairedCarConfig,
                readiness = uiState.readiness,
                devices = pairedBluetoothDevices,
                tripCount = uiState.totalTripsLogged,
                onSelectCar = { name, address -> onSelectPairedCar(name, address) },
                onToggleRequireAndroidAuto = onToggleRequireAndroidAuto,
                onToggleAutoMergeShortStops = onToggleAutoMergeShortStops,
                onOpenLocationSettings = onOpenLocationSettings,
                onOpenBatterySettings = onOpenBatterySettings,
                onExportCsv = {
                    showSettingsSheet = false
                    onExportCsv()
                },
                onShareCsv = {
                    showSettingsSheet = false
                    onShareCsv()
                },
                onImportCsv = {
                    showSettingsSheet = false
                    onImportCsv()
                },
                onExportJsonBackup = {
                    showSettingsSheet = false
                    onExportJsonBackup()
                },
                onRestoreJsonBackup = {
                    showSettingsSheet = false
                    onRestoreJsonBackup()
                },
                diagnosticsText = diagnosticsText,
                onCopyDiagnostics = onCopyDiagnostics,
                onClearDiagnostics = onClearDiagnostics
            )
        }
    }
}

@Composable
private fun OverviewPage(
    uiState: DashboardUiState,
    isTracking: Boolean,
    onOpenSettings: () -> Unit,
    onSelectSummaryRange: (SummaryRange) -> Unit,
    onOpenTripDetail: (Long) -> Unit,
    onOpenJourneyDetail: (Long) -> Unit,
    onFinishActiveJourney: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onSeeAllTrips: () -> Unit
) {
    val needsPermissionAttention =
        !uiState.readiness.hasBackgroundLocation || !uiState.readiness.isBatteryUnrestricted
    val recentPreview = remember(uiState.feedItems) { uiState.feedItems.take(3) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 14.dp,
            bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val tripWord = if (uiState.periodTripCount == 1) "trip" else "trips"
            Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                MinimalHeader(
                    title = uiState.currentMonthTitle,
                    subtitle = "${uiState.selectedRange.subtitleLabel} · ${uiState.periodTripCount} $tripWord",
                    showTrackingDot = isTracking,
                    onOpenSettings = onOpenSettings
                )
            }
        }

        if (isTracking) {
            item {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    LiveTrackingBanner(live = uiState.liveTelemetry)
                }
            }
        }

        uiState.activeJourney?.let { activeJourney ->
            item {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    ActiveJourneyBanner(
                        journey = activeJourney,
                        onFinish = onFinishActiveJourney
                    )
                }
            }
        }

        if (needsPermissionAttention) {
            item {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    PermissionWarningBanner(
                        readiness = uiState.readiness,
                        onOpenLocationSettings = onOpenLocationSettings,
                        onOpenBatterySettings = onOpenBatterySettings
                    )
                }
            }
        }

        item {
            Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                SummaryRangeSelector(
                    selected = uiState.selectedRange,
                    onSelect = onSelectSummaryRange
                )
            }
        }

        item {
            PulseAmbientHeroBox(
                score = uiState.overallSafetyScore,
                centerXFraction = 0.44f,
                centerYFraction = 0.46f,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${uiState.selectedRange.titleLabel} Safety Score",
                            color = TextPrimary.copy(alpha = 0.90f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        ScoreStatusPill(
                            rating = uiState.safetyRating,
                            score = uiState.overallSafetyScore
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = uiState.overallSafetyScore.toString(),
                            style = TabularStyle.copy(
                                color = TextPrimary,
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 56.sp
                            )
                        )
                        Text(
                            text = "/ 100",
                            style = TabularStyle.copy(
                                color = TextMuted,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = Modifier.padding(bottom = 9.dp)
                        )
                    }

                    PulseSegmentedMeter(
                        score = uiState.overallSafetyScore,
                        segmentCount = 24,
                        barHeight = 26.dp
                    )
                }
            }
        }

        item {
            Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                UnifiedTripComputerStrip(
                    metrics = listOf(
                        String.format(Locale.US, "%.1f km", uiState.totalDistanceKm) to "Distance",
                        String.format(Locale.US, "%.1f hrs", uiState.totalHoursBehindWheel) to "Behind Wheel",
                        String.format(Locale.US, "%.0f km/h", uiState.averageSpeedKmh) to "Avg Speed"
                    )
                )
            }
        }

        uiState.longestTrip?.let { longest ->
            item {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    LongestTripSection(
                        trip = longest,
                        onClick = { onOpenTripDetail(longest.id) }
                    )
                }
            }
        }

        item {
            Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                HabitBreakdownSection(
                    smoothBrakingRatio = uiState.smoothBrakingRatio,
                    harshBrakes = uiState.totalHarshBrakes,
                    smoothAccelerationRatio = uiState.smoothAccelerationRatio,
                    rapidAccelerations = uiState.totalRapidAccelerations,
                    focusRatio = uiState.focusRatio,
                    distractions = uiState.totalDistractions
                )
            }
        }

        if (recentPreview.isNotEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    TonalSectionCard(verticalSpacing = 4.dp) {
                        SectionMicroHeader(
                            icon = Icons.Rounded.History,
                            title = "Latest Drives",
                            trailing = {
                                Text(
                                    text = "See all →",
                                    color = CoolSilver,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onSeeAllTrips)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        recentPreview.forEachIndexed { idx, feedItem ->
                            if (idx > 0) {
                                HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
                            }
                            when (feedItem) {
                                is DriveFeedItem.JourneyGroup -> {
                                    LogbookJourneyRow(
                                        summary = feedItem.summary,
                                        onClick = { onOpenJourneyDetail(feedItem.summary.journey.id) }
                                    )
                                }
                                is DriveFeedItem.SingleTrip -> {
                                    LogbookTripRow(
                                        trip = feedItem.trip,
                                        selectionMode = false,
                                        selected = false,
                                        onClick = { onOpenTripDetail(feedItem.trip.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TripsLogbookPage(
    uiState: DashboardUiState,
    isTracking: Boolean,
    selectedFilter: LogbookFilter,
    onSelectFilter: (LogbookFilter) -> Unit,
    isSelectionMode: Boolean,
    selectedTripIds: Set<Long>,
    onToggleSelectionMode: () -> Unit,
    onToggleTripSelection: (Long) -> Unit,
    onOpenStartJourneyDialog: () -> Unit,
    onFinishActiveJourney: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTripDetail: (Long) -> Unit,
    onOpenJourneyDetail: (Long) -> Unit
) {
    val allFeedItems = remember(uiState.allFeedItems, selectedFilter) {
        when (selectedFilter) {
            LogbookFilter.ALL -> uiState.allFeedItems
            LogbookFilter.ROAD_TRIPS -> uiState.allFeedItems.filterIsInstance<DriveFeedItem.JourneyGroup>()
            LogbookFilter.BELOW_90 -> uiState.allFeedItems.filter { item ->
                when (item) {
                    is DriveFeedItem.SingleTrip -> item.trip.safetyScore < 90
                    is DriveFeedItem.JourneyGroup -> item.summary.combinedSafetyScore < 90
                }
            }
        }
    }

    var expandedMonths by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    val filterActive = selectedFilter != LogbookFilter.ALL
    val rows = remember(allFeedItems, expandedMonths, filterActive) {
        buildGroupedLogbookRows(
            items = allFeedItems,
            expandedMonths = expandedMonths,
            expandAllByDefault = filterActive
        )
    }
    val hasActiveJourney = uiState.activeJourney != null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 110.dp)
    ) {
        item {
            Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                MinimalHeader(
                    title = "Trip Logbook",
                    subtitle = null,
                    showTrackingDot = isTracking,
                    onOpenSettings = onOpenSettings
                )
            }
        }

        if (uiState.activeJourney != null) {
            item {
                Spacer(modifier = Modifier.height(14.dp))
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    ActiveJourneyBanner(
                        journey = uiState.activeJourney,
                        onFinish = onFinishActiveJourney
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Row 1: Tinted rounded-rect action buttons (distinct from neutral capsule filter pills)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LogbookActionChip(
                        icon = if (hasActiveJourney) Icons.Rounded.Flag else Icons.Rounded.Add,
                        label = if (hasActiveJourney) "End Road Trip" else "Road Trip",
                        active = hasActiveJourney,
                        onClick = {
                            if (hasActiveJourney) onFinishActiveJourney() else onOpenStartJourneyDialog()
                        }
                    )
                    LogbookActionChip(
                        icon = Icons.Rounded.Layers,
                        label = if (isSelectionMode) "Done" else "Group Trips",
                        active = isSelectionMode,
                        onClick = onToggleSelectionMode
                    )
                }

                // Row 2: Slim capsule filter pills (All / Road Trips / Score < 90)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LogbookFilter.entries.forEach { filter ->
                        val isSelected = selectedFilter == filter
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (isSelected) {
                                        Modifier
                                            .background(SlateControlFill)
                                            .border(1.dp, SlateControlBorder, RoundedCornerShape(50))
                                    } else {
                                        Modifier
                                            .background(IndigoSurface)
                                            .border(1.dp, HairlineBorder, RoundedCornerShape(50))
                                    }
                                )
                                .clickable { onSelectFilter(filter) }
                                .padding(horizontal = 15.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filter.label,
                                color = if (isSelected) TextPrimary else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        if (rows.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when (selectedFilter) {
                            LogbookFilter.ROAD_TRIPS -> "No clubbed road trips yet"
                            LogbookFilter.BELOW_90 -> "No trips scored below 90"
                            LogbookFilter.ALL -> "No drives logged yet"
                        },
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = when (selectedFilter) {
                            LogbookFilter.ROAD_TRIPS -> "Tap + Road Trip or Group Trips above to group multi-leg journeys."
                            LogbookFilter.BELOW_90 -> "Clean driving across your logged trips."
                            LogbookFilter.ALL -> "Connect Android Auto or tap Drive to start tracking."
                        },
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            itemsIndexed(
                items = rows,
                key = { _, row -> row.key }
            ) { _, row ->
                when (row) {
                    is LogbookRow.MonthHeader -> {
                        val driveWord = if (row.driveCount == 1) "drive" else "drives"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(top = 14.dp, bottom = 2.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(IndigoSurface)
                                .clickable {
                                    expandedMonths = expandedMonths.toMutableMap().apply {
                                        put(row.monthKey, !row.expanded)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (row.expanded) {
                                        Icons.Rounded.ExpandMore
                                    } else {
                                        Icons.Rounded.ChevronRight
                                    },
                                    contentDescription = if (row.expanded) "Collapse month" else "Expand month",
                                    tint = CoolSilver,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = row.label,
                                    color = TextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                )
                            }
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%d %s · %.1f km",
                                    row.driveCount,
                                    driveWord,
                                    row.totalDistanceKm
                                ),
                                style = TabularStyle.copy(
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                    is LogbookRow.DateHeader -> {
                        val driveWord = if (row.driveCount == 1) "drive" else "drives"
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(top = 14.dp, bottom = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = row.label,
                                    color = TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%d %s · %.1f km",
                                        row.driveCount,
                                        driveWord,
                                        row.totalDistanceKm
                                    ),
                                    style = TabularStyle.copy(
                                        color = TextMuted,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
                        }
                    }
                    is LogbookRow.FeedEntry -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                        ) {
                            if (row.showDividerAbove) {
                                HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
                            }
                            when (val entry = row.item) {
                                is DriveFeedItem.JourneyGroup -> {
                                    LogbookJourneyRow(
                                        summary = entry.summary,
                                        onClick = { onOpenJourneyDetail(entry.summary.journey.id) }
                                    )
                                }
                                is DriveFeedItem.SingleTrip -> {
                                    val isChecked = selectedTripIds.contains(entry.trip.id)
                                    LogbookTripRow(
                                        trip = entry.trip,
                                        selectionMode = isSelectionMode,
                                        selected = isChecked,
                                        onClick = {
                                            if (isSelectionMode) {
                                                onToggleTripSelection(entry.trip.id)
                                            } else {
                                                onOpenTripDetail(entry.trip.id)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalHeader(
    title: String,
    subtitle: String?,
    showTrackingDot: Boolean,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = "DRIVEPULSE",
                    color = CoolSilver,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.8.sp
                )
                if (showTrackingDot) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(OrchidSoft)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = TabularStyle.copy(
                        color = TextMuted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Settings & Backup",
                tint = Color(0xFFB4B6CD),
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
private fun SummaryRangeSelector(
    selected: SummaryRange,
    onSelect: (SummaryRange) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(IndigoSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(999.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        SummaryRange.entries.forEach { range ->
            val isSelected = range == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .then(
                        if (isSelected) {
                            Modifier
                                .background(SlateControlFill)
                                .border(1.dp, SlateControlBorder, RoundedCornerShape(999.dp))
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelect(range) }
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = range.shortLabel,
                    color = if (isSelected) TextPrimary else TextSecondary,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LongestTripSection(
    trip: DriveSession,
    onClick: () -> Unit
) {
    val label = TripNameResolver.displayTitle(trip.tripName, trip.startTimeMillis)

    TonalSectionCard(onClick = onClick, verticalSpacing = 6.dp) {
        SectionMicroHeader(
            icon = Icons.Rounded.EmojiEvents,
            title = "Longest Trip",
            trailing = {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Open longest trip",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        )
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = String.format(Locale.US, "%.1f km • %d min • ", trip.distanceKm, trip.durationMinutes),
                style = TabularStyle.copy(color = TextSecondary, fontSize = 13.sp)
            )
            Text(
                text = "Score ${trip.safetyScore}",
                style = TabularStyle.copy(
                    color = scoreAccentColor(trip.safetyScore),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}

@Composable
private fun HabitBreakdownSection(
    smoothBrakingRatio: Float,
    harshBrakes: Int,
    smoothAccelerationRatio: Float,
    rapidAccelerations: Int,
    focusRatio: Float,
    distractions: Int
) {
    val unlockLabel = if (distractions == 1) "1 unlock" else "$distractions unlocks"
    TonalSectionCard(verticalSpacing = 14.dp) {
        SectionMicroHeader(
            icon = Icons.Rounded.Insights,
            title = "Habit Breakdown"
        )
        HabitRow(
            label = "Smooth Braking",
            eventCountLabel = "$harshBrakes harsh",
            ratio = smoothBrakingRatio
        )
        HabitRow(
            label = "Acceleration Smoothness",
            eventCountLabel = "$rapidAccelerations rapid",
            ratio = smoothAccelerationRatio
        )
        HabitRow(
            label = "Screen Focus",
            eventCountLabel = unlockLabel,
            ratio = focusRatio
        )
    }
}

@Composable
private fun HabitRow(
    label: String,
    eventCountLabel: String,
    ratio: Float
) {
    val pct = (ratio.coerceIn(0f, 1f) * 100f).roundToInt()
    val barColor = if (pct < 85) AmberWarning else NeutralBarFill
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "$eventCountLabel ·",
                    style = TabularStyle.copy(
                        color = TextMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Normal
                    )
                )
                Text(
                    text = "$pct%",
                    style = TabularStyle.copy(
                        color = if (pct < 85) AmberWarning else TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
        GradientProgressBar(ratio = ratio, height = 6.dp, fillColor = barColor)
    }
}

@Composable
private fun LogbookActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) ActionButtonActiveFill else ActionButtonFill)
            .border(
                width = 1.dp,
                color = if (active) ActionButtonActiveBorder else ActionButtonBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ActionButtonContent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            color = ActionButtonContent,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogbookTripRow(
    trip: DriveSession,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val timeLabel = timeFmt.format(Date(trip.startTimeMillis)).lowercase(Locale.getDefault())
    val titleText = TripNameResolver.displayTitle(trip.tripName, trip.startTimeMillis)
    val scoreColor = scoreAccentColor(trip.safetyScore)
    val trafficMinutes = trip.stoppedSeconds / 60
    val showBrakingHighlight = trip.safetyScore < 80 && trip.harshBrakeCount > 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selected) {
                    Modifier.background(OrchidSoft.copy(alpha = 0.10f))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (selected) LavenderAccent else TextMuted,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(20.dp)
            )
        } else {
            ScoreEdgeAccentBar(
                score = trip.safetyScore,
                modifier = Modifier.height(42.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        Text(
            text = trip.safetyScore.toString(),
            style = TabularStyle.copy(
                color = scoreColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(50.dp)
        )

        Spacer(modifier = Modifier.width(8.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = titleText,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeLabel,
                    style = TabularStyle.copy(
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                )
            }

            if (trip.note.isNotBlank()) {
                Text(
                    text = trip.note,
                    color = TextSecondary.copy(alpha = 0.90f),
                    fontSize = 12.sp,
                    fontStyle = FontStyle.Italic,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricToken(String.format(Locale.US, "%.1f km", trip.distanceKm))
                MetricDot()
                MetricToken("${trip.durationMinutes}m")
                if (showBrakingHighlight) {
                    MetricDot()
                    InlineStatIconText(
                        icon = Icons.Rounded.WarningAmber,
                        text = "${trip.harshBrakeCount} harsh ${if (trip.harshBrakeCount == 1) "brake" else "brakes"}",
                        tint = AmberWarning,
                        textColor = AmberWarning
                    )
                } else if (trafficMinutes > 0) {
                    MetricDot()
                    MetricToken("${trafficMinutes}m traffic")
                }
                MetricDot()
                MetricToken(String.format(Locale.US, "Top %.0f km/h", trip.topSpeedKmh))
            }
        }
    }
}

@Composable
private fun MetricToken(text: String, color: Color = TextSecondary) {
    Text(
        text = text,
        style = TabularStyle.copy(color = color, fontSize = 12.sp),
        maxLines = 1,
        softWrap = false
    )
}

@Composable
private fun MetricDot() {
    Text("·", color = TextMuted, fontSize = 12.sp)
}

@Composable
private fun LogbookJourneyRow(
    summary: JourneySummary,
    onClick: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val scoreColor = scoreAccentColor(summary.combinedSafetyScore)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ScoreEdgeAccentBar(
            score = summary.combinedSafetyScore,
            isJourney = true,
            modifier = Modifier.height(42.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = summary.combinedSafetyScore.toString(),
            style = TabularStyle.copy(
                color = scoreColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(50.dp)
        )

        Spacer(modifier = Modifier.width(8.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Luggage,
                    contentDescription = null,
                    tint = CoolSilver,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = summary.journey.name,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${summary.legs.size} legs",
                    color = CoolSilver,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = String.format(
                    Locale.US,
                    "%s – %s · %.1f km · %dm",
                    dateFmt.format(Date(summary.earliestStartMillis)),
                    dateFmt.format(Date(summary.latestStartMillis)),
                    summary.totalDistanceKm,
                    summary.totalDurationMinutes
                ),
                style = TabularStyle.copy(color = TextSecondary, fontSize = 12.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InlineStatIconText(
    icon: ImageVector,
    text: String,
    tint: Color = TextMuted,
    textColor: Color = TextSecondary
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = text,
            style = TabularStyle.copy(
                color = textColor,
                fontSize = 11.5.sp
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun FloatingBottomDock(
    currentPage: Int,
    isTracking: Boolean,
    onSelectPage: (Int) -> Unit,
    onDriveClick: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "DrivePulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "DriveScale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "DriveAlpha"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Floating dark frosted pill dock
        Row(
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(IndigoSurface.copy(alpha = 0.94f))
                .border(1.dp, HairlineBorder, RoundedCornerShape(999.dp))
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockTab(
                label = "Overview",
                icon = Icons.Rounded.Speed,
                selected = currentPage == 0,
                onClick = { onSelectPage(0) },
                modifier = Modifier.weight(1f)
            )
            DockTab(
                label = "Trips",
                icon = Icons.Rounded.Route,
                selected = currentPage == 1,
                onClick = { onSelectPage(1) },
                modifier = Modifier.weight(1f)
            )
        }

        // Separated circular Drive / Stop button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(60.dp)
                .graphicsLayer {
                    if (isTracking) {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                }
                .clip(CircleShape)
                .background(
                    if (isTracking) CoralSoft.copy(alpha = 0.24f) else DrivePlumFill.copy(alpha = 0.96f)
                )
                .border(
                    width = 1.5.dp,
                    brush = if (isTracking) {
                        Brush.sweepGradient(listOf(CoralSoft, AmberWarning, CoralSoft))
                    } else {
                        PulseDriveRimBrush
                    },
                    shape = CircleShape
                )
                .clickable(onClick = onDriveClick)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.alpha(if (isTracking) pulseAlpha else 1f)
            ) {
                Icon(
                    imageVector = if (isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = if (isTracking) "Stop tracking" else "Start drive",
                    tint = if (isTracking) CoralSoft else TextPrimary,
                    modifier = Modifier.size(21.dp)
                )
                Text(
                    text = if (isTracking) "Stop" else "Drive",
                    color = if (isTracking) CoralSoft else TextPrimary.copy(alpha = 0.9f),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 10.sp
                )
            }
        }
    }
}

@Composable
private fun DockTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(999.dp))
            .then(
                if (selected) {
                    Modifier
                        .background(SlateControlFill)
                        .border(1.dp, SlateControlBorder, RoundedCornerShape(999.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) TextPrimary else TextSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (selected) TextPrimary else TextSecondary,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    onCancel: () -> Unit,
    onClub: () -> Unit,
    onMerge: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(IndigoSurfaceElevated.copy(alpha = 0.97f))
            .border(1.dp, SlateControlBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$selectedCount ${if (selectedCount == 1) "trip" else "trips"} selected",
                color = TextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Cancel",
                color = TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                enabled = selectedCount > 0,
                onClick = onClub,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SlateControlFill,
                    contentColor = TextPrimary
                ),
                border = BorderStroke(1.dp, ActionButtonActiveBorder),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Group as Road Trip", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            if (selectedCount >= 2) {
                OutlinedButton(
                    onClick = onMerge,
                    border = BorderStroke(1.dp, ActionButtonBorder),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .background(ActionButtonFill, RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Rounded.Merge, contentDescription = null, tint = ActionButtonContent, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Merge into 1 Trip", color = ActionButtonContent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ActiveJourneyBanner(
    journey: Journey,
    onFinish: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(IndigoSurface)
            .border(1.dp, OrchidSoft.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.Luggage, contentDescription = null, tint = LavenderAccent, modifier = Modifier.size(19.dp))
            Column {
                Text(
                    text = "Active Road Trip: ${journey.name}",
                    color = TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Auto-clubbing all new drives",
                    color = TextMuted,
                    fontSize = 11.5.sp
                )
            }
        }
        Text(
            text = "Finish",
            color = LavenderAccent,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, HairlineBorder, RoundedCornerShape(8.dp))
                .clickable(onClick = onFinish)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun LiveTrackingBanner(live: LiveTelemetryState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(IndigoSurface)
            .border(1.dp, OrchidSoft.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = when {
                    live.awaitingAndroidAuto -> "Waiting for Android Auto..."
                    live.isAndroidAutoConnected -> "Live Trip (Android Auto • GPS)"
                    else -> "Live Trip Recording (GPS)"
                },
                color = LavenderAccent,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = String.format(
                    Locale.US,
                    "%.1f km  ·  %.0f km/h  ·  %d harsh",
                    live.distanceKm,
                    live.currentSpeedKmh,
                    live.harshBrakes + live.rapidAccelerations
                ),
                style = TabularStyle.copy(color = TextSecondary, fontSize = 12.5.sp)
            )
        }
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(if (live.awaitingAndroidAuto) AmberWarning else OrchidSoft)
        )
    }
}

@Composable
private fun PermissionWarningBanner(
    readiness: ReadinessStatus,
    onOpenLocationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(IndigoSurface)
            .border(1.dp, AmberWarning.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Background auto-drive permissions needed",
            color = AmberWarning,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!readiness.hasBackgroundLocation) {
                ReadinessFixChip(
                    label = "All-Time Location",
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

@Composable
private fun ReadinessFixChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AmberWarning.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(15.dp))
            Text(text = label, color = AmberWarning, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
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
    onToggleAutoMergeShortStops: (Boolean) -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onExportCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onRestoreJsonBackup: () -> Unit,
    diagnosticsText: String,
    onCopyDiagnostics: () -> Unit,
    onClearDiagnostics: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "DrivePulse Settings",
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        // Data Safety & Export section
        Text(
            text = "DATA & BACKUP",
            color = LavenderAccent,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp
        )

        Button(
            onClick = onExportCsv,
            enabled = tripCount > 0,
            colors = ButtonDefaults.buttonColors(
                containerColor = OrchidSoft,
                contentColor = TextPrimary
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Export CSV to Files", fontWeight = FontWeight.SemiBold)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onShareCsv,
                enabled = tripCount > 0,
                border = BorderStroke(1.dp, HairlineBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share CSV", color = TextPrimary, fontSize = 12.5.sp)
            }
            OutlinedButton(
                onClick = onImportCsv,
                border = BorderStroke(1.dp, HairlineBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Upload, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import CSV", color = TextPrimary, fontSize = 12.5.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onExportJsonBackup,
                border = BorderStroke(1.dp, OrchidSoft.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = LavenderAccent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Full Backup (.json)", color = TextPrimary, fontSize = 11.5.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = onRestoreJsonBackup,
                border = BorderStroke(1.dp, OrchidSoft.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Upload, contentDescription = null, tint = LavenderAccent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Restore (.json)", color = TextPrimary, fontSize = 11.5.sp, maxLines = 1)
            }
        }

        HorizontalDivider(color = HairlineBorder)

        Text(
            text = "BACKGROUND READINESS",
            color = LavenderAccent,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (readiness.hasBackgroundLocation) OrchidSoft.copy(alpha = 0.14f) else AmberWarning.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenLocationSettings)
            ) {
                Text(
                    text = if (readiness.hasBackgroundLocation) "All-Time Location ✓" else "Fix Location",
                    color = if (readiness.hasBackgroundLocation) LavenderAccent else AmberWarning,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Surface(
                color = if (readiness.isBatteryUnrestricted) OrchidSoft.copy(alpha = 0.14f) else AmberWarning.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenBatterySettings)
            ) {
                Text(
                    text = if (readiness.isBatteryUnrestricted) "Battery Unrestricted ✓" else "Fix Battery",
                    color = if (readiness.isBatteryUnrestricted) LavenderAccent else AmberWarning,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        HorizontalDivider(color = HairlineBorder)

        Text(
            text = "AUTO-DRIVE CAR TRIGGER",
            color = LavenderAccent,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(IndigoSurfaceElevated)
                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Require Android Auto", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Works with both wired USB and wireless Android Auto",
                    color = TextMuted,
                    fontSize = 11.5.sp
                )
            }
            Switch(
                checked = carConfig.requireAndroidAuto,
                onCheckedChange = onToggleRequireAndroidAuto,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = OrchidSoft,
                    uncheckedTrackColor = IndigoSurface,
                    uncheckedBorderColor = HairlineBorder
                )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(IndigoSurfaceElevated)
                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-merge short stops (≤10 min)",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Combines quick pit stops into one trip (skips round trips)",
                    color = TextMuted,
                    fontSize = 11.5.sp
                )
            }
            Switch(
                checked = carConfig.autoMergeShortStops,
                onCheckedChange = onToggleAutoMergeShortStops,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = OrchidSoft,
                    uncheckedTrackColor = IndigoSurface,
                    uncheckedBorderColor = HairlineBorder
                )
            )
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
                color = TextMuted,
                fontSize = 12.5.sp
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

        HorizontalDivider(color = HairlineBorder)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DIAGNOSTICS LOG",
                color = CoolSilver,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Copy",
                    color = if (diagnosticsText.isNotBlank()) TextPrimary else TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = diagnosticsText.isNotBlank(), onClick = onCopyDiagnostics)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Text(
                    text = "Clear",
                    color = if (diagnosticsText.isNotBlank()) TextSecondary else TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = diagnosticsText.isNotBlank(), onClick = onClearDiagnostics)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(IndigoSurfaceElevated)
                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Text(
                text = diagnosticsText.ifBlank {
                    "No tracking events recorded yet. Recent Bluetooth, Android Auto, and save events will appear here locally."
                },
                color = if (diagnosticsText.isNotBlank()) TextSecondary else TextMuted,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                fontFamily = if (diagnosticsText.isNotBlank()) FontFamily.Monospace else FontFamily.Default
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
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
            .background(if (selected) OrchidSoft.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = TextMuted, fontSize = 11.5.sp)
        }
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) LavenderAccent else TextMuted
        )
    }
}

@Composable
private fun midnightTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedBorderColor = OrchidSoft,
    unfocusedBorderColor = HairlineBorder,
    cursorColor = LavenderAccent
)

private fun buildGroupedLogbookRows(
    items: List<DriveFeedItem>,
    expandedMonths: Map<String, Boolean>,
    expandAllByDefault: Boolean
): List<LogbookRow> {
    if (items.isEmpty()) return emptyList()
    val rows = mutableListOf<LogbookRow>()
    val monthKeyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
    val monthLabelFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val headerFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())

    val todayCal = Calendar.getInstance()
    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val itemCal = Calendar.getInstance()

    val byMonth = linkedMapOf<String, Pair<String, MutableList<DriveFeedItem>>>()
    for (item in items) {
        val date = Date(item.sortTimeMillis)
        val monthKey = monthKeyFmt.format(date)
        val monthLabel = monthLabelFmt.format(date).uppercase(Locale.getDefault())
        byMonth.getOrPut(monthKey) { monthLabel to mutableListOf() }.second.add(item)
    }

    var monthIdx = 0
    for ((monthKey, monthEntry) in byMonth) {
        val (monthLabel, monthItems) = monthEntry
        val monthDriveCount = monthItems.sumOf { entry ->
            when (entry) {
                is DriveFeedItem.SingleTrip -> 1
                is DriveFeedItem.JourneyGroup -> entry.summary.legs.size
            }
        }
        val monthDistanceKm = monthItems.sumOf { entry ->
            when (entry) {
                is DriveFeedItem.SingleTrip -> entry.trip.distanceKm.toDouble()
                is DriveFeedItem.JourneyGroup -> entry.summary.totalDistanceKm.toDouble()
            }
        }.toFloat()
        val expanded = expandedMonths[monthKey] ?: (expandAllByDefault || monthIdx == 0)

        rows += LogbookRow.MonthHeader(
            monthKey = monthKey,
            label = monthLabel,
            driveCount = monthDriveCount,
            totalDistanceKm = monthDistanceKm,
            expanded = expanded
        )

        if (expanded) {
            val byDay = linkedMapOf<String, MutableList<DriveFeedItem>>()
            for (item in monthItems) {
                itemCal.timeInMillis = item.sortTimeMillis
                val headerLabel = when {
                    isSameDay(itemCal, todayCal) -> "TODAY"
                    isSameDay(itemCal, yesterdayCal) -> "YESTERDAY"
                    else -> headerFmt.format(Date(item.sortTimeMillis)).uppercase(Locale.getDefault())
                }
                byDay.getOrPut(headerLabel) { mutableListOf() }.add(item)
            }

            for ((headerLabel, dayItems) in byDay) {
                val driveCount = dayItems.sumOf { entry ->
                    when (entry) {
                        is DriveFeedItem.SingleTrip -> 1
                        is DriveFeedItem.JourneyGroup -> entry.summary.legs.size
                    }
                }
                val totalDistanceKm = dayItems.sumOf { entry ->
                    when (entry) {
                        is DriveFeedItem.SingleTrip -> entry.trip.distanceKm.toDouble()
                        is DriveFeedItem.JourneyGroup -> entry.summary.totalDistanceKm.toDouble()
                    }
                }.toFloat()
                rows += LogbookRow.DateHeader(
                    monthKey = monthKey,
                    label = headerLabel,
                    driveCount = driveCount,
                    totalDistanceKm = totalDistanceKm
                )
                dayItems.forEachIndexed { idx, entry ->
                    rows += LogbookRow.FeedEntry(item = entry, showDividerAbove = idx > 0)
                }
            }
        }
        monthIdx++
    }
    return rows
}

private fun isSameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
