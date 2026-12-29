package com.drivepulse.app.domain

import java.util.Locale

/**
 * Pure, unit-testable telemetry gating helpers for distance accumulation,
 * screen-unlock distraction freshness checks, and compact diagnostics formatting.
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
    const val SCREEN_UNLOCK_CONFIRM_DELAY_MS = 2_000L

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

    /** Formats a coordinate pair rounded to 2 decimal places for offline diagnostics logs. */
    fun formatCoordPair(lat: Double?, lng: Double?): String {
        return if (lat != null && lng != null) {
            String.format(Locale.US, "%.2f,%.2f", lat, lng)
        } else {
            "null"
        }
    }
}
