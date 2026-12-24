package com.drivepulse.app.domain

import com.drivepulse.app.data.local.DriveSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteAndCsvImportTest {

    @Test
    fun analyzesRepeatRouteByCoordinatesAndName() {
        val trip1 = DriveSession(
            id = 1L,
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_001_200_000L,
            durationMinutes = 20,
            distanceKm = 12.0f,
            topSpeedKmh = 68f,
            avgSpeedKmh = 36f,
            harshBrakeCount = 0,
            rapidAccelerationCount = 0,
            screenDistractionCount = 0,
            safetyScore = 100,
            tripName = "Ollur → Thrissur",
            movingSeconds = 960,
            stoppedSeconds = 240,
            startLat = 10.4810,
            startLng = 76.2350,
            endLat = 10.5276,
            endLng = 76.2144
        )
        val trip2 = trip1.copy(
            id = 2L,
            durationMinutes = 26,
            safetyScore = 90
        )

        val comparison = RouteIntelligence.analyzeForTrip(trip2, listOf(trip1, trip2))
        assertNotNull(comparison)
        assertEquals(2, comparison!!.tripCount)
        assertEquals(23, comparison.avgDurationMinutes)
        assertEquals(3, comparison.durationDeltaMinutes)
        assertEquals(95, comparison.avgSafetyScore)
    }

    @Test
    fun doesNotMatchTripsOver500mApartEvenWithSameName() {
        val trip1 = DriveSession(
            id = 1L,
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_001_200_000L,
            durationMinutes = 20,
            distanceKm = 5.0f,
            topSpeedKmh = 60f,
            avgSpeedKmh = 30f,
            harshBrakeCount = 0,
            rapidAccelerationCount = 0,
            screenDistractionCount = 0,
            safetyScore = 100,
            tripName = "Thrissur → Thrissur",
            startLat = 10.5100,
            startLng = 76.2100,
            endLat = 10.5276,
            endLng = 76.2144
        )
        // Shift start latitude by ~0.01 deg (~1.1 km apart)
        val trip2 = trip1.copy(
            id = 2L,
            startLat = 10.5200,
            startLng = 76.2100
        )

        assertFalse(RouteIntelligence.isSameRoute(trip1, trip2))
        assertNull(RouteIntelligence.analyzeForTrip(trip2, listOf(trip1, trip2)))
    }

    @Test
    fun nameFallbackAppliesOnlyWhenCoordsMissingAndExplicitPointToPoint() {
        val base = DriveSession(
            id = 1L,
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_001_200_000L,
            durationMinutes = 18,
            distanceKm = 8.0f,
            topSpeedKmh = 58f,
            avgSpeedKmh = 27f,
            harshBrakeCount = 0,
            rapidAccelerationCount = 0,
            screenDistractionCount = 0,
            safetyScore = 100,
            tripName = "Punkunnam → Ayyanthole"
        )
        assertTrue(RouteIntelligence.isSameRoute(base, base.copy(id = 2L)))

        listOf(
            "Drive around Thrissur",
            "Drive • 6:55 pm",
            "Morning Drive",
            "Afternoon Drive",
            "Evening Drive",
            "Night Drive",
            "Unnamed Drive",
            "Punkunnam → "
        ).forEach { genericName ->
            val a = base.copy(tripName = genericName)
            val b = base.copy(id = 2L, tripName = genericName)
            assertFalse("Should not match generic name: $genericName", RouteIntelligence.isSameRoute(a, b))
        }
    }

    @Test
    fun csvExportAndImportRoundTripsCleanly() {
        val original = DriveSession(
            id = 7L,
            startTimeMillis = 1_700_000_040_000L,
            endTimeMillis = 1_700_001_240_000L,
            durationMinutes = 20,
            distanceKm = 15.2f,
            topSpeedKmh = 80.5f,
            avgSpeedKmh = 45.6f,
            harshBrakeCount = 1,
            rapidAccelerationCount = 2,
            screenDistractionCount = 0,
            safetyScore = 93,
            tripName = "Ollur, South → Thrissur",
            movingSeconds = 1020,
            stoppedSeconds = 180
        )
        val csv = CsvExporter.buildCsvContent(listOf(original))
        val parsed = CsvExporter.parseCsvContent(csv)

        assertEquals(1, parsed.size)
        assertEquals("Ollur, South → Thrissur", parsed[0].tripName)
        assertEquals(20, parsed[0].durationMinutes)
        assertEquals(17 * 60, parsed[0].movingSeconds)
        assertEquals(3 * 60, parsed[0].stoppedSeconds)
        assertEquals(93, parsed[0].safetyScore)
    }
}
