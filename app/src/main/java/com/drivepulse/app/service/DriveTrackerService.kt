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
import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.domain.MotionClassifier
import com.drivepulse.app.domain.MotionEventType
import com.drivepulse.app.domain.SafetyScoreCalculator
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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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

    private var startTimeMillis = 0L
    private var firstLocation: Location? = null
    private var lastLocation: Location? = null
    private var lastSpeedMps: Float? = null
    private var lastLocationTimeMs = 0L

    private var totalDistanceMeters = 0f
    private var movingSecondsAcc = 0f
    private var stoppedSecondsAcc = 0f
    private var hasStartedMoving = false
    private var currentStopSecondsAcc = 0f
    private var stopCountedForCurrentStop = false
    private var stopCount = 0
    private var longestStopSecondsAcc = 0f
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

    private val androidAutoTimeoutRunnable = Runnable {
        if (awaitingAndroidAuto && !androidAutoVerified) {
            abortWithoutSaving()
        }
    }

    private val carConnectionObserver = Observer<Int> { connectionType ->
        val connected = connectionType == CarConnection.CONNECTION_TYPE_PROJECTION ||
            connectionType == CarConnection.CONNECTION_TYPE_NATIVE

        if (connected) {
            androidAutoVerified = true
            awaitingAndroidAuto = false
            mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
            if (!isTracking) {
                startTripTracking()
            } else {
                publishTelemetry()
            }
        } else {
            val wasVerified = androidAutoVerified
            androidAutoVerified = false
            if (requireAndroidAutoForSession && wasVerified && isTracking) {
                finishTripAndStop()
            }
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_SCREEN_ON || action == Intent.ACTION_USER_PRESENT) {
                val now = System.currentTimeMillis()
                if (currentSpeedKmh > DISTRACTION_SPEED_THRESHOLD_KMH &&
                    (now - lastDistractionTimestamp) >= EVENT_DEBOUNCE_MS
                ) {
                    screenDistractionCount++
                    lastDistractionTimestamp = now
                    recordedEvents += DriveEvent(
                        sessionId = 0L,
                        timestampMillis = now,
                        eventType = "SCREEN_UNLOCK",
                        speedBeforeKmh = currentSpeedKmh,
                        speedAfterKmh = currentSpeedKmh,
                        deltaMps2 = 0f,
                        latitude = lastLocation?.latitude,
                        longitude = lastLocation?.longitude
                    )
                    publishTelemetry()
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
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()

        carConnection = CarConnection(this).also { conn ->
            conn.type.observeForever(carConnectionObserver)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_TRACKING -> {
                if (awaitingAndroidAuto && !isTracking) {
                    abortWithoutSaving()
                } else {
                    finishTripAndStop()
                }
                return START_NOT_STICKY
            }

            ACTION_SYNC_ANDROID_AUTO, ACTION_START_AWAITING_ANDROID_AUTO -> {
                if (!isTracking) {
                    requireAndroidAutoForSession = true
                    if (androidAutoVerified) {
                        startTripTracking()
                    } else if (!awaitingAndroidAuto) {
                        awaitingAndroidAuto = true
                        promoteToForeground("Checking Android Auto connection...")
                        publishTelemetry()
                        mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
                        mainHandler.postDelayed(
                            androidAutoTimeoutRunnable,
                            ANDROID_AUTO_HANDSHAKE_TIMEOUT_MS
                        )
                    }
                }
            }

            ACTION_START_TRACKING, null -> {
                requireAndroidAutoForSession = false
                awaitingAndroidAuto = false
                mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
                if (!isTracking) {
                    startTripTracking()
                }
            }
        }
        return START_STICKY
    }

    private fun promoteToForeground(subtitle: String) {
        val notification = buildNotification(subtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startTripTracking() {
        isTracking = true
        awaitingAndroidAuto = false
        startTimeMillis = System.currentTimeMillis()
        firstLocation = null
        lastLocation = null
        lastSpeedMps = null
        lastLocationTimeMs = 0L
        totalDistanceMeters = 0f
        movingSecondsAcc = 0f
        stoppedSecondsAcc = 0f
        hasStartedMoving = false
        currentStopSecondsAcc = 0f
        stopCountedForCurrentStop = false
        stopCount = 0
        longestStopSecondsAcc = 0f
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

        promoteToForeground("Monitoring GPS speed, traffic time, and events locally.")

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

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

        if (!hasFine && !hasCoarse) return

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, LOCATION_INTERVAL_MS)
            .setMinUpdateIntervalMillis(LOCATION_INTERVAL_MS)
            .setMinUpdateDistanceMeters(0f)
            .build()

        fusedLocationClient.requestLocationUpdates(
            request,
            locationCallback,
            Looper.getMainLooper()
        )
    }

    private fun handleNewLocation(location: Location) {
        val nowMs = System.currentTimeMillis()
        val accuracy = if (location.hasAccuracy()) location.accuracy else 999f

        if (firstLocation == null && accuracy <= 50f) {
            firstLocation = location
        }

        lastLocation?.let { prev ->
            if (accuracy <= MotionClassifier.MAX_GPS_ACCURACY_METERS) {
                val results = FloatArray(1)
                Location.distanceBetween(
                    prev.latitude,
                    prev.longitude,
                    location.latitude,
                    location.longitude,
                    results
                )
                if (results[0] >= 1.5f) {
                    totalDistanceMeters += results[0]
                }
            }
        }
        lastLocation = location

        val speedMps = if (location.hasSpeed()) location.speed else 0f
        val speedKmh = speedMps * 3.6f

        if (lastLocationTimeMs > 0L) {
            val dtSec = (nowMs - lastLocationTimeMs) / 1000f
            if (dtSec in 0.2f..10f) {
                if (speedKmh < STOPPED_SPEED_THRESHOLD_KMH) {
                    stoppedSecondsAcc += dtSec
                    if (hasStartedMoving) {
                        currentStopSecondsAcc += dtSec
                        if (!stopCountedForCurrentStop && currentStopSecondsAcc >= FULL_STOP_MIN_SECONDS) {
                            stopCount++
                            stopCountedForCurrentStop = true
                        }
                        if (stopCountedForCurrentStop) {
                            longestStopSecondsAcc = max(longestStopSecondsAcc, currentStopSecondsAcc)
                        }
                    }
                } else {
                    movingSecondsAcc += dtSec
                    hasStartedMoving = true
                    currentStopSecondsAcc = 0f
                    stopCountedForCurrentStop = false
                }
            }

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
        if (speedKmh > STOPPED_SPEED_THRESHOLD_KMH) {
            speedSumKmh += speedKmh
            speedSamples++
        }
        publishTelemetry()
    }

    private fun abortWithoutSaving() {
        awaitingAndroidAuto = false
        isTracking = false
        mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
        tearDownListeners()
        _telemetryState.value = LiveTelemetryState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun finishTripAndStop() {
        if (!isTracking) {
            abortWithoutSaving()
            return
        }
        isTracking = false
        awaitingAndroidAuto = false
        mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
        tearDownListeners()

        val distanceKm = ((totalDistanceMeters / 1000f) * 10f).roundToInt() / 10f
        if (distanceKm < MIN_TRIP_DISTANCE_KM) {
            _telemetryState.value = LiveTelemetryState()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val endTime = System.currentTimeMillis()
        val durationMinutes = max(
            1,
            TimeUnit.MILLISECONDS.toMinutes(endTime - startTimeMillis).toInt()
        )
        val avgSpeedKmh = if (speedSamples > 0) {
            ((speedSumKmh / speedSamples) * 10f).roundToInt() / 10f
        } else {
            (((distanceKm / durationMinutes) * 60f) * 10f).roundToInt() / 10f
        }
        val roundedTopSpeed = (topSpeedKmh * 10f).roundToInt() / 10f

        val safetyScore = SafetyScoreCalculator.calculate(
            distanceKm = distanceKm,
            harshBrakeCount = harshBrakeCount,
            rapidAccelerationCount = rapidAccelerationCount,
            screenDistractionCount = screenDistractionCount
        )

        val startLat = firstLocation?.latitude
        val startLng = firstLocation?.longitude
        val endLat = lastLocation?.latitude
        val endLng = lastLocation?.longitude
        val movingSec = movingSecondsAcc.roundToInt()
        val stoppedSec = stoppedSecondsAcc.roundToInt()
        val stopCountSnapshot = stopCount
        val longestStopSnapshot = longestStopSecondsAcc.roundToInt()
        val eventsSnapshot = recordedEvents.toList()

        _telemetryState.value = LiveTelemetryState()

        serviceScope.launch {
            val app = application as? DrivePulseApp
            val activeJourneyId = app?.preferences?.getActiveJourneyId()
            val resolvedName = TripNameResolver.resolveTripName(
                context = applicationContext,
                startLat = startLat,
                startLng = startLng,
                endLat = endLat,
                endLng = endLng,
                startTimeMillis = startTimeMillis
            )

            val session = DriveSession(
                startTimeMillis = startTimeMillis,
                endTimeMillis = endTime,
                durationMinutes = durationMinutes,
                distanceKm = distanceKm,
                topSpeedKmh = roundedTopSpeed,
                avgSpeedKmh = avgSpeedKmh,
                harshBrakeCount = harshBrakeCount,
                rapidAccelerationCount = rapidAccelerationCount,
                screenDistractionCount = screenDistractionCount,
                safetyScore = safetyScore,
                tripName = resolvedName,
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

            val autoMergeEnabled = app?.preferences?.isAutoMergeShortStopsEnabled() ?: true
            val prevTrip = if (autoMergeEnabled) app?.repository?.getLatestTripOnce() else null

            if (prevTrip != null && TripMerger.shouldAutoMerge(prevTrip, session)) {
                val mergedName = TripNameResolver.resolveTripName(
                    context = applicationContext,
                    startLat = prevTrip.startLat,
                    startLng = prevTrip.startLng,
                    endLat = session.endLat,
                    endLng = session.endLng,
                    startTimeMillis = prevTrip.startTimeMillis
                )
                val merged = TripMerger.mergePitStop(prevTrip, session, mergedName)
                app?.repository?.saveMergedTripWithNewEvents(merged, eventsSnapshot)
            } else {
                app?.repository?.saveTripWithEvents(session, eventsSnapshot)
            }

            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun tearDownListeners() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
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
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.tracking_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.tracking_channel_description)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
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
        mainHandler.removeCallbacks(androidAutoTimeoutRunnable)
        carConnection?.type?.removeObserver(carConnectionObserver)
        if (isTracking) {
            tearDownListeners()
            _telemetryState.value = LiveTelemetryState()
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

        private const val CHANNEL_ID = "drivepulse_tracking_channel"
        private const val NOTIFICATION_ID = 1001

        private const val EVENT_DEBOUNCE_MS = 3_000L
        private const val DISTRACTION_SPEED_THRESHOLD_KMH = 15f
        private const val STOPPED_SPEED_THRESHOLD_KMH = 2f
        private const val FULL_STOP_MIN_SECONDS = 3.0f
        private const val LOCATION_INTERVAL_MS = 1_000L
        private const val MIN_TRIP_DISTANCE_KM = 0.2f
        private const val ANDROID_AUTO_HANDSHAKE_TIMEOUT_MS = 45_000L

        private val _telemetryState = MutableStateFlow(LiveTelemetryState())
        val telemetryState: StateFlow<LiveTelemetryState> = _telemetryState.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, DriveTrackerService::class.java).apply {
                action = ACTION_START_TRACKING
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startAwaitingAndroidAuto(context: Context) {
            val intent = Intent(context, DriveTrackerService::class.java).apply {
                action = ACTION_START_AWAITING_ANDROID_AUTO
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun syncAndroidAutoState(context: Context) {
            val intent = Intent(context, DriveTrackerService::class.java).apply {
                action = ACTION_SYNC_ANDROID_AUTO
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, DriveTrackerService::class.java).apply {
                action = ACTION_STOP_TRACKING
            }
            context.startService(intent)
        }
    }
}
