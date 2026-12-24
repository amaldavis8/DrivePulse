package com.drivepulse.app.domain

import com.drivepulse.app.data.local.DriveSession
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class RouteComparison(
    val routeName: String,
    val tripCount: Int,
    val avgDurationMinutes: Int,
    val durationDeltaMinutes: Int,
    val avgStoppedMinutes: Int,
    val avgSpeedKmh: Float,
    val avgSafetyScore: Int
)

object RouteIntelligence {

    const val ZONE_RADIUS_METERS = 500.0

    private val GENERIC_ROUTE_NAMES = setOf(
        "Morning Drive",
        "Afternoon Drive",
        "Evening Drive",
        "Night Drive",
        "Unnamed Drive"
    )

    fun analyzeForTrip(
        target: DriveSession,
        allTrips: List<DriveSession>
    ): RouteComparison? {
        val matches = allTrips.filter { candidate ->
            isSameRoute(target, candidate)
        }
        if (matches.size < 2) return null

        val avgDuration = matches.map { it.durationMinutes }.average().roundToInt()
        val avgStoppedMin = matches.map { it.stoppedSeconds / 60.0 }.average().roundToInt()
        val avgSpeed = matches.map { it.avgSpeedKmh.toDouble() }.average().toFloat()
        val avgScore = matches.map { it.safetyScore }.average().roundToInt()

        return RouteComparison(
            routeName = TripNameResolver.displayTitle(target.tripName, target.startTimeMillis),
            tripCount = matches.size,
            avgDurationMinutes = avgDuration,
            durationDeltaMinutes = target.durationMinutes - avgDuration,
            avgStoppedMinutes = avgStoppedMin,
            avgSpeedKmh = avgSpeed,
            avgSafetyScore = avgScore
        )
    }

    /**
     * Strict Point A → Point B route matching:
     * - When BOTH trips have start & end GPS coordinates, strictly compare Haversine distance
     *   against [ZONE_RADIUS_METERS] (never fall back to matching names).
     * - Only fall back to name matching when GPS coordinates are missing (e.g., legacy CSV imports),
     *   and only for explicit "A → B" route names (never generic or "Drive around ..." labels).
     */
    fun isSameRoute(a: DriveSession, b: DriveSession): Boolean {
        val hasCoordsA = a.startLat != null && a.startLng != null && a.endLat != null && a.endLng != null
        val hasCoordsB = b.startLat != null && b.startLng != null && b.endLat != null && b.endLng != null

        if (hasCoordsA && hasCoordsB) {
            val startDist = haversineMeters(a.startLat!!, a.startLng!!, b.startLat!!, b.startLng!!)
            val endDist = haversineMeters(a.endLat!!, a.endLng!!, b.endLat!!, b.endLng!!)
            return startDist <= ZONE_RADIUS_METERS && endDist <= ZONE_RADIUS_METERS
        }

        val nameA = a.tripName.trim()
        val nameB = b.tripName.trim()
        if (!isExplicitPointToPointName(nameA) || !isExplicitPointToPointName(nameB)) {
            return false
        }
        return nameA.equals(nameB, ignoreCase = true)
    }

    fun isExplicitPointToPointName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("Drive around", ignoreCase = true)) return false
        if (trimmed.startsWith("Drive •", ignoreCase = true)) return false
        if (GENERIC_ROUTE_NAMES.any { it.equals(trimmed, ignoreCase = true) }) return false
        val parts = trimmed.split("→")
        return parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val sinLat = sin(dLat / 2.0)
        val sinLon = sin(dLon / 2.0)
        val h = sinLat * sinLat +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sinLon * sinLon
        return 2.0 * r * atan2(sqrt(h), sqrt(1.0 - h))
    }
}
