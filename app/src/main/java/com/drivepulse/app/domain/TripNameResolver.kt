package com.drivepulse.app.domain

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedTripName(
    val tripName: String,
    val startPlace: String?,
    val endPlace: String?,
    val source: String = "none"
)

object TripNameResolver {

    const val NOMINATIM_USER_AGENT = "DrivePulse-Android/1.6.4"
    private const val NOMINATIM_TIMEOUT_MS = 3_500
    private const val NOMINATIM_RATE_LIMIT_DELAY_MS = 1_100L
    private const val SAME_POINT_REUSE_METERS = 300.0

    private val NOMINATIM_PRIORITY_KEYS = listOf(
        "neighbourhood",
        "suburb",
        "hamlet",
        "village",
        "town",
        "city",
        "county",
        "state"
    )

    private data class GeocodeLookup(
        val place: String?,
        val source: String,
        val error: String? = null
    )

    suspend fun resolveTripName(
        context: Context,
        startLat: Double?,
        startLng: Double?,
        endLat: Double?,
        endLng: Double?,
        startTimeMillis: Long
    ): String = resolveTripNameWithPlaces(
        context = context,
        startLat = startLat,
        startLng = startLng,
        endLat = endLat,
        endLng = endLng,
        startTimeMillis = startTimeMillis
    ).tripName

    suspend fun resolveTripNameWithPlaces(
        context: Context,
        startLat: Double?,
        startLng: Double?,
        endLat: Double?,
        endLng: Double?,
        startTimeMillis: Long
    ): ResolvedTripName {
        val hasStart = startLat != null && startLng != null
        val hasEnd = endLat != null && endLng != null
        if (!hasStart && !hasEnd) {
            return ResolvedTripName(
                tripName = formatTripName(null, null, startTimeMillis),
                startPlace = null,
                endPlace = null,
                source = "none"
            )
        }

        val startLookup = if (hasStart) {
            resolvePoint(context, startLat!!, startLng!!, skipNominatim = false)
        } else {
            null
        }

        val endLookup = if (hasEnd) {
            val isSamePoint = hasStart &&
                RouteIntelligence.haversineMeters(startLat!!, startLng!!, endLat!!, endLng!!) <= SAME_POINT_REUSE_METERS
            if (isSamePoint && startLookup != null) {
                startLookup
            } else {
                val startOfflineHost = startLookup?.error == "UnknownHostException"
                if (hasStart && !startOfflineHost) {
                    // Respect Nominatim's 1 req/sec usage policy (runs after trip is already saved).
                    delay(NOMINATIM_RATE_LIMIT_DELAY_MS)
                }
                resolvePoint(context, endLat!!, endLng!!, skipNominatim = startOfflineHost)
            }
        } else {
            null
        }

        val sourceSummary = buildSourceSummary(startLookup, endLookup)
        return ResolvedTripName(
            tripName = formatTripName(startLookup?.place, endLookup?.place, startTimeMillis),
            startPlace = startLookup?.place,
            endPlace = endLookup?.place,
            source = sourceSummary
        )
    }

    private suspend fun resolvePoint(
        context: Context,
        lat: Double,
        lng: Double,
        skipNominatim: Boolean
    ): GeocodeLookup {
        val nominatimLookup = if (!skipNominatim) {
            fetchNominatimPlace(lat, lng)
        } else {
            GeocodeLookup(place = null, source = "nominatim", error = "offline_skipped")
        }

        if (nominatimLookup.place != null) {
            return nominatimLookup
        }

        val fallbackPlace = reverseGeocodeAndroidFallback(context, lat, lng)
        return GeocodeLookup(
            place = fallbackPlace,
            source = "geocoder_fallback",
            error = nominatimLookup.error
        )
    }

    private fun buildSourceSummary(start: GeocodeLookup?, end: GeocodeLookup?): String {
        val lookups = listOfNotNull(start, end)
        if (lookups.isEmpty()) return "none"
        val sources = lookups.map { it.source }.distinct()
        val firstErr = lookups.firstNotNullOfOrNull { it.error }
        val base = sources.joinToString("+")
        return if (firstErr != null) "$base(err=$firstErr)" else base
    }

    /**
     * Parses OpenStreetMap Nominatim JSON (`format=jsonv2&addressdetails=1`) using `org.json.JSONObject`.
     * Never reads `road` so bogus street/highway names do not pollute trip titles.
     */
    fun parseNominatimPlaceName(json: String): String? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val address = root.optJSONObject("address") ?: return null
        for (key in NOMINATIM_PRIORITY_KEYS) {
            val value = address.optString(key, "").trim()
            if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                return value
            }
        }
        return null
    }

    /**
     * Android built-in Geocoder fallback priority: strictly `locality ?: subAdminArea ?: adminArea`.
     * Intentionally skips `subLocality` to avoid road names or district spelling variants.
     */
    fun selectAndroidFallbackPlace(
        locality: String?,
        subAdminArea: String?,
        adminArea: String?
    ): String? =
        locality?.trim()?.takeIf { it.isNotEmpty() }
            ?: subAdminArea?.trim()?.takeIf { it.isNotEmpty() }
            ?: adminArea?.trim()?.takeIf { it.isNotEmpty() }

    private suspend fun fetchNominatimPlace(lat: Double, lng: Double): GeocodeLookup =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val urlStr = String.format(
                    Locale.US,
                    "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&addressdetails=1&accept-language=en",
                    lat,
                    lng
                )
                connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = NOMINATIM_TIMEOUT_MS
                    readTimeout = NOMINATIM_TIMEOUT_MS
                    setRequestProperty("User-Agent", NOMINATIM_USER_AGENT)
                    setRequestProperty("Accept", "application/json")
                }

                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    return@withContext GeocodeLookup(null, "nominatim", "http_$code")
                }

                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val place = parseNominatimPlaceName(body)
                if (place != null) {
                    GeocodeLookup(place, "nominatim")
                } else {
                    GeocodeLookup(null, "nominatim", "empty_place")
                }
            } catch (t: Throwable) {
                GeocodeLookup(null, "nominatim", t::class.java.simpleName)
            } finally {
                connection?.disconnect()
            }
        }

    fun formatTripName(
        startPlace: String?,
        endPlace: String?,
        startTimeMillis: Long
    ): String {
        val cleanStart = startPlace?.trim()?.takeIf { it.isNotEmpty() }
        val cleanEnd = endPlace?.trim()?.takeIf { it.isNotEmpty() }

        return when {
            cleanStart != null && cleanEnd != null && !cleanStart.equals(cleanEnd, ignoreCase = true) ->
                "$cleanStart → $cleanEnd"
            cleanEnd != null ->
                "Drive around $cleanEnd"
            cleanStart != null ->
                "Drive around $cleanStart"
            else -> timeOfDayLabel(startTimeMillis)
        }
    }

    private val LEGACY_TIMESTAMP_TITLE_REGEX =
        Regex("""^Drive\s*[•·\-]\s*\d{1,2}:\d{2}\s*(?i:[ap]m)$""")

    fun timeOfDayLabel(
        startTimeMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): String {
        val cal = java.util.Calendar.getInstance(timeZone).apply { timeInMillis = startTimeMillis }
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Morning Drive"
            in 12..16 -> "Afternoon Drive"
            in 17..20 -> "Evening Drive"
            else -> "Night Drive"
        }
    }

    fun displayTitle(
        rawTitle: String,
        startTimeMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): String {
        val trimmed = rawTitle.trim()
        return if (trimmed.isEmpty() || LEGACY_TIMESTAMP_TITLE_REGEX.matches(trimmed)) {
            timeOfDayLabel(startTimeMillis, timeZone)
        } else {
            trimmed
        }
    }

    /** Formats a trip top-bar subtitle as e.g. "Wed, Dec 23 • 5:18 pm – 5:46 pm". */
    fun formatTripTimeRangeSubtitle(
        startTimeMillis: Long,
        endTimeMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val dateFmt = java.text.SimpleDateFormat("EEE, MMM d", locale).apply { this.timeZone = timeZone }
        val timeFmt = java.text.SimpleDateFormat("h:mm a", locale).apply { this.timeZone = timeZone }
        val dateStr = dateFmt.format(java.util.Date(startTimeMillis))
        val startStr = timeFmt.format(java.util.Date(startTimeMillis)).lowercase(locale)
        if (endTimeMillis <= startTimeMillis) {
            return "$dateStr • $startStr"
        }
        val endStr = timeFmt.format(java.util.Date(endTimeMillis)).lowercase(locale)
        return "$dateStr • $startStr – $endStr"
    }

    fun isDistrictVariant(candidate: String, district: String): Boolean {
        val a = candidate.trim().lowercase(Locale.ROOT)
        val b = district.trim().lowercase(Locale.ROOT)
        if (a == b) return true
        return a.replace("h", "") == b.replace("h", "")
    }

    /**
     * Chooses the most accurate neighborhood/town name from Android Geocoder fields without
     * letting a district-level spelling variant (e.g., "Trissur" vs "Thrissur") overwrite a
     * specific town like "Chitilappilly".
     */
    fun selectBestPlaceName(
        locality: String?,
        subLocality: String?,
        subAdminArea: String?,
        adminArea: String?
    ): String? {
        val cleanLocality = locality?.trim()?.takeIf { it.isNotEmpty() }
        val cleanSubLocality = subLocality?.trim()?.takeIf { it.isNotEmpty() }
        val cleanSubAdmin = subAdminArea?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAdmin = adminArea?.trim()?.takeIf { it.isNotEmpty() }

        if (cleanLocality != null &&
            (cleanSubAdmin == null || !isDistrictVariant(cleanLocality, cleanSubAdmin))
        ) {
            return cleanLocality
        }

        if (cleanSubLocality != null &&
            (cleanSubAdmin == null || !isDistrictVariant(cleanSubLocality, cleanSubAdmin)) &&
            (cleanLocality == null || !isDistrictVariant(cleanSubLocality, cleanLocality))
        ) {
            return cleanSubLocality
        }

        return cleanLocality ?: cleanSubLocality ?: cleanSubAdmin ?: cleanAdmin
    }

    private suspend fun reverseGeocodeAndroidFallback(
        context: Context,
        lat: Double,
        lng: Double
    ): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        val geocoder = Geocoder(context, Locale.getDefault())

        withTimeoutOrNull(4_000L) {
            val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine<Address?> { cont ->
                    runCatching {
                        geocoder.getFromLocation(lat, lng, 1) { addresses ->
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                runCatching { geocoder.getFromLocation(lat, lng, 1)?.firstOrNull() }.getOrNull()
            }

            address?.let { addr ->
                selectAndroidFallbackPlace(
                    locality = addr.locality,
                    subAdminArea = addr.subAdminArea,
                    adminArea = addr.adminArea
                )
            }
        }
    }
}
