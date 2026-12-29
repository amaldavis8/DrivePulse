package com.drivepulse.app.domain

import com.drivepulse.app.data.local.DriveSession
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure, unit-testable helper for auto-merging short pit stops (≤ 10 min)
 * and manually merging multiple trips chronologically into a single DriveSession.
 */
object TripMerger {

    const val AUTO_MERGE_MAX_GAP_MS = 10 * 60 * 1000L
    const val ROUND_TRIP_RADIUS_METERS = 500.0

    /**
     * Checks whether [newTrip] qualifies to auto-merge into [prevTrip] as a short pit stop.
     * - Gap between `prevTrip.endTimeMillis` and `newTrip.startTimeMillis` must be in `[0, 10 min]`.
     * - Must NOT be a quick out-and-back round trip (end of `newTrip` within 500m of start of `prevTrip`).
     */
    fun shouldAutoMerge(prevTrip: DriveSession, newTrip: DriveSession): Boolean {
        val gapMs = newTrip.startTimeMillis - prevTrip.endTimeMillis
        if (gapMs !in 0L..AUTO_MERGE_MAX_GAP_MS) return false

        val startLat = prevTrip.startLat
        val startLng = prevTrip.startLng
        val endLat = newTrip.endLat
        val endLng = newTrip.endLng
        if (startLat != null && startLng != null && endLat != null && endLng != null) {
            val returnDist = RouteIntelligence.haversineMeters(startLat, startLng, endLat, endLng)
            if (returnDist <= ROUND_TRIP_RADIUS_METERS) {
                return false
            }
        }
        return true
    }

    /**
     * Merges a chronologically ordered list of trips (at least 2, sorted by `startTimeMillis` ASC)
     * into one [DriveSession] keeping the earliest trip's `id`, `startTimeMillis`, `startLat`,
     * `startLng`, `journeyId`, and combining notes/metrics cleanly.
     *
     * @param resolvedTripName optional Geocoder-resolved name from earliest start to latest end.
     */
    fun mergeChronological(
        trips: List<DriveSession>,
        resolvedTripName: String? = null
    ): DriveSession {
        require(trips.isNotEmpty()) { "Cannot merge an empty list of trips" }
        val ordered = trips.sortedBy { it.startTimeMillis }
        if (ordered.size == 1) return ordered.first()

        val first = ordered.first()
        val last = ordered.last()

        val totalDistanceKm =
            ((ordered.sumOf { it.distanceKm.toDouble() }) * 10.0).roundToInt() / 10f
        val totalMovingSec = ordered.sumOf { it.movingSeconds }
        val totalStoppedSec = ordered.sumOf { it.stoppedSeconds }
        val totalDurationMinutes = max(1, ordered.sumOf { it.durationMinutes })

        val totalHarshBrakes = ordered.sumOf { it.harshBrakeCount }
        val totalRapidAccels = ordered.sumOf { it.rapidAccelerationCount }
        val totalDistractions = ordered.sumOf { it.screenDistractionCount }
        val totalStopCount = ordered.sumOf { it.stopCount }
        val maxLongestStopSec = ordered.maxOf { it.longestStopSeconds }
        val maxTopSpeed = ordered.maxOf { it.topSpeedKmh }

        // Weight average speed by moving seconds when available; otherwise by duration minutes
        val avgSpeedKmh = if (totalMovingSec > 0 && ordered.all { it.movingSeconds > 0 }) {
            val weighted = ordered.sumOf { it.avgSpeedKmh.toDouble() * it.movingSeconds } / totalMovingSec
            (weighted * 10.0).roundToInt() / 10f
        } else {
            val weighted = ordered.sumOf { it.avgSpeedKmh.toDouble() * max(1, it.durationMinutes) } / totalDurationMinutes
            (weighted * 10.0).roundToInt() / 10f
        }

        val safetyScore = SafetyScoreCalculator.calculate(
            distanceKm = totalDistanceKm,
            harshBrakeCount = totalHarshBrakes,
            rapidAccelerationCount = totalRapidAccels,
            screenDistractionCount = totalDistractions
        )

        val combinedNote = ordered
            .map { it.note.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" · ")

        val fallbackName = resolvedTripName?.takeIf { it.isNotBlank() }
            ?: first.tripName.ifBlank { TripNameResolver.timeOfDayLabel(first.startTimeMillis) }

        val startTrip = if (first.startLat != null && first.startLng != null) {
            first
        } else {
            ordered.firstOrNull { it.startLat != null && it.startLng != null } ?: first
        }
        val endTrip = if (last.endLat != null && last.endLng != null) {
            last
        } else {
            ordered.lastOrNull { it.endLat != null && it.endLng != null } ?: last
        }

        return DriveSession(
            id = first.id,
            startTimeMillis = first.startTimeMillis,
            endTimeMillis = max(first.endTimeMillis, last.endTimeMillis),
            durationMinutes = totalDurationMinutes,
            distanceKm = totalDistanceKm,
            topSpeedKmh = maxTopSpeed,
            avgSpeedKmh = avgSpeedKmh,
            harshBrakeCount = totalHarshBrakes,
            rapidAccelerationCount = totalRapidAccels,
            screenDistractionCount = totalDistractions,
            safetyScore = safetyScore,
            tripName = fallbackName,
            movingSeconds = totalMovingSec,
            stoppedSeconds = totalStoppedSec,
            journeyId = first.journeyId ?: ordered.firstNotNullOfOrNull { it.journeyId },
            startLat = startTrip.startLat,
            startLng = startTrip.startLng,
            endLat = endTrip.endLat,
            endLng = endTrip.endLng,
            note = combinedNote,
            stopCount = totalStopCount,
            longestStopSeconds = maxLongestStopSec
        )
    }

    /** Convenience overload for auto-merging a newly finished pit-stop leg into the previous trip. */
    fun mergePitStop(
        prevTrip: DriveSession,
        newTrip: DriveSession,
        resolvedTripName: String? = null
    ): DriveSession = mergeChronological(
        trips = listOf(prevTrip, newTrip),
        resolvedTripName = resolvedTripName
    ).copy(
        note = prevTrip.note,
        journeyId = prevTrip.journeyId
    )
}
