package com.drivepulse.app.domain

import com.drivepulse.app.data.local.DriveSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripNameAndCsvTest {

    @Test
    fun formatsDistinctStartAndEndLocalities() {
        val name = TripNameResolver.formatTripName("Ollur", "Thrissur", 0L)
        assertEquals("Ollur → Thrissur", name)
    }

    @Test
    fun formatsSameLocalityAsDriveAround() {
        val name = TripNameResolver.formatTripName("Thrissur", "Thrissur", 0L)
        assertEquals("Drive around Thrissur", name)
    }

    @Test
    fun buildsValidCsvWithMovingAndStoppedMinutes() {
        val session = DriveSession(
            id = 1L,
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_001_200_000L,
            durationMinutes = 20,
            distanceKm = 14.5f,
            topSpeedKmh = 72.0f,
            avgSpeedKmh = 43.5f,
            harshBrakeCount = 0,
            rapidAccelerationCount = 1,
            screenDistractionCount = 0,
            safetyScore = 98,
            tripName = "Ollur, West → Thrissur",
            movingSeconds = 960,
            stoppedSeconds = 240
        )
        val csv = CsvExporter.buildCsvContent(listOf(session))
        assertTrue(csv.contains("\"Ollur, West → Thrissur\""))
        assertTrue(csv.contains(",20,16,4,14.5,"))
    }
}
