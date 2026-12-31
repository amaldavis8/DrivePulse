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

    @Test
    fun fallsBackToTimeOfDayWithoutTimestamp() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val cal = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 23, 8, 15, 0)
        }
        assertEquals("Morning Drive", TripNameResolver.timeOfDayLabel(cal.timeInMillis, utc))

        cal.set(java.util.Calendar.HOUR_OF_DAY, 14)
        assertEquals("Afternoon Drive", TripNameResolver.timeOfDayLabel(cal.timeInMillis, utc))

        cal.set(java.util.Calendar.HOUR_OF_DAY, 18)
        assertEquals("Evening Drive", TripNameResolver.timeOfDayLabel(cal.timeInMillis, utc))
        assertEquals("Evening Drive", TripNameResolver.displayTitle("Drive • 6:55 pm", cal.timeInMillis, utc))
        assertEquals("Evening Drive", TripNameResolver.displayTitle("", cal.timeInMillis, utc))

        cal.set(java.util.Calendar.HOUR_OF_DAY, 23)
        assertEquals("Night Drive", TripNameResolver.timeOfDayLabel(cal.timeInMillis, utc))

        assertEquals(
            "Chitilappilly → Thrissur",
            TripNameResolver.displayTitle("Chitilappilly → Thrissur", cal.timeInMillis, utc)
        )
    }

    @Test
    fun selectsSpecificTownWithoutDistrictVariantOverwriting() {
        // Town outside main city: keep locality "Chitilappilly" instead of subLocality "Trissur"
        assertEquals(
            "Chitilappilly",
            TripNameResolver.selectBestPlaceName(
                locality = "Chitilappilly",
                subLocality = "Trissur",
                subAdminArea = "Thrissur",
                adminArea = "Kerala"
            )
        )

        // Inside main city ("Thrissur"): prefer specific neighborhood "Amalanagar"
        assertEquals(
            "Amalanagar",
            TripNameResolver.selectBestPlaceName(
                locality = "Thrissur",
                subLocality = "Amalanagar",
                subAdminArea = "Thrissur",
                adminArea = "Kerala"
            )
        )

        // Both city and subLocality are district variants ("Thrissur" / "Trissur"): fall back to locality
        assertEquals(
            "Thrissur",
            TripNameResolver.selectBestPlaceName(
                locality = "Thrissur",
                subLocality = "Trissur",
                subAdminArea = "Thrissur",
                adminArea = "Kerala"
            )
        )

        // Direct spelling variant helper verification
        assertTrue(TripNameResolver.isDistrictVariant("Trissur", "Thrissur"))
        assertTrue(TripNameResolver.isDistrictVariant("thrissur", "TRISSUR"))
    }

    @Test
    fun formatsTripTimeRangeSubtitleCleanly() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val startCal = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 23, 17, 18, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val endCal = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 23, 17, 46, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }

        val subtitle = TripNameResolver.formatTripTimeRangeSubtitle(
            startTimeMillis = startCal.timeInMillis,
            endTimeMillis = endCal.timeInMillis,
            timeZone = utc,
            locale = java.util.Locale.US
        )
        assertEquals("Wed, Dec 23 • 5:18 pm – 5:46 pm", subtitle)

        val single = TripNameResolver.formatTripTimeRangeSubtitle(
            startTimeMillis = startCal.timeInMillis,
            endTimeMillis = startCal.timeInMillis,
            timeZone = utc,
            locale = java.util.Locale.US
        )
        assertEquals("Wed, Dec 23 • 5:18 pm", single)
    }

    @Test
    fun parsesNominatimAddressAndNeverUsesRoad() {
        val suburbJson = """
            {
              "address": {
                "road": "Shoranur Road",
                "suburb": "Patturaikkal",
                "city": "Thrissur",
                "county": "Thrissur",
                "state": "Kerala"
              }
            }
        """.trimIndent()
        assertEquals("Patturaikkal", TripNameResolver.parseNominatimPlaceName(suburbJson))

        val neighbourhoodJson = """
            {
              "address": {
                "road": "Guruvayur Road",
                "neighbourhood": "Amalanagar",
                "suburb": "Puzhakkal",
                "city": "Thrissur"
              }
            }
        """.trimIndent()
        assertEquals("Puzhakkal", TripNameResolver.parseNominatimPlaceName(neighbourhoodJson))

        val neighbourhoodFallbackJson = """
            {
              "address": {
                "road": "Guruvayur Road",
                "neighbourhood": "Amalanagar",
                "county": "Thrissur"
              }
            }
        """.trimIndent()
        assertEquals("Amalanagar", TripNameResolver.parseNominatimPlaceName(neighbourhoodFallbackJson))

        val villageJson = """
            {
              "address": {
                "road": "State Highway 22",
                "village": "Chitilappilly",
                "county": "Thrissur",
                "state": "Kerala"
              }
            }
        """.trimIndent()
        assertEquals("Chitilappilly", TripNameResolver.parseNominatimPlaceName(villageJson))

        // Road-only response must return null (never emit bogus road names)
        val roadOnlyJson = """{ "address": { "road": "Shoranur Road" } }"""
        assertEquals(null, TripNameResolver.parseNominatimPlaceName(roadOnlyJson))
        assertEquals(null, TripNameResolver.parseNominatimPlaceName("{not json"))
    }

    @Test
    fun androidFallbackDropsSubLocality() {
        assertEquals(
            "Thrissur",
            TripNameResolver.selectAndroidFallbackPlace(
                locality = "Thrissur",
                subAdminArea = "Thrissur District",
                adminArea = "Kerala"
            )
        )
        assertEquals(
            "Thrissur District",
            TripNameResolver.selectAndroidFallbackPlace(
                locality = null,
                subAdminArea = "Thrissur District",
                adminArea = "Kerala"
            )
        )
        assertEquals(
            "Kerala",
            TripNameResolver.selectAndroidFallbackPlace(
                locality = "",
                subAdminArea = " ",
                adminArea = "Kerala"
            )
        )
    }

    @Test
    fun findsClosestSavedPlaceWithinRadius() {
        val home = com.drivepulse.app.data.local.SavedPlace(
            id = 1L,
            name = "Chitilappilly",
            latitude = 10.5561,
            longitude = 76.1612,
            radiusMeters = 300f
        )
        val temple = com.drivepulse.app.data.local.SavedPlace(
            id = 2L,
            name = "Amalanagar",
            latitude = 10.5570,
            longitude = 76.1618,
            radiusMeters = 300f
        )

        // ~120m from home, closer to temple (~15m) -> picks temple
        assertEquals(
            "Amalanagar",
            TripNameResolver.findClosestSavedPlace(10.5569, 76.1617, listOf(home, temple))?.name
        )

        // Exact match on home (~0m)
        assertEquals(
            "Chitilappilly",
            TripNameResolver.findClosestSavedPlace(10.5561, 76.1612, listOf(home))?.name
        )

        // ~450m away -> outside 300m geofence
        assertEquals(
            null,
            TripNameResolver.findClosestSavedPlace(10.5602, 76.1612, listOf(home))
        )
    }

    @Test
    fun formatsPerEndpointDiagnosticsDetail() {
        val resolved = ResolvedTripName(
            tripName = "Chitilappilly → Punkunnam",
            startPlace = "Chitilappilly",
            endPlace = "Punkunnam",
            source = "saved+nominatim",
            startSource = "saved",
            endSource = "nominatim"
        )
        assertEquals("s=Chitilappilly(saved) e=Punkunnam(nominatim)", resolved.formatDiagnosticsDetail())
    }
}
