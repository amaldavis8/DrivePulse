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

    @Test
    fun preDriveIdleShiftsStartTimeAndSuppressesStops() {
        val t0 = 1_765_000_000_000L
        val tracker = TripIdleTracker()
        tracker.reset(t0)

        // 5 minutes parked (1s cadence, 0 km/h, 0m displacement)
        for (sec in 0..300) {
            val started = tracker.onGpsSample(
                nowMillis = t0 + sec * 1_000L,
                deltaTimeSeconds = if (sec == 0) 0f else 1.0f,
                speedKmh = 0f,
                displacementFromStartMeters = 1.5f
            )
            assertFalse(started)
            assertFalse(tracker.hasStartedMoving)
        }

        // Roll out at t0 + 301s at 8 km/h
        val rolloutTime = t0 + 301_000L
        assertTrue(
            tracker.onGpsSample(
                nowMillis = rolloutTime,
                deltaTimeSeconds = 1.0f,
                speedKmh = 8.0f,
                displacementFromStartMeters = 4.0f
            )
        )
        assertTrue(tracker.hasStartedMoving)
        assertEquals(rolloutTime, tracker.effectiveStartTimeMillis)

        // Drive smoothly for 10 seconds at 35 km/h
        for (i in 1..10) {
            tracker.onGpsSample(
                nowMillis = rolloutTime + i * 1_000L,
                deltaTimeSeconds = 1.0f,
                speedKmh = 35.0f,
                displacementFromStartMeters = null
            )
        }

        val snapshot = tracker.buildTrimmedSnapshot(rawEndTimeMillis = rolloutTime + 10_000L)
        assertEquals(rolloutTime, snapshot.effectiveStartTimeMillis)
        assertEquals(rolloutTime + 10_000L, snapshot.effectiveEndTimeMillis)
        assertEquals(0f, snapshot.stoppedSeconds, 0.01f)
        assertEquals(0, snapshot.stopCount)
        assertEquals(0, snapshot.longestStopSeconds)
        assertEquals(301_000L, snapshot.trimmedStartMillis)
        assertEquals(0L, snapshot.trimmedEndMillis)
        assertEquals("trim=+5m start", snapshot.formatDiagnosticsTag())
    }

    @Test
    fun midTripStopIsCountedAndPostDriveParkedTimeIsTrimmed() {
        val t0 = 1_765_000_000_000L
        val tracker = TripIdleTracker()
        tracker.reset(t0)

        // 2 min pre-drive warm-up
        for (sec in 0..120) {
            tracker.onGpsSample(t0 + sec * 1_000L, if (sec == 0) 0f else 1f, 0f, 0f)
        }
        var now = t0 + 121_000L
        // Rollout via displacement >= 15m even at low speed
        assertTrue(tracker.onGpsSample(now, 1f, 3.5f, 15.2f))
        val rolloutTime = now

        // Drive for 60s at 40 km/h
        for (i in 1..60) {
            now += 1_000L
            tracker.onGpsSample(now, 1f, 40f, null)
        }

        // Mid-trip 45s red light
        for (i in 1..45) {
            now += 1_000L
            tracker.onGpsSample(now, 1f, 0f, null)
        }

        // Resume driving for 60s at 35 km/h (commits 45s mid-trip stop)
        for (i in 1..60) {
            now += 1_000L
            tracker.onGpsSample(now, 1f, 35f, null)
        }
        val lastMovingTime = now

        // Post-drive parked music for 8 minutes (480s), including a brief 2.5 km/h GPS drift blip
        for (i in 1..480) {
            now += 1_000L
            val speed = if (i == 240) 2.5f else 0f
            tracker.onGpsSample(now, 1f, speed, null)
        }

        val snapshot = tracker.buildTrimmedSnapshot(rawEndTimeMillis = now)
        assertEquals(rolloutTime, snapshot.effectiveStartTimeMillis)
        assertEquals(lastMovingTime, snapshot.effectiveEndTimeMillis)
        assertEquals(45f, snapshot.stoppedSeconds, 0.5f)
        assertEquals(1, snapshot.stopCount)
        assertEquals(45, snapshot.longestStopSeconds)
        assertEquals(121_000L, snapshot.trimmedStartMillis)
        assertEquals(480_000L, snapshot.trimmedEndMillis)
        assertEquals("trim=+2m start / -8m end", snapshot.formatDiagnosticsTag())
    }

    @Test
    fun stationarySessionNeverStartsMovingOrCountsStops() {
        val t0 = 1_765_000_000_000L
        val tracker = TripIdleTracker()
        tracker.reset(t0)

        for (sec in 0..300) {
            tracker.onGpsSample(t0 + sec * 1_000L, if (sec == 0) 0f else 1f, 0.5f, 3.0f)
        }

        assertFalse(tracker.hasStartedMoving)
        val snapshot = tracker.buildTrimmedSnapshot(rawEndTimeMillis = t0 + 300_000L)
        assertFalse(snapshot.hasStartedMoving)
        assertEquals(0f, snapshot.stoppedSeconds, 0.01f)
        assertEquals(0, snapshot.stopCount)
        assertEquals(0, snapshot.longestStopSeconds)
        assertEquals("", snapshot.formatDiagnosticsTag())
    }

    @Test
    fun screenUnlocksDuringPreDriveAndPostDriveIdleAreExcluded() {
        val t0 = 1_765_000_000_000L
        val tracker = TripIdleTracker()
        tracker.reset(t0)

        // Pre-drive unlock check: gated by hasStartedMoving
        val preDriveAllowed = TelemetryFilters.isScreenUnlockFreshAndMoving(
            isTracking = tracker.hasStartedMoving,
            nowMillis = t0 + 10_000L,
            lastLocationTimeMillis = t0 + 9_500L,
            currentSpeedKmh = 18f, // even if noisy GPS speed spikes
            speedThresholdKmh = 15f
        )
        assertFalse(preDriveAllowed)

        // Roll out, drive 60s, park for 8 min
        val rolloutTime = t0 + 120_000L
        tracker.onGpsSample(rolloutTime, 1f, 12f, 20f)
        val lastMovingTime = rolloutTime + 60_000L
        tracker.onGpsSample(lastMovingTime, 1f, 40f, null)
        val rawEndTime = lastMovingTime + 480_000L
        val snapshot = tracker.buildTrimmedSnapshot(rawEndTime)

        val events = listOf(
            com.drivepulse.app.data.local.DriveEvent(
                id = 1L, sessionId = 1L, timestampMillis = rolloutTime + 25_000L,
                eventType = "SCREEN_UNLOCK", speedBeforeKmh = 35f, speedAfterKmh = 35f
            ),
            com.drivepulse.app.data.local.DriveEvent(
                id = 2L, sessionId = 1L, timestampMillis = lastMovingTime - 10_000L,
                eventType = "SCREEN_UNLOCK", speedBeforeKmh = 20f, speedAfterKmh = 18f
            ),
            com.drivepulse.app.data.local.DriveEvent(
                id = 3L, sessionId = 1L, timestampMillis = lastMovingTime + 120_000L,
                eventType = "SCREEN_UNLOCK", speedBeforeKmh = 18f, speedAfterKmh = 16f
            )
        )

        // Grace window is anchored to trimmed effectiveEndTimeMillis (lastMovingTime)
        val kept = TelemetryFilters.filterEndOfTripGraceUnlocks(events, snapshot.effectiveEndTimeMillis)
        assertEquals(listOf(1L), kept.map { it.id })
    }
}
