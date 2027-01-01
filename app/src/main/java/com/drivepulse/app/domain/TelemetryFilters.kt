package com.drivepulse.app.domain

import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DriveSession
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Snapshot of trip duration and traffic-stop metrics after trimming pre-drive and post-drive idle.
 */
data class IdleTrimSnapshot(
    val hasStartedMoving: Boolean,
    val effectiveStartTimeMillis: Long,
    val effectiveEndTimeMillis: Long,
    val movingSeconds: Float,
    val stoppedSeconds: Float,
    val stopCount: Int,
    val longestStopSeconds: Int,
    val trimmedStartMillis: Long,
    val trimmedEndMillis: Long
) {
    /** Compact diagnostics tag such as `trim=+2m start / -5m end`, or empty when negligible. */
    fun formatDiagnosticsTag(): String {
        val parts = mutableListOf<String>()
        if (trimmedStartMillis >= MIN_LOGGED_TRIM_MS) {
            parts += "+${formatTrimDuration(trimmedStartMillis)} start"
        }
        if (trimmedEndMillis >= MIN_LOGGED_TRIM_MS) {
            parts += "-${formatTrimDuration(trimmedEndMillis)} end"
        }
        return if (parts.isEmpty()) "" else "trim=${parts.joinToString(" / ")}"
    }

    companion object {
        const val MIN_LOGGED_TRIM_MS = 5_000L

        private fun formatTrimDuration(ms: Long): String {
            val secs = (ms / 1_000L).coerceAtLeast(0L)
            return if (secs >= 60L) {
                "${(secs + 30L) / 60L}m"
            } else {
                "${secs}s"
            }
        }
    }
}

/**
 * Lightweight pure-Kotlin tracker that trims pre-drive warm-up and post-drive parked idle
 * from trip start/end timestamps, traffic time, stop counts, and longest stop duration.
 */
class TripIdleTracker(
    private val stoppedSpeedThresholdKmh: Float = 2.0f,
    private val movingSpeedThresholdKmh: Float = TelemetryFilters.MOVING_AVG_SPEED_MIN_KMH,
    private val rolloutDisplacementMeters: Float = TelemetryFilters.SCREEN_UNLOCK_MIN_DISPLACEMENT_METERS,
    private val fullStopMinSeconds: Float = 3.0f
) {
    var sessionStartTimeMillis: Long = 0L
        private set
    var hasStartedMoving: Boolean = false
        private set
    var effectiveStartTimeMillis: Long = 0L
        private set
    var lastMovingTimeMillis: Long = 0L
        private set
    var movingSecondsAcc: Float = 0f
        private set
    var stoppedSecondsAcc: Float = 0f
        private set
    var currentStopSecondsAcc: Float = 0f
        private set
    var currentStopCounted: Boolean = false
        private set
    var stopCount: Int = 0
        private set
    var completedLongestStopSecondsAcc: Float = 0f
        private set

    fun reset(startTimeMillis: Long) {
        sessionStartTimeMillis = startTimeMillis
        hasStartedMoving = false
        effectiveStartTimeMillis = startTimeMillis
        lastMovingTimeMillis = 0L
        movingSecondsAcc = 0f
        stoppedSecondsAcc = 0f
        currentStopSecondsAcc = 0f
        currentStopCounted = false
        stopCount = 0
        completedLongestStopSecondsAcc = 0f
    }

    /**
     * Advances idle/moving/stop state from a single valid GPS fix.
     *
     * While `!hasStartedMoving`, no stopped time or stop counts are accumulated. Once speed reaches
     * [movingSpeedThresholdKmh] or displacement from the initial parked fix reaches
     * [rolloutDisplacementMeters], `effectiveStartTimeMillis` anchors to [nowMillis].
     *
     * @return true if this fix transitioned [hasStartedMoving] from false to true
     */
    fun onGpsSample(
        nowMillis: Long,
        deltaTimeSeconds: Float,
        speedKmh: Float,
        displacementFromStartMeters: Float?
    ): Boolean {
        if (!hasStartedMoving) {
            val rollingBySpeed = speedKmh >= movingSpeedThresholdKmh
            val rollingByDisplacement = displacementFromStartMeters != null &&
                displacementFromStartMeters >= rolloutDisplacementMeters
            if (rollingBySpeed || rollingByDisplacement) {
                hasStartedMoving = true
                effectiveStartTimeMillis = nowMillis
                lastMovingTimeMillis = nowMillis
                return true
            }
            return false
        }

        if (speedKmh >= movingSpeedThresholdKmh) {
            lastMovingTimeMillis = nowMillis
            if (currentStopCounted) {
                completedLongestStopSecondsAcc = max(completedLongestStopSecondsAcc, currentStopSecondsAcc)
            }
            currentStopSecondsAcc = 0f
            currentStopCounted = false
        }

        if (deltaTimeSeconds in 0.2f..10f) {
            if (speedKmh < stoppedSpeedThresholdKmh) {
                stoppedSecondsAcc += deltaTimeSeconds
                currentStopSecondsAcc += deltaTimeSeconds
                if (!currentStopCounted && currentStopSecondsAcc >= fullStopMinSeconds) {
                    stopCount++
                    currentStopCounted = true
                }
            } else {
                movingSecondsAcc += deltaTimeSeconds
            }
        }
        return false
    }

    /**
     * Produces the trimmed trip timing and stop metrics at finish time.
     * Trailing stationary time after [lastMovingTimeMillis] is excluded from `stoppedSeconds`,
     * `stopCount`, and `longestStopSeconds`.
     */
    fun buildTrimmedSnapshot(rawEndTimeMillis: Long): IdleTrimSnapshot {
        if (!hasStartedMoving) {
            return IdleTrimSnapshot(
                hasStartedMoving = false,
                effectiveStartTimeMillis = sessionStartTimeMillis,
                effectiveEndTimeMillis = rawEndTimeMillis,
                movingSeconds = 0f,
                stoppedSeconds = 0f,
                stopCount = 0,
                longestStopSeconds = 0,
                trimmedStartMillis = 0L,
                trimmedEndMillis = 0L
            )
        }

        val effectiveEnd = if (lastMovingTimeMillis > effectiveStartTimeMillis) {
            lastMovingTimeMillis.coerceAtMost(rawEndTimeMillis)
        } else {
            rawEndTimeMillis
        }

        val adjustedStopped = (stoppedSecondsAcc - currentStopSecondsAcc).coerceAtLeast(0f)
        val adjustedStopCount = if (currentStopCounted) {
            (stopCount - 1).coerceAtLeast(0)
        } else {
            stopCount
        }
        val longestStop = completedLongestStopSecondsAcc.roundToInt()

        return IdleTrimSnapshot(
            hasStartedMoving = true,
            effectiveStartTimeMillis = effectiveStartTimeMillis,
            effectiveEndTimeMillis = effectiveEnd,
            movingSeconds = movingSecondsAcc,
            stoppedSeconds = adjustedStopped,
            stopCount = adjustedStopCount,
            longestStopSeconds = longestStop,
            trimmedStartMillis = (effectiveStartTimeMillis - sessionStartTimeMillis).coerceAtLeast(0L),
            trimmedEndMillis = (rawEndTimeMillis - effectiveEnd).coerceAtLeast(0L)
        )
    }
}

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
