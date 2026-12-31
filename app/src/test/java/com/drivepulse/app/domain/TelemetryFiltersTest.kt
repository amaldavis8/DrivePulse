package com.drivepulse.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelemetryFiltersTest {

    @Test
    fun distanceFilterHandlesAccuracyDipsAndRejectsTeleports() {
        // Valid 1s step at 50 km/h (13.9 m/s) with 38m accuracy (inside relaxed 50m distance gate)
        assertTrue(
            TelemetryFilters.shouldAcceptDistanceStep(
                stepMeters = 13.9f,
                deltaTimeSeconds = 1.0f,
                accuracyMeters = 38.0f
            )
        )

        // Poor fix > 50m accuracy -> rejected
        assertFalse(
            TelemetryFilters.shouldAcceptDistanceStep(
                stepMeters = 15.0f,
                deltaTimeSeconds = 1.0f,
                accuracyMeters = 52.0f
            )
        )

        // Recovery after a 15-second dip at ~50 km/h (208m / 15s = 13.9 m/s) -> accepted
        assertTrue(
            TelemetryFilters.shouldAcceptDistanceStep(
                stepMeters = 208.0f,
                deltaTimeSeconds = 15.0f,
                accuracyMeters = 12.0f
            )
        )

        // Tiny stationary jitter (< 1.5m) -> rejected
        assertFalse(
            TelemetryFilters.shouldAcceptDistanceStep(
                stepMeters = 1.2f,
                deltaTimeSeconds = 1.0f,
                accuracyMeters = 8.0f
            )
        )

        // Wild GPS teleport (500m in 2s = 250 m/s > 60 m/s) -> rejected
        assertFalse(
            TelemetryFilters.shouldAcceptDistanceStep(
                stepMeters = 500.0f,
                deltaTimeSeconds = 2.0f,
                accuracyMeters = 10.0f
            )
        )

        // Boundary speed exactly at 60 m/s (216 km/h) -> accepted
        assertTrue(
            TelemetryFilters.shouldAcceptDistanceStep(
                stepMeters = 60.0f,
                deltaTimeSeconds = 1.0f,
                accuracyMeters = 20.0f
            )
        )

        // Invalid dtSec <= 0 -> rejected
        assertFalse(
            TelemetryFilters.shouldAcceptDistanceStep(
                stepMeters = 10.0f,
                deltaTimeSeconds = 0.0f,
                accuracyMeters = 10.0f
            )
        )
    }

    @Test
    fun screenUnlockRequiresFreshGpsAndMovingSpeed() {
        val now = 1_765_000_010_000L

        // Fresh (1.2s ago) and moving at 22 km/h (> 15 km/h) -> passes
        assertTrue(
            TelemetryFilters.isScreenUnlockFreshAndMoving(
                isTracking = true,
                nowMillis = now,
                lastLocationTimeMillis = now - 1_200L,
                currentSpeedKmh = 22.0f,
                speedThresholdKmh = 15.0f
            )
        )

        // Stale GPS (5s old) still holding 20 km/h after parking -> rejected
        assertFalse(
            TelemetryFilters.isScreenUnlockFreshAndMoving(
                isTracking = true,
                nowMillis = now,
                lastLocationTimeMillis = now - 5_000L,
                currentSpeedKmh = 20.0f,
                speedThresholdKmh = 15.0f
            )
        )

        // Exact 3s boundary is fresh; 3001ms is stale
        assertTrue(
            TelemetryFilters.isScreenUnlockFreshAndMoving(
                isTracking = true,
                nowMillis = now,
                lastLocationTimeMillis = now - 3_000L,
                currentSpeedKmh = 18.0f,
                speedThresholdKmh = 15.0f
            )
        )
        assertFalse(
            TelemetryFilters.isScreenUnlockFreshAndMoving(
                isTracking = true,
                nowMillis = now,
                lastLocationTimeMillis = now - 3_001L,
                currentSpeedKmh = 18.0f,
                speedThresholdKmh = 15.0f
            )
        )

        // Stopped or slow (15 km/h is not > 15 km/h) -> rejected
        assertFalse(
            TelemetryFilters.isScreenUnlockFreshAndMoving(
                isTracking = true,
                nowMillis = now,
                lastLocationTimeMillis = now - 500L,
                currentSpeedKmh = 15.0f,
                speedThresholdKmh = 15.0f
            )
        )

        // Tracking stopped -> rejected
        assertFalse(
            TelemetryFilters.isScreenUnlockFreshAndMoving(
                isTracking = false,
                nowMillis = now,
                lastLocationTimeMillis = now - 500L,
                currentSpeedKmh = 40.0f,
                speedThresholdKmh = 15.0f
            )
        )
    }

    @Test
    fun formatCoordPairRoundsToTwoDecimals() {
        assertEquals("10.56,76.16", TelemetryFilters.formatCoordPair(10.5561, 76.1612))
        assertEquals("null", TelemetryFilters.formatCoordPair(null, 76.1612))
        assertEquals("null", TelemetryFilters.formatCoordPair(10.5561, null))
    }

    @Test
    fun unlockDisplacementAndEndOfTripGraceFilterWork() {
        assertFalse(TelemetryFilters.hasSufficientUnlockDisplacement(14.9f))
        assertTrue(TelemetryFilters.hasSufficientUnlockDisplacement(15.0f))
        assertTrue(TelemetryFilters.hasSufficientUnlockDisplacement(28.5f))

        val endTime = 1_765_001_000_000L
        val events = listOf(
            com.drivepulse.app.data.local.DriveEvent(
                id = 1L, sessionId = 1L, timestampMillis = endTime - 20_000L,
                eventType = "SCREEN_UNLOCK", speedBeforeKmh = 35f, speedAfterKmh = 34f
            ),
            com.drivepulse.app.data.local.DriveEvent(
                id = 2L, sessionId = 1L, timestampMillis = endTime - 15_000L,
                eventType = "SCREEN_UNLOCK", speedBeforeKmh = 18f, speedAfterKmh = 17f
            ),
            com.drivepulse.app.data.local.DriveEvent(
                id = 3L, sessionId = 1L, timestampMillis = endTime - 4_000L,
                eventType = "SCREEN_UNLOCK", speedBeforeKmh = 16f, speedAfterKmh = 16f
            ),
            com.drivepulse.app.data.local.DriveEvent(
                id = 4L, sessionId = 1L, timestampMillis = endTime - 3_000L,
                eventType = "HARSH_BRAKE", speedBeforeKmh = 30f, speedAfterKmh = 8f, deltaMps2 = -3.6f
            )
        )

        val filtered = TelemetryFilters.filterEndOfTripGraceUnlocks(events, endTime)
        assertEquals(listOf(1L, 4L), filtered.map { it.id })
    }

    @Test
    fun computeWeightedMovingAvgSpeedWeightsByMovingSeconds() {
        val highway = com.drivepulse.app.data.local.DriveSession(
            id = 1L, startTimeMillis = 0L, endTimeMillis = 2_400_000L, durationMinutes = 40,
            distanceKm = 40f, topSpeedKmh = 80f, avgSpeedKmh = 60f,
            harshBrakeCount = 0, rapidAccelerationCount = 0, screenDistractionCount = 0,
            safetyScore = 100, movingSeconds = 2_400, stoppedSeconds = 0
        )
        val errand = highway.copy(
            id = 2L, durationMinutes = 10, distanceKm = 1f, avgSpeedKmh = 15f,
            movingSeconds = 240, stoppedSeconds = 360
        )

        val weighted = TelemetryFilters.computeWeightedMovingAvgSpeed(listOf(highway, errand))
        // (60 * 2400 + 15 * 240) / 2640 = 147600 / 2640 = 55.909...
        assertEquals(55.9f, weighted, 0.05f)
        assertEquals(0f, TelemetryFilters.computeWeightedMovingAvgSpeed(emptyList()), 0.001f)
    }

    @Test
    fun formatsDurationsOverAnHourAsHoursAndMinutes() {
        assertEquals("0m", TelemetryFilters.formatDurationMinutes(0, compact = true))
        assertEquals("17m", TelemetryFilters.formatDurationMinutes(17, compact = true))
        assertEquals("17 min", TelemetryFilters.formatDurationMinutes(17, compact = false))
        assertEquals("1h 0m", TelemetryFilters.formatDurationMinutes(60, compact = true))
        assertEquals("1h 29m", TelemetryFilters.formatDurationMinutes(89, compact = false))
        assertEquals("5h 0m", TelemetryFilters.formatDurationMinutes(300, compact = true))
    }

    @Test
    fun collapsesSameDayJourneyDateRange() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val dec26Morning = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 26, 8, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec26Evening = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 26, 20, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec28Morning = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 28, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals(
            "Dec 26",
            TelemetryFilters.formatJourneyDateRange(dec26Morning, dec26Evening, utc, java.util.Locale.US)
        )
        assertEquals(
            "Dec 26 – Dec 28",
            TelemetryFilters.formatJourneyDateRange(dec26Morning, dec28Morning, utc, java.util.Locale.US)
        )
    }
}
