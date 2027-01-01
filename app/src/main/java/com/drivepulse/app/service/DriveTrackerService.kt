package com.drivepulse.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.car.app.connection.CarConnection
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import com.drivepulse.app.DrivePulseApp
import com.drivepulse.app.MainActivity
import com.drivepulse.app.R
import com.drivepulse.app.data.local.DiagnosticsLog
import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.domain.MotionClassifier
import com.drivepulse.app.domain.MotionEventType
import com.drivepulse.app.domain.SafetyScoreCalculator
import com.drivepulse.app.domain.TelemetryFilters
import com.drivepulse.app.domain.TripIdleTracker
import com.drivepulse.app.domain.TripMerger
import com.drivepulse.app.domain.TripNameResolver
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

data class LiveTelemetryState(
    val isTracking: Boolean = false,
    val awaitingAndroidAuto: Boolean = false,
    val isAndroidAutoConnected: Boolean = false,
    val distanceKm: Float = 0f,
    val currentSpeedKmh: Float = 0f,
    val topSpeedKmh: Float = 0f,
    val harshBrakes: Int = 0,
    val rapidAccelerations: Int = 0,
    val screenDistractions: Int = 0
)

class DriveTrackerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var carConnection: CarConnection? = null

    private var isTracking = false
    private var awaitingAndroidAuto = false
    private var androidAutoVerified = false
    private var requireAndroidAutoForSession = false

    @Volatile
    private var isSaving = false

    private var startTimeMillis = 0L
    private var firstLocation: Location? = null
    private var lastLocation: Location? = null
    private var lastAcceptedDistanceLocation: Location? = null
    private var lastAcceptedDistanceTimeMs = 0L
    private var lastSpeedMps: Float? = null
    private var lastLocationTimeMs = 0L

    private var totalDistanceMeters = 0f
    private val idleTracker = TripIdleTracker(
        stoppedSpeedThresholdKmh = STOPPED_SPEED_THRESHOLD_KMH,
        movingSpeedThresholdKmh = TelemetryFilters.MOVING_AVG_SPEED_MIN_KMH,
        rolloutDisplacementMeters = TelemetryFilters.SCREEN_UNLOCK_MIN_DISPLACEMENT_METERS,
        fullStopMinSeconds = FULL_STOP_MIN_SECONDS
    )
    private var currentSpeedKmh = 0f
    private var topSpeedKmh = 0f
    private var speedSumKmh = 0f
    private var speedSamples = 0

    private var harshBrakeCount = 0
    private var rapidAccelerationCount = 0
    private var screenDistractionCount = 0
    private val recordedEvents = mutableListOf<DriveEvent>()

    private var lastHarshEventTimestamp = 0L
    private var lastDistractionTimestamp = 0L
    private var hasPendingUnlock = false
    private var pendingUnlockTimestampMs = 0L
    private var pendingUnlockSpeedKmh = 0f
    private var pendingUnlockLocation: Location? = null

    private val pendingUnlockRunnable = Runnable {
        val unlockLoc = pendingUnlockLocation
        val unlockTimestamp = pendingUnlockTimestampMs
        val unlockSpeed = pendingUnlockSpeedKmh
        hasPendingUnlock = false
        pendingUnlockLocation = null

        val verifyNow = System.currentTimeMillis()
        val stillFreshAndMoving = TelemetryFilters.isScreenUnlockFreshAndMoving(
            isTracking = isTracking && !isSaving && idleTracker.hasStartedMoving,
            nowMillis = verifyNow,
            lastLocationTimeMillis = lastLocationTimeMs,
            currentSpeedKmh = currentSpeedKmh,
            speedThresholdKmh = DISTRACTION_SPEED_THRESHOLD_KMH
        )
        val currentLoc = lastLocation
        val displacementMeters = if (unlockLoc != null && currentLoc != null) {
            val results = FloatArray(1)
            Location.distanceBetween(
                unlockLoc.latitude,
                unlockLoc.longitude,
                currentLoc.latitude,
                currentLoc.longitude,
                results
            )
            results[0]
        } else {
            0f
        }
        val movedEnough = TelemetryFilters.hasSufficientUnlockDisplacement(displacementMeters)

        if (stillFreshAndMoving && movedEnough && (verifyNow - lastDistractionTimestamp) >= EVENT_DEBOUNCE_MS) {
            screenDistractionCount++
            lastDistractionTimestamp = verifyNow
            recordedEvents += DriveEvent(
                sessionId = 0L,
                timestampMillis = unlockTimestamp,
                eventType = "SCREEN_UNLOCK",
                speedBeforeKmh = unlockSpeed,
                speedAfterKmh = currentSpeedKmh,
                deltaMps2 = 0f,
                latitude = currentLoc?.latitude ?: unlockLoc?.latitude,
                longitude = currentLoc?.longitude ?: unlockLoc?.longitude
            )
            publishTelemetry()
        } else {
            val ageMs = if (lastLocationTimeMs > 0L) verifyNow - lastLocationTimeMs else -1L
            DiagnosticsLog.record(
                this,
                "UNLOCK_IGNORED",
                String.format(
                    Locale.US,
                    "speed=%.1fkm/h disp=%.1fm age=%dms tracking=%b",
                    currentSpeedKmh,
                    displacementMeters,
                    ageMs,
                    isTracking
                )
            )
        }
    }

    private val androidAutoTimeoutRunnable = Runnable {
        if (awaitingAndroidAuto && !androidAutoVerified) {
            DiagnosticsLog.record(this, "AA_TIMEOUT", "No projection after 45s")
            abortWithoutSaving("AA_TIMEOUT")
        }
    }

    private val carConnectionObserver = Observer<Int> { connectionType ->
        val stateName = when (connectionType) {
            CarConnection.CONNECTION_TYPE_PROJECTION -> "PROJECTION"
            CarConnection.CONNECTION_TYPE_NATIVE -> "NATIVE"
            CarConnection.CONNECTION_TYPE_NOT_CONNECTED -> "NOT_CONNECTED"
            else -> "UNKNOWN($connectionType)"
        }
        DiagnosticsLog.record(this, "AA_STATE", stateName)

        val connected = connectionType == CarConnection.CONNECTION_TYPE_PROJECTION ||
            connectionType == CarConnection.CONNECTION_TYPE_NATIVE

        if (connected) {
            androidAutoVerified = true
            awaitingAndroidAuto = false
            mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
            if (!isTracking && !isSaving) {
                startTripTracking("AA_$stateName")
            } else {
                publishTelemetry()
            }
        } else {
            val wasVerified = androidAutoVerified
            androidAutoVerified = false
            if (requireAndroidAutoForSession && wasVerified && isTracking) {
                finishTripAndStop("AA_DISCONNECTED")
            }
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_SCREEN_ON || action == Intent.ACTION_USER_PRESENT) {
                val now = System.currentTimeMillis()
                val freshAndMoving = TelemetryFilters.isScreenUnlockFreshAndMoving(
                    isTracking = isTracking && !isSaving && idleTracker.hasStartedMoving,
                    nowMillis = now,
                    lastLocationTimeMillis = lastLocationTimeMs,
                    currentSpeedKmh = currentSpeedKmh,
                    speedThresholdKmh = DISTRACTION_SPEED_THRESHOLD_KMH
                )
                val snapshotLocation = lastLocation
                if (freshAndMoving &&
                    snapshotLocation != null &&
                    !hasPendingUnlock &&
                    (now - lastDistractionTimestamp) >= EVENT_DEBOUNCE_MS
                ) {
                    hasPendingUnlock = true
                    pendingUnlockTimestampMs = now
                    pendingUnlockSpeedKmh = currentSpeedKmh
                    pendingUnlockLocation = Location(snapshotLocation)
                    mainHandler.removeCallbacks(pendingUnlockRunnable)
                    mainHandler.postDelayed(
                        pendingUnlockRunnable,
                        TelemetryFilters.SCREEN_UNLOCK_CONFIRM_DELAY_MS
                    )
                }
            }
        }
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (location in result.locations) {
                handleNewLocation(location)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceActive = true
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()

        carConnection = CarConnection(this).also { conn ->
            runCatching { conn.type.observeForever(carConnectionObserver) }
                .onFailure {
                    DiagnosticsLog.record(this, "SERVICE_ERROR", "CarConnection: ${it::class.java.simpleName}: ${it.message}")
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == null) {
            DiagnosticsLog.record(this, "SERVICE_NULL_INTENT", "Ignored null restart intent")
            if (!isTracking && !awaitingAndroidAuto && !isSaving) {
                stopSelf()
            }
            return START_NOT_STICKY
        }

        when (action) {
            ACTION_STOP_TRACKING -> {
                when {
                    isSaving -> {
                        DiagnosticsLog.record(this, "STOP_IGNORED", "Save already in progress")
                    }
                    awaitingAndroidAuto && !isTracking -> {
                        abortWithoutSaving("ACTION_STOP_WHILE_AWAITING")
                    }
                    else -> {
                        finishTripAndStop("ACTION_STOP_TRACKING")
                    }
                }
            }

            ACTION_SYNC_ANDROID_AUTO, ACTION_START_AWAITING_ANDROID_AUTO -> {
                if (isSaving) {
                    DiagnosticsLog.record(this, "START_DEFERRED", "$action ignored while saving")
                } else if (!isTracking) {
                    requireAndroidAutoForSession = true
                    if (androidAutoVerified) {
                        startTripTracking(action.substringAfterLast('.'))
                    } else if (!awaitingAndroidAuto) {
                        awaitingAndroidAuto = true
                        promoteToForeground("Checking Android Auto connection...")
                        publishTelemetry()
                        DiagnosticsLog.record(this, "AA_AWAITING", "Started 45s handshake")
                        mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
                        mainHandler.postDelayed(
                            androidAutoTimeoutRunnable,
                            ANDROID_AUTO_HANDSHAKE_TIMEOUT_MS
                        )
                    }
                }
            }

            ACTION_START_TRACKING -> {
                if (isSaving) {
                    DiagnosticsLog.record(this, "START_DEFERRED", "START_TRACKING ignored while saving")
                } else {
                    requireAndroidAutoForSession = false
                    awaitingAndroidAuto = false
                    mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
                    if (!isTracking) {
                        startTripTracking("START_TRACKING")
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteToForeground(subtitle: String) {
        val notification = buildNotification(subtitle)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure {
            DiagnosticsLog.record(this, "SERVICE_ERROR", "startForeground: ${it::class.java.simpleName}: ${it.message}")
        }
    }

    private fun startTripTracking(source: String) {
        isTracking = true
        awaitingAndroidAuto = false
        startTimeMillis = System.currentTimeMillis()
        firstLocation = null
        lastLocation = null
        lastAcceptedDistanceLocation = null
        lastAcceptedDistanceTimeMs = 0L
        lastSpeedMps = null
        lastLocationTimeMs = 0L
        totalDistanceMeters = 0f
        idleTracker.reset(startTimeMillis)
        currentSpeedKmh = 0f
        topSpeedKmh = 0f
        speedSumKmh = 0f
        speedSamples = 0
        harshBrakeCount = 0
        rapidAccelerationCount = 0
        screenDistractionCount = 0
        recordedEvents.clear()
        lastHarshEventTimestamp = 0L
        lastDistractionTimestamp = 0L
        cancelPendingUnlock()

        promoteToForeground("Monitoring GPS speed, traffic time, and events locally.")
        DiagnosticsLog.record(this, "TRACKING_STARTED", source)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.onFailure {
            DiagnosticsLog.record(this, "SERVICE_ERROR", "screenReceiver: ${it::class.java.simpleName}: ${it.message}")
        }

        startLocationUpdates()
        publishTelemetry()
    }

    private fun startLocationUpdates() {
        val hasFine = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            DiagnosticsLog.record(this, "LOC_PERM_MISSING", "No fine/coarse location permission")
            return
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, LOCATION_INTERVAL_MS)
            .setMinUpdateIntervalMillis(LOCATION_INTERVAL_MS)
            .setMinUpdateDistanceMeters(0f)
            .build()

        runCatching {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper()
            )
        }.onFailure {
            DiagnosticsLog.record(this, "SERVICE_ERROR", "requestLocationUpdates: ${it::class.java.simpleName}: ${it.message}")
        }
    }

    private fun handleNewLocation(location: Location) {
        val nowMs = System.currentTimeMillis()
        val accuracy = if (location.hasAccuracy()) location.accuracy else 999f

        if (accuracy > TelemetryFilters.MAX_DISTANCE_ACCURACY_METERS) {
            return
        }

        if (firstLocation == null) {
            firstLocation = location
        }

        val prevDistLoc = lastAcceptedDistanceLocation
        if (prevDistLoc == null) {
            lastAcceptedDistanceLocation = location
            lastAcceptedDistanceTimeMs = nowMs
        } else {
            val results = FloatArray(1)
            Location.distanceBetween(
                prevDistLoc.latitude,
                prevDistLoc.longitude,
                location.latitude,
                location.longitude,
                results
            )
            val dtSecDist = (nowMs - lastAcceptedDistanceTimeMs) / 1000f
            if (TelemetryFilters.shouldAcceptDistanceStep(results[0], dtSecDist, accuracy)) {
                totalDistanceMeters += results[0]
                lastAcceptedDistanceLocation = location
                lastAcceptedDistanceTimeMs = nowMs
            }
        }
        // Always track the latest valid GPS fix (<= 50m) so endLat/endLng reflect true arrival.
        lastLocation = location

        val speedMps = if (location.hasSpeed()) location.speed else 0f
        val speedKmh = speedMps * 3.6f
        val dtSec = if (lastLocationTimeMs > 0L) (nowMs - lastLocationTimeMs) / 1000f else 0f
        val displacementFromStartMeters = if (!idleTracker.hasStartedMoving) {
            firstLocation?.let { startLoc ->
                val results = FloatArray(1)
                Location.distanceBetween(
                    startLoc.latitude,
                    startLoc.longitude,
                    location.latitude,
                    location.longitude,
                    results
                )
                results[0]
            }
        } else {
            null
        }

        idleTracker.onGpsSample(
            nowMillis = nowMs,
            deltaTimeSeconds = dtSec,
            speedKmh = speedKmh,
            displacementFromStartMeters = displacementFromStartMeters
        )

        if (lastLocationTimeMs > 0L) {
            val prevSpeed = lastSpeedMps
            if (prevSpeed != null && (nowMs - lastHarshEventTimestamp) >= EVENT_DEBOUNCE_MS) {
                val classification = MotionClassifier.classifyGpsDelta(
                    previousSpeedMps = prevSpeed,
                    currentSpeedMps = speedMps,
                    deltaTimeSeconds = dtSec,
                    accuracyMeters = accuracy
                )
                val deltaMps2 = if (dtSec > 0f) (speedMps - prevSpeed) / dtSec else 0f

                when (classification) {
                    MotionEventType.HARSH_BRAKE -> {
                        harshBrakeCount++
                        lastHarshEventTimestamp = nowMs
                        recordedEvents += DriveEvent(
                            sessionId = 0L,
                            timestampMillis = nowMs,
                            eventType = "HARSH_BRAKE",
                            speedBeforeKmh = prevSpeed * 3.6f,
                            speedAfterKmh = speedKmh,
                            deltaMps2 = deltaMps2,
                            latitude = location.latitude,
                            longitude = location.longitude
                        )
                    }
                    MotionEventType.RAPID_ACCELERATION -> {
                        rapidAccelerationCount++
                        lastHarshEventTimestamp = nowMs
                        recordedEvents += DriveEvent(
                            sessionId = 0L,
                            timestampMillis = nowMs,
                            eventType = "RAPID_ACCEL",
                            speedBeforeKmh = prevSpeed * 3.6f,
                            speedAfterKmh = speedKmh,
                            deltaMps2 = deltaMps2,
                            latitude = location.latitude,
                            longitude = location.longitude
                        )
                    }
                    MotionEventType.NONE -> Unit
                }
            }
        }
        lastSpeedMps = speedMps
        lastLocationTimeMs = nowMs

        currentSpeedKmh = speedKmh
        topSpeedKmh = max(topSpeedKmh, speedKmh)
        if (speedKmh >= TelemetryFilters.MOVING_AVG_SPEED_MIN_KMH) {
            speedSumKmh += speedKmh
            speedSamples++
        }
        publishTelemetry()
    }

    private fun abortWithoutSaving(reason: String) {
        awaitingAndroidAuto = false
        isTracking = false
        mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
        cancelPendingUnlock()
        tearDownListeners()
        _telemetryState.value = LiveTelemetryState()
        DiagnosticsLog.record(this, "ABORTED", reason)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun finishTripAndStop(reason: String, stopServiceWhenDone: Boolean = true) {
        if (isSaving) {
            DiagnosticsLog.record(this, "FINISH_IGNORED", "$reason (already saving)")
            return
        }
        if (!isTracking) {
            if (stopServiceWhenDone) {
                abortWithoutSaving("IDLE_$reason")
            }
            return
        }

        isTracking = false
        awaitingAndroidAuto = false
        isSaving = true
        mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
        cancelPendingUnlock()
        tearDownListeners()

        val distanceKm = ((totalDistanceMeters / 1000f) * 10f).roundToInt() / 10f
        if (distanceKm < MIN_TRIP_DISTANCE_KM) {
            val meters = totalDistanceMeters.roundToInt()
            DiagnosticsLog.record(
                this,
                "SKIPPED_SHORT",
                String.format(Locale.US, "%s (%dm / %.1f km)", reason, meters, distanceKm)
            )
            _telemetryState.value = LiveTelemetryState()
            isSaving = false
            if (stopServiceWhenDone) {
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                stopSelf()
            }
            return
        }

        val rawEndTime = System.currentTimeMillis()
        val trimSnapshot = idleTracker.buildTrimmedSnapshot(rawEndTime)
        val tripStartMillis = trimSnapshot.effectiveStartTimeMillis
        val endTime = trimSnapshot.effectiveEndTimeMillis
        val durationMinutes = max(
            1,
            TimeUnit.MILLISECONDS.toMinutes((endTime - tripStartMillis).coerceAtLeast(0L)).toInt()
        )
        val movingSec = trimSnapshot.movingSeconds.roundToInt()
        val stoppedSec = trimSnapshot.stoppedSeconds.roundToInt()
        val avgSpeedKmh = when {
            speedSamples > 0 -> ((speedSumKmh / speedSamples) * 10f).roundToInt() / 10f
            movingSec >= 5 -> ((distanceKm / (movingSec / 3600f)) * 10f).roundToInt() / 10f
            else -> (((distanceKm / durationMinutes) * 60f) * 10f).roundToInt() / 10f
        }
        val roundedTopSpeed = (topSpeedKmh * 10f).roundToInt() / 10f

        // Final 15-second grace window relative to effective driving end: never penalize parked unlocks.
        val rawEvents = recordedEvents.toList()
        val eventsSnapshot = TelemetryFilters.filterEndOfTripGraceUnlocks(rawEvents, endTime)
        val removedUnlocks = rawEvents.count { it.eventType == "SCREEN_UNLOCK" } -
            eventsSnapshot.count { it.eventType == "SCREEN_UNLOCK" }
        val finalDistractionsCount = eventsSnapshot.count { it.eventType == "SCREEN_UNLOCK" }
        if (removedUnlocks > 0) {
            DiagnosticsLog.record(this, "UNLOCK_TRIMMED", "removed=$removedUnlocks (final 15s grace)")
        }

        val safetyScore = SafetyScoreCalculator.calculate(
            distanceKm = distanceKm,
            harshBrakeCount = harshBrakeCount,
            rapidAccelerationCount = rapidAccelerationCount,
            screenDistractionCount = finalDistractionsCount
        )

        // Snapshot everything synchronously before clearing telemetry or leaving main thread.
        val startLat = firstLocation?.latitude
        val startLng = firstLocation?.longitude
        val endLat = lastLocation?.latitude
        val endLng = lastLocation?.longitude
        val stopCountSnapshot = trimSnapshot.stopCount
        val longestStopSnapshot = trimSnapshot.longestStopSeconds
        val trimTag = trimSnapshot.formatDiagnosticsTag()
        val trimSuffix = if (trimTag.isNotEmpty()) " $trimTag" else ""
        val harshBrakesSnapshot = harshBrakeCount
        val rapidAccelsSnapshot = rapidAccelerationCount
        val distractionsSnapshot = finalDistractionsCount
        val fallbackName = TripNameResolver.timeOfDayLabel(tripStartMillis)

        _telemetryState.value = LiveTelemetryState()
        DiagnosticsLog.record(
            this,
            "FINISH_TRIGGERED",
            String.format(Locale.US, "%s (%.1f km, %d ev)", reason, distanceKm, eventsSnapshot.size)
        )

        val app = application as? DrivePulseApp
        val appContext = applicationContext
        val persistScope = app?.appScope ?: serviceScope

        persistScope.launch {
            try {
                if (app == null) {
                    DiagnosticsLog.record(appContext, "SERVICE_ERROR", "DrivePulseApp unavailable")
                    return@launch
                }

                // 1) SAVE-FIRST: persist to Room immediately with fallback name inside NonCancellable.
                var targetTripId = 0L
                var geoStartLat = startLat
                var geoStartLng = startLng
                var geoEndLat = endLat
                var geoEndLng = endLng
                var geoStartTime = tripStartMillis
                var savedName = fallbackName
                var wasMerged = false
                var summarySession: DriveSession? = null

                withContext(NonCancellable) {
                    val activeJourneyId = app.preferences.getActiveJourneyId()
                    val session = DriveSession(
                        startTimeMillis = tripStartMillis,
                        endTimeMillis = endTime,
                        durationMinutes = durationMinutes,
                        distanceKm = distanceKm,
                        topSpeedKmh = roundedTopSpeed,
                        avgSpeedKmh = avgSpeedKmh,
                        harshBrakeCount = harshBrakesSnapshot,
                        rapidAccelerationCount = rapidAccelsSnapshot,
                        screenDistractionCount = distractionsSnapshot,
                        safetyScore = safetyScore,
                        tripName = fallbackName,
                        movingSeconds = movingSec,
                        stoppedSeconds = stoppedSec,
                        journeyId = activeJourneyId,
                        startLat = startLat,
                        startLng = startLng,
                        endLat = endLat,
                        endLng = endLng,
                        stopCount = stopCountSnapshot,
                        longestStopSeconds = longestStopSnapshot
                    )

                    val autoMergeEnabled = app.preferences.isAutoMergeShortStopsEnabled()
                    val prevTrip = if (autoMergeEnabled) app.repository.getLatestTripOnce() else null

                    if (prevTrip != null && TripMerger.shouldAutoMerge(prevTrip, session)) {
                        val initialMergedName = prevTrip.tripName.ifBlank { fallbackName }
                        val merged = TripMerger.mergePitStop(prevTrip, session, initialMergedName)
                        app.repository.saveMergedTripWithNewEvents(merged, eventsSnapshot)
                        targetTripId = merged.id
                        geoStartLat = merged.startLat
                        geoStartLng = merged.startLng
                        geoEndLat = merged.endLat
                        geoEndLng = merged.endLng
                        geoStartTime = merged.startTimeMillis
                        savedName = initialMergedName
                        wasMerged = true
                        summarySession = merged
                        DiagnosticsLog.record(
                            appContext,
                            "AUTO_MERGED",
                            String.format(
                                Locale.US,
                                "id=%d %.1f+%.1f=%.1fkm (%s->%s)%s",
                                merged.id,
                                prevTrip.distanceKm,
                                session.distanceKm,
                                merged.distanceKm,
                                TelemetryFilters.formatCoordPair(merged.startLat, merged.startLng),
                                TelemetryFilters.formatCoordPair(merged.endLat, merged.endLng),
                                trimSuffix
                            )
                        )
                    } else {
                        targetTripId = app.repository.saveTripWithEvents(session, eventsSnapshot)
                        summarySession = session.copy(id = targetTripId)
                        DiagnosticsLog.record(
                            appContext,
                            "SAVED_TRIP",
                            String.format(
                                Locale.US,
                                "id=%d %.1fkm (%s->%s) \"%s\"%s",
                                targetTripId,
                                distanceKm,
                                TelemetryFilters.formatCoordPair(session.startLat, session.startLng),
                                TelemetryFilters.formatCoordPair(session.endLat, session.endLng),
                                fallbackName,
                                trimSuffix
                            )
                        )
                    }
                }

                // 2) GEOCODE AFTER SAVE: Saved Places -> Nominatim -> Android Geocoder fallback.
                val savedPlaces = runCatching { app.repository.getAllSavedPlaces() }.getOrDefault(emptyList())
                val resolved = TripNameResolver.resolveTripNameWithPlaces(
                    context = appContext,
                    startLat = geoStartLat,
                    startLng = geoStartLng,
                    endLat = geoEndLat,
                    endLng = geoEndLng,
                    startTimeMillis = geoStartTime,
                    savedPlaces = savedPlaces
                )
                val finalTripName = if (targetTripId > 0L && resolved.tripName.isNotBlank() && resolved.tripName != savedName) {
                    withContext(NonCancellable) {
                        app.repository.updateTripName(targetTripId, resolved.tripName)
                    }
                    resolved.tripName
                } else {
                    savedName
                }
                if (targetTripId > 0L && (wasMerged || resolved.tripName != savedName || resolved.source != "none")) {
                    DiagnosticsLog.record(
                        appContext,
                        "GEOCODED",
                        "id=$targetTripId \"${resolved.tripName}\" ${resolved.formatDiagnosticsDetail()}"
                    )
                }

                // 3) Optional dismissible Post-Drive Summary notification after geocoding.
                val finalSummarySession = summarySession
                if (finalSummarySession != null && targetTripId > 0L && app.preferences.isPostDriveSummaryEnabled()) {
                    postTripSummaryNotification(
                        context = appContext,
                        trip = finalSummarySession.copy(id = targetTripId, tripName = finalTripName)
                    )
                }
            } catch (t: Throwable) {
                DiagnosticsLog.record(
                    appContext,
                    "SERVICE_ERROR",
                    "save: ${t::class.java.simpleName}: ${t.message}"
                )
            } finally {
                isSaving = false
                if (stopServiceWhenDone) {
                    mainHandler.post {
                        if (!isTracking && !awaitingAndroidAuto && !isSaving) {
                            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                            stopSelf()
                        }
                    }
                }
            }
        }
    }

    private fun cancelPendingUnlock() {
        hasPendingUnlock = false
        pendingUnlockLocation = null
        mainHandler.removeCallbacks(pendingUnlockRunnable)
    }

    private fun tearDownListeners() {
        cancelPendingUnlock()
        runCatching { fusedLocationClient.removeLocationUpdates(locationCallback) }
        runCatching { unregisterReceiver(screenReceiver) }
    }

    private fun publishTelemetry() {
        _telemetryState.value = LiveTelemetryState(
            isTracking = isTracking,
            awaitingAndroidAuto = awaitingAndroidAuto,
            isAndroidAutoConnected = androidAutoVerified,
            distanceKm = ((totalDistanceMeters / 1000f) * 10f).roundToInt() / 10f,
            currentSpeedKmh = (currentSpeedKmh * 10f).roundToInt() / 10f,
            topSpeedKmh = (topSpeedKmh * 10f).roundToInt() / 10f,
            harshBrakes = harshBrakeCount,
            rapidAccelerations = rapidAccelerationCount,
            screenDistractions = screenDistractionCount
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val trackingChannel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.tracking_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.tracking_channel_description)
                setShowBadge(false)
            }
            manager.createNotificationChannel(trackingChannel)

            val summaryChannel = NotificationChannel(
                SUMMARY_CHANNEL_ID,
                getString(R.string.summary_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.summary_channel_description)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(summaryChannel)
        }
    }

    private fun postTripSummaryNotification(context: Context, trip: DriveSession) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            manager.getNotificationChannel(SUMMARY_CHANNEL_ID) == null
        ) {
            val summaryChannel = NotificationChannel(
                SUMMARY_CHANNEL_ID,
                context.getString(R.string.summary_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.summary_channel_description)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(summaryChannel)
        }

        val openTripIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TRIP_ID, trip.id)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            trip.id.hashCode(),
            openTripIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "${TripNameResolver.displayTitle(trip.tripName, trip.startTimeMillis)} · Score ${trip.safetyScore}"
        val durationText = TelemetryFilters.formatDurationMinutes(trip.durationMinutes, compact = true)
        val trafficMin = trip.stoppedSeconds / 60
        val harshTotal = trip.harshBrakeCount + trip.rapidAccelerationCount
        val body = buildString {
            append(String.format(Locale.US, "%.1f km · %s", trip.distanceKm, durationText))
            if (trafficMin > 0) append(" · ${trafficMin}m traffic")
            if (harshTotal > 0) append(" · $harshTotal harsh")
        }

        val notification = NotificationCompat.Builder(context, SUMMARY_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(R.drawable.ic_stat_drivepulse)
            .setAutoCancel(true)
            .setOngoing(false)
            .setSilent(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            manager.notify(SUMMARY_NOTIFICATION_ID, notification)
        }.onFailure {
            DiagnosticsLog.record(context, "SERVICE_ERROR", "summaryNotif: ${it::class.java.simpleName}: ${it.message}")
        }
    }

    private fun buildNotification(subtitle: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DriveTrackerService::class.java).apply {
                action = ACTION_STOP_TRACKING
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.tracking_notification_title))
            .setContentText(subtitle)
            .setSmallIcon(R.drawable.ic_stat_drivepulse)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent)
            .addAction(0, "End Trip", stopIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isServiceActive = false
        mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
        cancelPendingUnlock()
        runCatching { carConnection?.type?.removeObserver(carConnectionObserver) }

        if (isTracking && !isSaving) {
            val distKm = ((totalDistanceMeters / 1000f) * 10f).roundToInt() / 10f
            if (distKm >= MIN_TRIP_DISTANCE_KM) {
                finishTripAndStop(reason = "ON_DESTROY_RESCUE", stopServiceWhenDone = false)
            } else {
                tearDownListeners()
                _telemetryState.value = LiveTelemetryState()
                DiagnosticsLog.record(this, "DESTROYED_SHORT", String.format(Locale.US, "%.1f km", distKm))
            }
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_TRACKING = "com.drivepulse.app.action.START_TRACKING"
        const val ACTION_START_AWAITING_ANDROID_AUTO =
            "com.drivepulse.app.action.START_AWAITING_ANDROID_AUTO"
        const val ACTION_SYNC_ANDROID_AUTO = "com.drivepulse.app.action.SYNC_ANDROID_AUTO"
        const val ACTION_STOP_TRACKING = "com.drivepulse.app.action.STOP_TRACKING"
        const val EXTRA_TRIP_ID = "com.drivepulse.app.extra.TRIP_ID"

        private const val CHANNEL_ID = "drivepulse_tracking_channel"
        private const val NOTIFICATION_ID = 1001
        private const val SUMMARY_CHANNEL_ID = "drivepulse_summary_channel"
        private const val SUMMARY_NOTIFICATION_ID = 1002

        private const val EVENT_DEBOUNCE_MS = 3_000L
        private const val DISTRACTION_SPEED_THRESHOLD_KMH = 15f
        private const val STOPPED_SPEED_THRESHOLD_KMH = 2f
        private const val FULL_STOP_MIN_SECONDS = 3.0f
        private const val LOCATION_INTERVAL_MS = 1_000L
        private const val MIN_TRIP_DISTANCE_KM = 0.2f
        private const val ANDROID_AUTO_HANDSHAKE_TIMEOUT_MS = 45_000L

        @Volatile
        var isServiceActive: Boolean = false
            private set

        private val _telemetryState = MutableStateFlow(LiveTelemetryState())
        val telemetryState: StateFlow<LiveTelemetryState> = _telemetryState.asStateFlow()

        private fun safeStartForegroundService(context: Context, action: String) {
            val intent = Intent(context, DriveTrackerService::class.java).apply {
                this.action = action
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure {
                DiagnosticsLog.record(
                    context,
                    "SERVICE_ERROR",
                    "startFGS($action): ${it::class.java.simpleName}: ${it.message}"
                )
            }
        }

        fun start(context: Context) {
            safeStartForegroundService(context, ACTION_START_TRACKING)
        }

        fun startAwaitingAndroidAuto(context: Context) {
            safeStartForegroundService(context, ACTION_START_AWAITING_ANDROID_AUTO)
        }

        fun syncAndroidAutoState(context: Context) {
            safeStartForegroundService(context, ACTION_SYNC_ANDROID_AUTO)
        }

        fun stop(context: Context) {
            if (!isServiceActive) {
                DiagnosticsLog.record(context, "STOP_SKIPPED", "Service not active")
                return
            }
            val intent = Intent(context, DriveTrackerService::class.java).apply {
                action = ACTION_STOP_TRACKING
            }
            runCatching {
                context.startService(intent)
            }.onFailure {
                DiagnosticsLog.record(
                    context,
                    "SERVICE_ERROR",
                    "stop: ${it::class.java.simpleName}: ${it.message}"
                )
            }
        }
    }
}
