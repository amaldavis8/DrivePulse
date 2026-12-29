package com.drivepulse.app.domain

import com.drivepulse.app.data.local.DriveSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripMergerTest {

    private fun baseTrip(
        id: Long,
        startMillis: Long,
        endMillis: Long,
        distanceKm: Float = 5.0f,
        durationMinutes: Int = 10,
        movingSeconds: Int = 480,
        stoppedSeconds: Int = 120,
        topSpeedKmh: Float = 60f,
        avgSpeedKmh: Float = 30f,
        harshBrakes: Int = 0,
        rapidAccels: Int = 0,
        distractions: Int = 0,
        stopCount: Int = 2,
        longestStopSeconds: Int = 45,
        tripName: String = "Punkunnam → Ayyanthole",
        journeyId: Long? = null,
        note: String = "",
        startLat: Double? = 10.5250,
        startLng: Double? = 76.2100,
        endLat: Double? = 10.5350,
        endLng: Double? = 76.2250
    ) = DriveSession(
        id = id,
        startTimeMillis = startMillis,
        endTimeMillis = endMillis,
        durationMinutes = durationMinutes,
        distanceKm = distanceKm,
        topSpeedKmh = topSpeedKmh,
        avgSpeedKmh = avgSpeedKmh,
        harshBrakeCount = harshBrakes,
        rapidAccelerationCount = rapidAccels,
        screenDistractionCount = distractions,
        safetyScore = SafetyScoreCalculator.calculate(distanceKm, harshBrakes, rapidAccels, distractions),
        tripName = tripName,
        movingSeconds = movingSeconds,
        stoppedSeconds = stoppedSeconds,
        journeyId = journeyId,
        startLat = startLat,
        startLng = startLng,
        endLat = endLat,
        endLng = endLng,
        note = note,
        stopCount = stopCount,
        longestStopSeconds = longestStopSeconds
    )

    @Test
    fun shouldAutoMergeChecksGapAndRoundTrip() {
        val t0 = 1_765_000_000_000L
        val prev = baseTrip(id = 1L, startMillis = t0, endMillis = t0 + 600_000L)

        // 5-minute gap, ends far from start -> auto-merge
        val nextOk = baseTrip(
            id = 2L,
            startMillis = prev.endTimeMillis + 5 * 60_000L,
            endMillis = prev.endTimeMillis + 15 * 60_000L,
            startLat = 10.5350,
            startLng = 76.2250,
            endLat = 10.5600,
            endLng = 76.2500
        )
        assertTrue(TripMerger.shouldAutoMerge(prev, nextOk))

        // 11-minute gap -> do not auto-merge
        val nextTooLate = nextOk.copy(
            startTimeMillis = prev.endTimeMillis + 11 * 60_000L,
            endTimeMillis = prev.endTimeMillis + 21 * 60_000L
        )
        assertFalse(TripMerger.shouldAutoMerge(prev, nextTooLate))

        // Overlapping / negative gap -> do not auto-merge
        val nextNegative = nextOk.copy(
            startTimeMillis = prev.endTimeMillis - 10_000L
        )
        assertFalse(TripMerger.shouldAutoMerge(prev, nextNegative))

        // Round trip ending within 500m of prev start -> do not auto-merge
        val nextRoundTrip = nextOk.copy(
            endLat = prev.startLat!! + 0.001,
            endLng = prev.startLng!! + 0.001
        )
        assertFalse(TripMerger.shouldAutoMerge(prev, nextRoundTrip))

        // Missing coordinates within 10 min -> allow auto-merge
        val nextNoCoords = nextOk.copy(startLat = null, startLng = null, endLat = null, endLng = null)
        assertTrue(TripMerger.shouldAutoMerge(prev, nextNoCoords))
    }

    @Test
    fun mergeChronologicalCombinesMetricsRegardlessOfInputOrder() {
        val t0 = 1_765_000_000_000L
        val first = baseTrip(
            id = 10L,
            startMillis = t0,
            endMillis = t0 + 600_000L,
            distanceKm = 4.2f,
            durationMinutes = 10,
            movingSeconds = 400,
            stoppedSeconds = 200,
            topSpeedKmh = 55f,
            avgSpeedKmh = 30f,
            harshBrakes = 1,
            rapidAccels = 0,
            distractions = 0,
            stopCount = 3,
            longestStopSeconds = 70,
            journeyId = 7L,
            note = "Morning leg"
        )
        val second = baseTrip(
            id = 11L,
            startMillis = t0 + 900_000L,
            endMillis = t0 + 1_800_000L,
            distanceKm = 6.8f,
            durationMinutes = 15,
            movingSeconds = 600,
            stoppedSeconds = 300,
            topSpeedKmh = 78f,
            avgSpeedKmh = 40f,
            harshBrakes = 0,
            rapidAccels = 2,
            distractions = 1,
            stopCount = 5,
            longestStopSeconds = 110,
            endLat = 10.5700,
            endLng = 76.2600,
            note = "Highway stretch"
        )

        val merged = TripMerger.mergeChronological(
            trips = listOf(second, first), // intentionally reversed
            resolvedTripName = "Punkunnam → Ollur"
        )

        assertEquals(10L, merged.id)
        assertEquals(first.startTimeMillis, merged.startTimeMillis)
        assertEquals(second.endTimeMillis, merged.endTimeMillis)
        assertEquals(25, merged.durationMinutes)
        assertEquals(11.0f, merged.distanceKm, 0.001f)
        assertEquals(1000, merged.movingSeconds)
        assertEquals(500, merged.stoppedSeconds)
        assertEquals(78f, merged.topSpeedKmh, 0.001f)
        assertEquals(36.0f, merged.avgSpeedKmh, 0.001f)
        assertEquals(1, merged.harshBrakeCount)
        assertEquals(2, merged.rapidAccelerationCount)
        assertEquals(1, merged.screenDistractionCount)
        assertEquals(8, merged.stopCount)
        assertEquals(110, merged.longestStopSeconds)
        assertEquals(
            SafetyScoreCalculator.calculate(11.0f, 1, 2, 1),
            merged.safetyScore
        )
        assertEquals("Punkunnam → Ollur", merged.tripName)
        assertEquals(7L, merged.journeyId)
        assertEquals(first.startLat!!, merged.startLat!!, 0.00001)
        assertEquals(second.endLat!!, merged.endLat!!, 0.00001)
        assertEquals("Morning leg · Highway stretch", merged.note)
    }

    @Test
    fun mergePitStopPreservesPreviousNoteAndJourneyId() {
        val t0 = 1_765_000_000_000L
        val prev = baseTrip(
            id = 3L,
            startMillis = t0,
            endMillis = t0 + 600_000L,
            journeyId = 99L,
            note = "Original note"
        )
        val next = baseTrip(
            id = 4L,
            startMillis = t0 + 780_000L,
            endMillis = t0 + 1_380_000L,
            journeyId = null,
            note = "Ignored note"
        )

        val merged = TripMerger.mergePitStop(prev, next, "Punkunnam → Thrissur")
        assertEquals(3L, merged.id)
        assertEquals(99L, merged.journeyId)
        assertEquals("Original note", merged.note)
        assertEquals("Punkunnam → Thrissur", merged.tripName)
    }

    @Test
    fun mergePitStopPreservesStartCoordsAndUsesNewEndCoords() {
        val t0 = 1_765_000_000_000L
        // Leg 1: Perakam -> Pavaratty (7.3 km)
        val leg1 = baseTrip(
            id = 21L,
            startMillis = t0,
            endMillis = t0 + 900_000L,
            distanceKm = 7.3f,
            tripName = "Perakam → Pavaratty",
            startLat = 10.5812,
            startLng = 76.0915,
            endLat = 10.5621,
            endLng = 76.1032
        )
        // Leg 2: Pavaratty -> Chitilappilly (2.5 km)
        val leg2 = baseTrip(
            id = 22L,
            startMillis = leg1.endTimeMillis + 180_000L,
            endMillis = leg1.endTimeMillis + 600_000L,
            distanceKm = 2.5f,
            tripName = "Pavaratty → Chitilappilly",
            startLat = 10.5622,
            startLng = 76.1034,
            endLat = 10.5561,
            endLng = 76.1612
        )

        assertTrue(TripMerger.shouldAutoMerge(leg1, leg2))
        val merged = TripMerger.mergePitStop(leg1, leg2, "Perakam → Chitilappilly")
        assertEquals(9.8f, merged.distanceKm, 0.001f)
        assertEquals(leg1.startLat!!, merged.startLat!!, 0.00001)
        assertEquals(leg1.startLng!!, merged.startLng!!, 0.00001)
        assertEquals(leg2.endLat!!, merged.endLat!!, 0.00001)
        assertEquals(leg2.endLng!!, merged.endLng!!, 0.00001)
        assertEquals("Perakam → Chitilappilly", merged.tripName)

        // If leg 2 lacks end coordinates, fall back cleanly to leg 1's paired end coordinates
        val leg2MissingEnd = leg2.copy(endLat = null, endLng = null)
        val mergedFallback = TripMerger.mergePitStop(leg1, leg2MissingEnd, "Perakam → Pavaratty")
        assertEquals(leg1.endLat!!, mergedFallback.endLat!!, 0.00001)
        assertEquals(leg1.endLng!!, mergedFallback.endLng!!, 0.00001)
    }
}
