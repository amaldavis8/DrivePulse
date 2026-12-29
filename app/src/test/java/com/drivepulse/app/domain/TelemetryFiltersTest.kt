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
}
