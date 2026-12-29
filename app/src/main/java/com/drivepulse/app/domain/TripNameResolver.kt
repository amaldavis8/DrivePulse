package com.drivepulse.app.domain

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedTripName(
    val tripName: String,
    val startPlace: String?,
    val endPlace: String?
)

object TripNameResolver {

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
        val startPlace = if (startLat != null && startLng != null) {
            reverseGeocodePlace(context, startLat, startLng)
        } else {
            null
        }
        val endPlace = if (endLat != null && endLng != null) {
            reverseGeocodePlace(context, endLat, endLng)
        } else {
            null
        }
        return ResolvedTripName(
            tripName = formatTripName(startPlace, endPlace, startTimeMillis),
            startPlace = startPlace,
            endPlace = endPlace
        )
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

    private suspend fun reverseGeocodePlace(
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
                selectBestPlaceName(
                    locality = addr.locality,
                    subLocality = addr.subLocality,
                    subAdminArea = addr.subAdminArea,
                    adminArea = addr.adminArea
                )
            }
        }
    }
}
