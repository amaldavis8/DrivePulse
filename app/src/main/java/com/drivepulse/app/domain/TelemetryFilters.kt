package com.drivepulse.app.domain

import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DriveSession
import java.util.Locale

/**
 * Pure, unit-testable telemetry gating helpers for distance accumulation,
 * screen-unlock distraction checks, moving average speed, and diagnostics formatting.
 */
object TelemetryFilters {

    /** Relaxed accuracy ceiling for distance accumulation & end coordinates (meters). */
    const val MAX_DISTANCE_ACCURACY_METERS = 50.0f

    /** Ignore tiny stationary GPS jitter below this step distance (meters). */
    const val MIN_DISTANCE_STEP_METERS = 1.5f

    /** Reject wild GPS teleports above this implied speed (60 m/s = 216 km/h). */
    const val MAX_IMPLIED_SPEED_MPS = 60.0f

    /** Maximum age of the latest GPS fix to consider speed "fresh" for screen-unlock checks. */
    const val GPS_FRESHNESS_MAX_AGE_MS = 3_000L

    /** Confirmation window before recording a screen-unlock distraction. */
    const val SCREEN_UNLOCK_CONFIRM_DELAY_MS = 3_000L

    /** Minimum physical displacement (meters) during the confirmation window. */
    const val SCREEN_UNLOCK_MIN_DISPLACEMENT_METERS = 15.0f

    /** Final end-of-trip grace window where screen unlocks are ignored (parking/unplugging). */
    const val SCREEN_UNLOCK_END_GRACE_MS = 15_000L

    /** Minimum speed (km/h) for a GPS sample to count toward moving average speed. */
    const val MOVING_AVG_SPEED_MIN_KMH = 5.0f

    /**
     * Returns true if a distance step between the last accepted distance fix and a new GPS fix
     * should be added to trip distance (and advance the anchor fix).
     */
    fun shouldAcceptDistanceStep(
        stepMeters: Float,
        deltaTimeSeconds: Float,
        accuracyMeters: Float
    ): Boolean {
        if (accuracyMeters > MAX_DISTANCE_ACCURACY_METERS) return false
        if (stepMeters < MIN_DISTANCE_STEP_METERS) return false
        if (deltaTimeSeconds <= 0f) return false
        val impliedSpeedMps = stepMeters / deltaTimeSeconds
        return impliedSpeedMps <= MAX_IMPLIED_SPEED_MPS
    }

    /**
     * Returns true only when tracking is active, the latest GPS fix is fresh (<= 3s old),
     * and the vehicle speed exceeds [speedThresholdKmh].
     */
    fun isScreenUnlockFreshAndMoving(
        isTracking: Boolean,
        nowMillis: Long,
        lastLocationTimeMillis: Long,
        currentSpeedKmh: Float,
        speedThresholdKmh: Float
    ): Boolean {
        if (!isTracking) return false
        if (lastLocationTimeMillis <= 0L) return false
        val gpsAgeMs = nowMillis - lastLocationTimeMillis
        if (gpsAgeMs < 0L || gpsAgeMs > GPS_FRESHNESS_MAX_AGE_MS) return false
        return currentSpeedKmh > speedThresholdKmh
    }

    /** Returns true when the vehicle physically moved at least [SCREEN_UNLOCK_MIN_DISPLACEMENT_METERS]. */
    fun hasSufficientUnlockDisplacement(displacementMeters: Float): Boolean =
        displacementMeters >= SCREEN_UNLOCK_MIN_DISPLACEMENT_METERS

    /**
     * Removes any `SCREEN_UNLOCK` events recorded within the final [graceWindowMs] of the trip
     * so unlocking the phone right as you park never counts as a driving distraction.
     */
    fun filterEndOfTripGraceUnlocks(
        events: List<DriveEvent>,
        endTimeMillis: Long,
        graceWindowMs: Long = SCREEN_UNLOCK_END_GRACE_MS
    ): List<DriveEvent> {
        val cutoff = endTimeMillis - graceWindowMs
        return events.filterNot { ev ->
            ev.eventType == "SCREEN_UNLOCK" && ev.timestampMillis >= cutoff
        }
    }

    /**
     * Computes aggregate moving average speed across [trips], weighted by each trip's
     * `movingSeconds` when available (falls back to simple average for legacy rows).
     */
    fun computeWeightedMovingAvgSpeed(trips: List<DriveSession>): Float {
        if (trips.isEmpty()) return 0f
        val withMoving = trips.filter { it.movingSeconds > 0 && it.avgSpeedKmh > 0f }
        return if (withMoving.isNotEmpty()) {
            val totalMoving = withMoving.sumOf { it.movingSeconds.toDouble() }
            (withMoving.sumOf { it.avgSpeedKmh.toDouble() * it.movingSeconds } / totalMoving).toFloat()
        } else {
            trips.map { it.avgSpeedKmh.toDouble() }.average().toFloat()
        }
    }

    /**
     * Formats trip/journey durations: `< 60 min` uses `17m` (compact) or `17 min`;
     * `>= 60 min` always renders as `Xh Ym` (e.g., `300` -> `5h 0m`, `89` -> `1h 29m`).
     */
    fun formatDurationMinutes(minutes: Int, compact: Boolean = true): String {
        val safeMinutes = minutes.coerceAtLeast(0)
        return if (safeMinutes >= 60) {
            val hrs = safeMinutes / 60
            val rem = safeMinutes % 60
            "${hrs}h ${rem}m"
        } else if (compact) {
            "${safeMinutes}m"
        } else {
            "$safeMinutes min"
        }
    }

    /**
     * Formats a Journey date range; collapses same-day journeys to a single date (e.g. `Dec 26`)
     * instead of `Dec 26 – Dec 26`.
     */
    fun formatJourneyDateRange(
        startMillis: Long,
        endMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val startCal = java.util.Calendar.getInstance(timeZone).apply { timeInMillis = startMillis }
        val endCal = java.util.Calendar.getInstance(timeZone).apply { timeInMillis = endMillis }
        val fmt = java.text.SimpleDateFormat("MMM d", locale).apply { this.timeZone = timeZone }
        val startLabel = fmt.format(java.util.Date(startMillis))
        val sameDay = startCal.get(java.util.Calendar.YEAR) == endCal.get(java.util.Calendar.YEAR) &&
            startCal.get(java.util.Calendar.DAY_OF_YEAR) == endCal.get(java.util.Calendar.DAY_OF_YEAR)
        return if (sameDay) {
            startLabel
        } else {
            "$startLabel – ${fmt.format(java.util.Date(endMillis))}"
        }
    }

    /** Formats a coordinate pair rounded to 2 decimal places for offline diagnostics logs. */
    fun formatCoordPair(lat: Double?, lng: Double?): String {
        return if (lat != null && lng != null) {
            String.format(Locale.US, "%.2f,%.2f", lat, lng)
        } else {
            "null"
        }
    }
}
