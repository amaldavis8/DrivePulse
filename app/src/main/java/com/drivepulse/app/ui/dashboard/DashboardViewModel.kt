package com.drivepulse.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DrivePreferences
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.data.local.Journey
import com.drivepulse.app.data.local.PairedCarConfig
import com.drivepulse.app.data.local.SavedPlace
import com.drivepulse.app.data.repository.DriveRepository
import com.drivepulse.app.domain.DrivePulseBackup
import com.drivepulse.app.domain.RestoreResult
import com.drivepulse.app.domain.RouteComparison
import com.drivepulse.app.domain.RouteIntelligence
import com.drivepulse.app.domain.SafetyRating
import com.drivepulse.app.domain.SafetyScoreCalculator
import com.drivepulse.app.domain.TelemetryFilters
import com.drivepulse.app.service.DriveTrackerService
import com.drivepulse.app.service.LiveTelemetryState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class SummaryRange(
    val shortLabel: String,
    val titleLabel: String,
    val subtitleLabel: String,
    val days: Long?
) {
    DAYS_30("30D", "30-Day", "Last 30 days", 30L),
    MONTHS_6("6M", "6-Month", "Last 6 months", 180L),
    YEAR_1("1Y", "1-Year", "Last 1 year", 365L),
    ALL_TIME("All", "All-Time", "All time", null)
}

data class BluetoothDeviceItem(
    val name: String,
    val address: String
)

data class ReadinessStatus(
    val hasBackgroundLocation: Boolean = false,
    val isBatteryUnrestricted: Boolean = false
)

data class JourneySummary(
    val journey: Journey,
    val legs: List<DriveSession>,
    val totalDistanceKm: Float,
    val totalDurationMinutes: Int,
    val totalMovingSeconds: Int,
    val totalStoppedSeconds: Int,
    val avgSpeedKmh: Float,
    val topSpeedKmh: Float,
    val combinedSafetyScore: Int,
    val latestStartMillis: Long,
    val earliestStartMillis: Long
)

sealed interface DriveFeedItem {
    val sortTimeMillis: Long
    data class SingleTrip(val trip: DriveSession) : DriveFeedItem {
        override val sortTimeMillis: Long get() = trip.startTimeMillis
    }
    data class JourneyGroup(val summary: JourneySummary) : DriveFeedItem {
        override val sortTimeMillis: Long get() = summary.latestStartMillis
    }
}

data class DashboardUiState(
    val currentMonthTitle: String = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date()),
    val selectedRange: SummaryRange = SummaryRange.DAYS_30,
    val selectedTab: Int = 0,
    val isSettingsOpen: Boolean = false,
    val totalTripsLogged: Int = 0,
    val periodTripCount: Int = 0,
    val overallSafetyScore: Int = 100,
    val safetyRating: SafetyRating = SafetyRating.SMOOTH,
    val totalDistanceKm: Float = 0f,
    val totalHoursBehindWheel: Float = 0f,
    val averageSpeedKmh: Float = 0f,
    val longestTrip: DriveSession? = null,
    val smoothBrakingRatio: Float = 1f,
    val totalHarshBrakes: Int = 0,
    val smoothAccelerationRatio: Float = 1f,
    val totalRapidAccelerations: Int = 0,
    val focusRatio: Float = 1f,
    val totalDistractions: Int = 0,
    val allTrips: List<DriveSession> = emptyList(),
    val feedItems: List<DriveFeedItem> = emptyList(),
    val allFeedItems: List<DriveFeedItem> = emptyList(),
    val savedPlaces: List<SavedPlace> = emptyList(),
    val activeJourney: Journey? = null,
    val selectedTrip: DriveSession? = null,
    val selectedTripEvents: List<DriveEvent> = emptyList(),
    val selectedTripRouteComparison: RouteComparison? = null,
    val selectedJourney: JourneySummary? = null,
    val liveTelemetry: LiveTelemetryState = LiveTelemetryState(),
    val pairedCarConfig: PairedCarConfig = PairedCarConfig(),
    val readiness: ReadinessStatus = ReadinessStatus()
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val repository: DriveRepository,
    private val preferences: DrivePreferences
) : ViewModel() {

    private val selectedRangeState = MutableStateFlow(SummaryRange.DAYS_30)
    private val selectedTabState = MutableStateFlow(0)
    private val isSettingsOpenState = MutableStateFlow(false)
    private val selectedTripIdState = MutableStateFlow<Long?>(null)
    private val selectedJourneyIdState = MutableStateFlow<Long?>(null)
    private val carConfigState = MutableStateFlow(preferences.getPairedCarConfig())
    private val readinessState = MutableStateFlow(ReadinessStatus())

    private val selectedTripEventsFlow = selectedTripIdState.flatMapLatest { tripId ->
        if (tripId == null) flowOf(emptyList()) else repository.observeEventsForSession(tripId)
    }

    private val navFlow = combine(
        selectedRangeState,
        selectedTabState,
        isSettingsOpenState,
        selectedTripIdState,
        selectedJourneyIdState
    ) { range, tab, settingsOpen, tripId, journeyId ->
        NavBundle(range, tab, settingsOpen, tripId, journeyId)
    }

    private val statusFlow = combine(
        DriveTrackerService.telemetryState,
        carConfigState,
        readinessState,
        repository.observeSavedPlaces(),
        selectedTripEventsFlow
    ) { live, carConfig, readiness, savedPlaces, events ->
        StatusBundle(live, carConfig, readiness, savedPlaces, events)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.observeAllTrips(),
        repository.observeAllJourneys(),
        navFlow,
        statusFlow
    ) { allTrips, allJourneys, nav, status ->
        buildUiState(allTrips, allJourneys, nav, status)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(pairedCarConfig = preferences.getPairedCarConfig())
    )

    private data class NavBundle(
        val range: SummaryRange,
        val tab: Int,
        val isSettingsOpen: Boolean,
        val tripId: Long?,
        val journeyId: Long?
    )

    private data class StatusBundle(
        val live: LiveTelemetryState,
        val carConfig: PairedCarConfig,
        val readiness: ReadinessStatus,
        val savedPlaces: List<SavedPlace>,
        val tripEvents: List<DriveEvent>
    )

    private fun buildUiState(
        allTrips: List<DriveSession>,
        allJourneys: List<Journey>,
        nav: NavBundle,
        status: StatusBundle
    ): DashboardUiState {
        val now = System.currentTimeMillis()
        val filteredTrips = if (nav.range.days == null) {
            allTrips
        } else {
            val cutoff = now - TimeUnit.DAYS.toMillis(nav.range.days)
            allTrips.filter { it.startTimeMillis >= cutoff }
        }

        val score = if (filteredTrips.isNotEmpty()) {
            filteredTrips.map { it.safetyScore }.average().roundToInt()
        } else {
            100
        }

        val totalDistance = filteredTrips.sumOf { it.distanceKm.toDouble() }.toFloat()
        val totalMinutes = filteredTrips.sumOf { it.durationMinutes }
        val avgSpeed = TelemetryFilters.computeWeightedMovingAvgSpeed(filteredTrips)
        val longestTrip = filteredTrips.maxByOrNull { it.distanceKm }

        val harshBrakes = filteredTrips.sumOf { it.harshBrakeCount }
        val rapidAccels = filteredTrips.sumOf { it.rapidAccelerationCount }
        val distractions = filteredTrips.sumOf { it.screenDistractionCount }

        val journeysById = allJourneys.associateBy { it.id }
        val allJourneySummaries = allJourneys.mapNotNull { journey ->
            val legs = allTrips.filter { it.journeyId == journey.id }
            if (legs.isEmpty()) null else buildJourneySummary(journey, legs)
        }.associateBy { it.journey.id }

        val feedItems = buildFeedItems(filteredTrips, journeysById)
        val allFeedItems = buildFeedItems(allTrips, journeysById)

        val selectedTrip = nav.tripId?.let { id -> allTrips.find { it.id == id } }
        val routeComparison = selectedTrip?.let { RouteIntelligence.analyzeForTrip(it, allTrips) }
        val activeJourney = status.carConfig.activeJourneyId?.let { journeysById[it] }

        return DashboardUiState(
            currentMonthTitle = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date()),
            selectedRange = nav.range,
            selectedTab = nav.tab,
            isSettingsOpen = nav.isSettingsOpen,
            totalTripsLogged = allTrips.size,
            periodTripCount = filteredTrips.size,
            overallSafetyScore = score,
            safetyRating = SafetyScoreCalculator.ratingFor(score),
            totalDistanceKm = totalDistance,
            totalHoursBehindWheel = totalMinutes / 60f,
            averageSpeedKmh = avgSpeed,
            longestTrip = longestTrip,
            smoothBrakingRatio = SafetyScoreCalculator.smoothnessRatio(harshBrakes, totalDistance, 0.14f),
            totalHarshBrakes = harshBrakes,
            smoothAccelerationRatio = SafetyScoreCalculator.smoothnessRatio(rapidAccels, totalDistance, 0.12f),
            totalRapidAccelerations = rapidAccels,
            focusRatio = SafetyScoreCalculator.smoothnessRatio(distractions, totalDistance, 0.18f),
            totalDistractions = distractions,
            allTrips = allTrips,
            feedItems = feedItems,
            allFeedItems = allFeedItems,
            savedPlaces = status.savedPlaces,
            activeJourney = activeJourney,
            selectedTrip = selectedTrip,
            selectedTripEvents = status.tripEvents,
            selectedTripRouteComparison = routeComparison,
            selectedJourney = nav.journeyId?.let { allJourneySummaries[it] },
            liveTelemetry = status.live,
            pairedCarConfig = status.carConfig,
            readiness = status.readiness
        )
    }

    private fun buildFeedItems(
        trips: List<DriveSession>,
        journeysById: Map<Long, Journey>
    ): List<DriveFeedItem> {
        val result = mutableListOf<DriveFeedItem>()
        val emittedJourneyIds = mutableSetOf<Long>()
        for (trip in trips) {
            val jId = trip.journeyId
            if (jId != null && journeysById.containsKey(jId)) {
                if (emittedJourneyIds.add(jId)) {
                    val legs = trips.filter { it.journeyId == jId }
                    result += DriveFeedItem.JourneyGroup(
                        buildJourneySummary(journeysById.getValue(jId), legs)
                    )
                }
            } else {
                result += DriveFeedItem.SingleTrip(trip)
            }
        }
        result.sortByDescending { it.sortTimeMillis }
        return result
    }

    private fun buildJourneySummary(journey: Journey, legs: List<DriveSession>): JourneySummary {
        val totalDist = legs.sumOf { it.distanceKm.toDouble() }.toFloat()
        val totalMin = legs.sumOf { it.durationMinutes }
        val totalMoving = legs.sumOf { it.movingSeconds }
        val totalStopped = legs.sumOf { it.stoppedSeconds }
        val avgSpd = TelemetryFilters.computeWeightedMovingAvgSpeed(legs)
        val topSpd = legs.maxOfOrNull { it.topSpeedKmh } ?: 0f
        val combinedScore = SafetyScoreCalculator.calculate(
            distanceKm = totalDist,
            harshBrakeCount = legs.sumOf { it.harshBrakeCount },
            rapidAccelerationCount = legs.sumOf { it.rapidAccelerationCount },
            screenDistractionCount = legs.sumOf { it.screenDistractionCount }
        )
        return JourneySummary(
            journey = journey,
            legs = legs.sortedByDescending { it.startTimeMillis },
            totalDistanceKm = totalDist,
            totalDurationMinutes = totalMin,
            totalMovingSeconds = totalMoving,
            totalStoppedSeconds = totalStopped,
            avgSpeedKmh = avgSpd,
            topSpeedKmh = topSpd,
            combinedSafetyScore = combinedScore,
            latestStartMillis = legs.maxOf { it.startTimeMillis },
            earliestStartMillis = legs.minOf { it.startTimeMillis }
        )
    }

    fun selectSummaryRange(range: SummaryRange) {
        selectedRangeState.value = range
    }

    fun selectTab(index: Int) {
        selectedTabState.value = index.coerceIn(0, 1)
    }

    fun openSettings() {
        isSettingsOpenState.value = true
    }

    fun closeSettings() {
        isSettingsOpenState.value = false
    }

    fun openTripDetail(tripId: Long) {
        isSettingsOpenState.value = false
        selectedTripIdState.value = tripId
    }

    fun closeTripDetail() {
        selectedTripIdState.value = null
    }

    fun openJourneyDetail(journeyId: Long) {
        isSettingsOpenState.value = false
        selectedJourneyIdState.value = journeyId
    }

    fun closeJourneyDetail() {
        selectedJourneyIdState.value = null
    }

    fun createJourneyFromTrips(name: String, tripIds: List<Long>) {
        if (name.isBlank() || tripIds.isEmpty()) return
        viewModelScope.launch {
            repository.createJourney(name, tripIds)
        }
    }

    fun startActiveJourney(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createJourney(name)
            preferences.setActiveJourneyId(id)
            carConfigState.value = preferences.getPairedCarConfig()
        }
    }

    fun finishActiveJourney() {
        preferences.setActiveJourneyId(null)
        carConfigState.value = preferences.getPairedCarConfig()
    }

    fun ungroupJourney(journeyId: Long) {
        if (selectedJourneyIdState.value == journeyId) {
            selectedJourneyIdState.value = null
        }
        if (preferences.getActiveJourneyId() == journeyId) {
            preferences.setActiveJourneyId(null)
            carConfigState.value = preferences.getPairedCarConfig()
        }
        viewModelScope.launch {
            repository.ungroupAndDeleteJourney(journeyId)
        }
    }

    fun importTrips(trips: List<DriveSession>) {
        if (trips.isEmpty()) return
        viewModelScope.launch {
            repository.importTrips(trips)
        }
    }

    fun updateTripNameAndNote(tripId: Long, tripName: String, note: String) {
        viewModelScope.launch {
            repository.updateTripNameAndNote(tripId, tripName, note)
        }
    }

    fun savePlace(name: String, latitude: Double, longitude: Double, radiusMeters: Float = 300f) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.insertSavedPlace(
                SavedPlace(
                    name = clean,
                    latitude = latitude,
                    longitude = longitude,
                    radiusMeters = radiusMeters
                )
            )
        }
    }

    fun deleteSavedPlace(place: SavedPlace) {
        viewModelScope.launch {
            repository.deleteSavedPlace(place)
        }
    }

    suspend fun buildFullBackup(): DrivePulseBackup = repository.buildFullBackup()

    fun restoreFullBackup(backup: DrivePulseBackup, onComplete: (RestoreResult) -> Unit) {
        viewModelScope.launch {
            val result = repository.restoreFullBackup(backup)
            onComplete(result)
        }
    }

    fun updateReadiness(hasBackgroundLocation: Boolean, isBatteryUnrestricted: Boolean) {
        readinessState.value = ReadinessStatus(
            hasBackgroundLocation = hasBackgroundLocation,
            isBatteryUnrestricted = isBatteryUnrestricted
        )
    }

    fun selectPairedCar(name: String?, address: String?) {
        preferences.saveSelectedCar(name, address)
        carConfigState.value = preferences.getPairedCarConfig()
    }

    fun setRequireAndroidAuto(required: Boolean) {
        preferences.setRequireAndroidAuto(required)
        carConfigState.value = preferences.getPairedCarConfig()
    }

    fun setAutoMergeShortStops(enabled: Boolean) {
        preferences.setAutoMergeShortStops(enabled)
        carConfigState.value = preferences.getPairedCarConfig()
    }

    fun setPostDriveSummaryEnabled(enabled: Boolean) {
        preferences.setPostDriveSummaryEnabled(enabled)
        carConfigState.value = preferences.getPairedCarConfig()
    }

    fun mergeTrips(
        tripIds: List<Long>,
        resolveName: suspend (DriveSession, DriveSession) -> String,
        onComplete: (DriveSession?) -> Unit = {}
    ) {
        if (tripIds.size < 2) return
        viewModelScope.launch {
            val merged = repository.mergeTripsByIds(tripIds, resolveName)
            onComplete(merged)
        }
    }

    fun deleteTrip(session: DriveSession) {
        if (selectedTripIdState.value == session.id) {
            selectedTripIdState.value = null
        }
        viewModelScope.launch {
            repository.deleteTrip(session)
        }
    }

    class Factory(
        private val repository: DriveRepository,
        private val preferences: DrivePreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(repository, preferences) as T
        }
    }
}
