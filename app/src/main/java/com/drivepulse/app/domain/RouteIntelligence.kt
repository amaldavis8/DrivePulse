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

    private const val ZONE_RADIUS_METERS = 500.0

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
            routeName = target.tripName.ifBlank { "Frequent Route" },
            tripCount = matches.size,
            avgDurationMinutes = avgDuration,
            durationDeltaMinutes = target.durationMinutes - avgDuration,
            avgStoppedMinutes = avgStoppedMin,
            avgSpeedKmh = avgSpeed,
            avgSafetyScore = avgScore
        )
    }

    fun isSameRoute(a: DriveSession, b: DriveSession): Boolean {
        if (a.startLat != null && a.startLng != null && a.endLat != null && a.endLng != null &&
            b.startLat != null && b.startLng != null && b.endLat != null && b.endLng != null
        ) {
            val startDist = haversineMeters(a.startLat, a.startLng, b.startLat, b.startLng)
            val endDist = haversineMeters(a.endLat, a.endLng, b.endLat, b.endLng)
            if (startDist <= ZONE_RADIUS_METERS && endDist <= ZONE_RADIUS_METERS) {
                return true
            }
        }

        val nameA = a.tripName.trim()
        val nameB = b.tripName.trim()
        if (nameA.isNotEmpty() && nameA.equals(nameB, ignoreCase = true) && !nameA.startsWith("Drive •")) {
            return true
        }
        return false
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
