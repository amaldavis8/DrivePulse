package com.drivepulse.app.domain

import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.data.local.Journey
import com.drivepulse.app.data.local.SavedPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BackupSerializerTest {

    @Test
    fun fullBackupJsonRoundTripsAllEntitiesAndSpecialChars() {
        val journey = Journey(
            id = 12L,
            name = "Munnar \"Hills\" → Kochi",
            createdAtMillis = 1_765_000_000_000L
        )
        val trip = DriveSession(
            id = 42L,
            startTimeMillis = 1_765_010_000_000L,
            endTimeMillis = 1_765_011_800_000L,
            durationMinutes = 30,
            distanceKm = 18.4f,
            topSpeedKmh = 74.5f,
            avgSpeedKmh = 36.8f,
            harshBrakeCount = 1,
            rapidAccelerationCount = 2,
            screenDistractionCount = 1,
            safetyScore = 88,
            tripName = "Chitilappilly → Thrissur",
            movingSeconds = 1440,
            stoppedSeconds = 360,
            journeyId = 12L,
            startLat = 10.5561,
            startLng = 76.1612,
            endLat = 10.5276,
            endLng = 76.2144,
            note = "Heavy rain near \"Round\"\\East",
            stopCount = 8,
            longestStopSeconds = 100
        )
        val events = listOf(
            DriveEvent(
                id = 100L,
                sessionId = 42L,
                timestampMillis = 1_765_010_600_000L,
                eventType = "HARSH_BRAKE",
                speedBeforeKmh = 58.0f,
                speedAfterKmh = 22.0f,
                deltaMps2 = -3.8f,
                latitude = 10.5401,
                longitude = 76.1902
            ),
            DriveEvent(
                id = 101L,
                sessionId = 42L,
                timestampMillis = 1_765_011_200_000L,
                eventType = "SCREEN_UNLOCK",
                speedBeforeKmh = 40.0f,
                speedAfterKmh = 40.0f,
                deltaMps2 = 0f,
                latitude = null,
                longitude = null
            )
        )

        val savedPlace = SavedPlace(
            id = 7L,
            name = "Chitilappilly",
            latitude = 10.5561,
            longitude = 76.1612,
            radiusMeters = 300f
        )

        val backup = DrivePulseBackup(
            schemaVersion = 1,
            exportedAtMillis = 1_765_020_000_000L,
            journeys = listOf(journey),
            trips = listOf(trip),
            events = events,
            savedPlaces = listOf(savedPlace)
        )

        val json = BackupSerializer.toJson(backup)
        val parsed = BackupSerializer.fromJson(json)

        assertNotNull(parsed)
        assertEquals(1, parsed!!.schemaVersion)
        assertEquals(1_765_020_000_000L, parsed.exportedAtMillis)

        assertEquals(1, parsed.journeys.size)
        assertEquals(journey, parsed.journeys[0])

        assertEquals(1, parsed.trips.size)
        val parsedTrip = parsed.trips[0]
        assertEquals(trip.id, parsedTrip.id)
        assertEquals(trip.startTimeMillis, parsedTrip.startTimeMillis)
        assertEquals(trip.endTimeMillis, parsedTrip.endTimeMillis)
        assertEquals(trip.durationMinutes, parsedTrip.durationMinutes)
        assertEquals(trip.distanceKm, parsedTrip.distanceKm, 0.001f)
        assertEquals(trip.topSpeedKmh, parsedTrip.topSpeedKmh, 0.001f)
        assertEquals(trip.avgSpeedKmh, parsedTrip.avgSpeedKmh, 0.001f)
        assertEquals(trip.harshBrakeCount, parsedTrip.harshBrakeCount)
        assertEquals(trip.rapidAccelerationCount, parsedTrip.rapidAccelerationCount)
        assertEquals(trip.screenDistractionCount, parsedTrip.screenDistractionCount)
        assertEquals(trip.safetyScore, parsedTrip.safetyScore)
        assertEquals(trip.tripName, parsedTrip.tripName)
        assertEquals(trip.movingSeconds, parsedTrip.movingSeconds)
        assertEquals(trip.stoppedSeconds, parsedTrip.stoppedSeconds)
        assertEquals(trip.journeyId, parsedTrip.journeyId)
        assertEquals(trip.startLat!!, parsedTrip.startLat!!, 0.00001)
        assertEquals(trip.startLng!!, parsedTrip.startLng!!, 0.00001)
        assertEquals(trip.endLat!!, parsedTrip.endLat!!, 0.00001)
        assertEquals(trip.endLng!!, parsedTrip.endLng!!, 0.00001)
        assertEquals(trip.note, parsedTrip.note)
        assertEquals(trip.stopCount, parsedTrip.stopCount)
        assertEquals(trip.longestStopSeconds, parsedTrip.longestStopSeconds)

        assertEquals(2, parsed.events.size)
        assertEquals(events[0].eventType, parsed.events[0].eventType)
        assertEquals(events[0].deltaMps2, parsed.events[0].deltaMps2, 0.001f)
        assertEquals(events[0].latitude!!, parsed.events[0].latitude!!, 0.00001)
        assertNull(parsed.events[1].latitude)
        assertNull(parsed.events[1].longitude)

        assertEquals(1, parsed.savedPlaces.size)
        assertEquals(savedPlace.name, parsed.savedPlaces[0].name)
        assertEquals(savedPlace.latitude, parsed.savedPlaces[0].latitude, 0.00001)
        assertEquals(savedPlace.longitude, parsed.savedPlaces[0].longitude, 0.00001)
        assertEquals(savedPlace.radiusMeters, parsed.savedPlaces[0].radiusMeters, 0.01f)
    }

    @Test
    fun legacyJsonWithoutStopMetricsDefaultsToZero() {
        val legacyJson = """
            {
              "schemaVersion": 1,
              "exportedAtMillis": 1765020000000,
              "journeys": [],
              "trips": [
                {
                  "id": 9,
                  "startTimeMillis": 1765010000000,
                  "endTimeMillis": 1765011200000,
                  "durationMinutes": 20,
                  "distanceKm": 10.5,
                  "topSpeedKmh": 65.0,
                  "avgSpeedKmh": 31.5,
                  "harshBrakeCount": 0,
                  "rapidAccelerationCount": 0,
                  "screenDistractionCount": 0,
                  "safetyScore": 100,
                  "tripName": "Legacy Trip"
                }
              ],
              "events": []
            }
        """.trimIndent()
        val parsed = BackupSerializer.fromJson(legacyJson)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.trips.size)
        assertEquals(0, parsed.trips[0].stopCount)
        assertEquals(0, parsed.trips[0].longestStopSeconds)
        assertEquals(0, parsed.savedPlaces.size)
    }

    @Test
    fun planRestoreDeduplicatesExistingTripsJourneysAndEvents() {
        val existingJourney = Journey(id = 1L, name = "Weekend Trip", createdAtMillis = 1_765_000_000_000L)
        val existingTrip = DriveSession(
            id = 5L,
            startTimeMillis = 1_765_010_000_000L,
            endTimeMillis = 1_765_011_000_000L,
            durationMinutes = 16,
            distanceKm = 9.8f,
            topSpeedKmh = 68f,
            avgSpeedKmh = 36f,
            harshBrakeCount = 0,
            rapidAccelerationCount = 0,
            screenDistractionCount = 0,
            safetyScore = 100,
            tripName = "Existing Trip",
            journeyId = 1L
        )
        val existingPlace = SavedPlace(
            id = 3L,
            name = "Chitilappilly",
            latitude = 10.5561,
            longitude = 76.1612,
            radiusMeters = 300f
        )

        val backupJourneySame = Journey(id = 99L, name = " weekend trip ", createdAtMillis = 1_765_000_000_000L)
        val backupJourneyNew = Journey(id = 100L, name = "Kochi Run", createdAtMillis = 1_765_100_000_000L)
        val backupTripDup = existingTrip.copy(id = 50L)
        val backupTripNew = existingTrip.copy(
            id = 51L,
            startTimeMillis = 1_765_200_000_000L,
            endTimeMillis = 1_765_201_200_000L,
            tripName = "New Leg",
            journeyId = 99L
        )
        val dupEvent = DriveEvent(
            id = 1L,
            sessionId = 50L,
            timestampMillis = 1_765_010_500_000L,
            eventType = "HARSH_BRAKE",
            speedBeforeKmh = 50f,
            speedAfterKmh = 20f
        )
        val newEvent = DriveEvent(
            id = 2L,
            sessionId = 51L,
            timestampMillis = 1_765_200_500_000L,
            eventType = "RAPID_ACCEL",
            speedBeforeKmh = 18f,
            speedAfterKmh = 46f,
            deltaMps2 = 3.1f
        )
        val dupPlace = SavedPlace(
            id = 10L,
            name = " chitilappilly ",
            latitude = 10.5565, // ~45m away -> duplicate
            longitude = 76.1614,
            radiusMeters = 300f
        )
        val sameNameFarPlace = SavedPlace(
            id = 11L,
            name = "Chitilappilly",
            latitude = 10.5800, // >2 km away -> distinct
            longitude = 76.1612,
            radiusMeters = 300f
        )
        val newPlace = SavedPlace(
            id = 12L,
            name = "Punkunnam",
            latitude = 10.5380,
            longitude = 76.2080,
            radiusMeters = 300f
        )

        val backup = DrivePulseBackup(
            journeys = listOf(backupJourneySame, backupJourneyNew),
            trips = listOf(backupTripDup, backupTripNew, backupTripNew.copy(id = 52L)),
            events = listOf(dupEvent, newEvent),
            savedPlaces = listOf(dupPlace, sameNameFarPlace, newPlace, newPlace.copy(id = 13L))
        )

        val plan = BackupSerializer.planRestore(
            backup = backup,
            existingJourneys = listOf(existingJourney),
            existingTrips = listOf(existingTrip),
            existingSavedPlaces = listOf(existingPlace)
        )

        assertEquals(1, plan.newJourneys.size)
        assertEquals("Kochi Run", plan.newJourneys[0].name)
        assertEquals(1L, plan.reusedJourneyIdMap[99L])
        assertEquals(1, plan.newTrips.size)
        assertEquals("New Leg", plan.newTrips[0].tripName)
        assertEquals(2, plan.skippedTripCount)
        assertEquals(1, plan.eventsByBackupSessionId.size)
        assertEquals(1, plan.eventsByBackupSessionId[51L]?.size)
        assertEquals(2, plan.newSavedPlaces.size)
        assertEquals(listOf("Chitilappilly", "Punkunnam"), plan.newSavedPlaces.map { it.name })
    }

    @Test
    fun malformedJsonReturnsNull() {
        assertNull(BackupSerializer.fromJson(""))
        assertNull(BackupSerializer.fromJson("{not valid json"))
        assertNull(BackupSerializer.fromJson("{\"unrelated\": 123}"))
    }
}
