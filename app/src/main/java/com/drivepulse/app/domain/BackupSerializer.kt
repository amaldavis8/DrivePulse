package com.drivepulse.app.domain

import android.content.Context
import android.net.Uri
import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.data.local.Journey
import com.drivepulse.app.data.local.SavedPlace
import java.util.Locale

data class DrivePulseBackup(
    val schemaVersion: Int = BackupSerializer.SCHEMA_VERSION,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val journeys: List<Journey> = emptyList(),
    val trips: List<DriveSession> = emptyList(),
    val events: List<DriveEvent> = emptyList(),
    val savedPlaces: List<SavedPlace> = emptyList()
)

data class RestoreResult(
    val tripsAdded: Int,
    val tripsSkipped: Int,
    val journeysAdded: Int,
    val eventsAdded: Int,
    val savedPlacesAdded: Int = 0
)

/**
 * Result of deduplicating a backup against existing local records before inserting into Room.
 * Old backup IDs are preserved in [newJourneys] and [newTrips] so the repository can remap
 * Room's newly auto-generated primary keys when inserting linked trips and events.
 */
data class RestorePlan(
    val newJourneys: List<Journey>,
    val reusedJourneyIdMap: Map<Long, Long>,
    val newTrips: List<DriveSession>,
    val skippedTripCount: Int,
    val eventsByBackupSessionId: Map<Long, List<DriveEvent>>,
    val newSavedPlaces: List<SavedPlace> = emptyList()
)

object BackupSerializer {

    const val SCHEMA_VERSION = 1

    fun tripDedupKey(trip: DriveSession): String = "${trip.startTimeMillis}_${trip.endTimeMillis}"

    fun journeyDedupKey(journey: Journey): String =
        "${journey.name.trim().lowercase(Locale.ROOT)}_${journey.createdAtMillis}"

    private fun isDuplicateSavedPlace(candidate: SavedPlace, existing: List<SavedPlace>): Boolean {
        val candidateName = candidate.name.trim()
        return existing.any { other ->
            other.name.trim().equals(candidateName, ignoreCase = true) &&
                RouteIntelligence.haversineMeters(
                    candidate.latitude,
                    candidate.longitude,
                    other.latitude,
                    other.longitude
                ) <= maxOf(candidate.radiusMeters, other.radiusMeters).toDouble()
        }
    }

    fun planRestore(
        backup: DrivePulseBackup,
        existingJourneys: List<Journey>,
        existingTrips: List<DriveSession>,
        existingSavedPlaces: List<SavedPlace> = emptyList()
    ): RestorePlan {
        val existingJourneyIdsByKey = existingJourneys.associateBy { journeyDedupKey(it) }
            .mapValues { it.value.id }

        val reusedJourneyIdMap = mutableMapOf<Long, Long>()
        val newJourneys = mutableListOf<Journey>()
        val seenBackupJourneyKeys = mutableSetOf<String>()

        for (journey in backup.journeys) {
            val key = journeyDedupKey(journey)
            val existingId = existingJourneyIdsByKey[key]
            if (existingId != null) {
                reusedJourneyIdMap[journey.id] = existingId
            } else if (seenBackupJourneyKeys.add(key)) {
                newJourneys += journey
            }
        }

        val existingTripKeys = existingTrips.mapTo(mutableSetOf()) { tripDedupKey(it) }
        val newTrips = mutableListOf<DriveSession>()
        val acceptedBackupSessionIds = mutableSetOf<Long>()
        var skippedTripCount = 0

        for (trip in backup.trips) {
            val key = tripDedupKey(trip)
            if (existingTripKeys.add(key)) {
                newTrips += trip
                acceptedBackupSessionIds += trip.id
            } else {
                skippedTripCount++
            }
        }

        val eventsByBackupSessionId = backup.events
            .filter { it.sessionId in acceptedBackupSessionIds }
            .groupBy { it.sessionId }

        val knownSavedPlaces = existingSavedPlaces.toMutableList()
        val newSavedPlaces = mutableListOf<SavedPlace>()
        for (place in backup.savedPlaces) {
            if (place.name.isBlank()) continue
            if (!isDuplicateSavedPlace(place, knownSavedPlaces)) {
                newSavedPlaces += place
                knownSavedPlaces += place
            }
        }

        return RestorePlan(
            newJourneys = newJourneys,
            reusedJourneyIdMap = reusedJourneyIdMap,
            newTrips = newTrips,
            skippedTripCount = skippedTripCount,
            eventsByBackupSessionId = eventsByBackupSessionId,
            newSavedPlaces = newSavedPlaces
        )
    }

    fun toJson(backup: DrivePulseBackup): String {
        val sb = StringBuilder(4096)
        sb.append("{\n")
        sb.append("  \"schemaVersion\": ").append(backup.schemaVersion).append(",\n")
        sb.append("  \"exportedAtMillis\": ").append(backup.exportedAtMillis).append(",\n")

        sb.append("  \"journeys\": [")
        backup.journeys.forEachIndexed { idx, journey ->
            if (idx > 0) sb.append(',')
            sb.append("\n    {")
            sb.append("\"id\": ").append(journey.id).append(", ")
            sb.append("\"name\": ").append(jsonString(journey.name)).append(", ")
            sb.append("\"createdAtMillis\": ").append(journey.createdAtMillis)
            sb.append('}')
        }
        if (backup.journeys.isNotEmpty()) sb.append("\n  ")
        sb.append("],\n")

        sb.append("  \"trips\": [")
        backup.trips.forEachIndexed { idx, trip ->
            if (idx > 0) sb.append(',')
            sb.append("\n    {")
            sb.append("\"id\": ").append(trip.id).append(", ")
            sb.append("\"startTimeMillis\": ").append(trip.startTimeMillis).append(", ")
            sb.append("\"endTimeMillis\": ").append(trip.endTimeMillis).append(", ")
            sb.append("\"durationMinutes\": ").append(trip.durationMinutes).append(", ")
            sb.append("\"distanceKm\": ").append(trip.distanceKm).append(", ")
            sb.append("\"topSpeedKmh\": ").append(trip.topSpeedKmh).append(", ")
            sb.append("\"avgSpeedKmh\": ").append(trip.avgSpeedKmh).append(", ")
            sb.append("\"harshBrakeCount\": ").append(trip.harshBrakeCount).append(", ")
            sb.append("\"rapidAccelerationCount\": ").append(trip.rapidAccelerationCount).append(", ")
            sb.append("\"screenDistractionCount\": ").append(trip.screenDistractionCount).append(", ")
            sb.append("\"safetyScore\": ").append(trip.safetyScore).append(", ")
            sb.append("\"tripName\": ").append(jsonString(trip.tripName)).append(", ")
            sb.append("\"movingSeconds\": ").append(trip.movingSeconds).append(", ")
            sb.append("\"stoppedSeconds\": ").append(trip.stoppedSeconds).append(", ")
            sb.append("\"journeyId\": ").append(trip.journeyId?.toString() ?: "null").append(", ")
            sb.append("\"startLat\": ").append(trip.startLat?.toString() ?: "null").append(", ")
            sb.append("\"startLng\": ").append(trip.startLng?.toString() ?: "null").append(", ")
            sb.append("\"endLat\": ").append(trip.endLat?.toString() ?: "null").append(", ")
            sb.append("\"endLng\": ").append(trip.endLng?.toString() ?: "null").append(", ")
            sb.append("\"note\": ").append(jsonString(trip.note)).append(", ")
            sb.append("\"stopCount\": ").append(trip.stopCount).append(", ")
            sb.append("\"longestStopSeconds\": ").append(trip.longestStopSeconds)
            sb.append('}')
        }
        if (backup.trips.isNotEmpty()) sb.append("\n  ")
        sb.append("],\n")

        sb.append("  \"events\": [")
        backup.events.forEachIndexed { idx, event ->
            if (idx > 0) sb.append(',')
            sb.append("\n    {")
            sb.append("\"id\": ").append(event.id).append(", ")
            sb.append("\"sessionId\": ").append(event.sessionId).append(", ")
            sb.append("\"timestampMillis\": ").append(event.timestampMillis).append(", ")
            sb.append("\"eventType\": ").append(jsonString(event.eventType)).append(", ")
            sb.append("\"speedBeforeKmh\": ").append(event.speedBeforeKmh).append(", ")
            sb.append("\"speedAfterKmh\": ").append(event.speedAfterKmh).append(", ")
            sb.append("\"deltaMps2\": ").append(event.deltaMps2).append(", ")
            sb.append("\"latitude\": ").append(event.latitude?.toString() ?: "null").append(", ")
            sb.append("\"longitude\": ").append(event.longitude?.toString() ?: "null")
            sb.append('}')
        }
        if (backup.events.isNotEmpty()) sb.append("\n  ")
        sb.append("],\n")

        sb.append("  \"savedPlaces\": [")
        backup.savedPlaces.forEachIndexed { idx, place ->
            if (idx > 0) sb.append(',')
            sb.append("\n    {")
            sb.append("\"id\": ").append(place.id).append(", ")
            sb.append("\"name\": ").append(jsonString(place.name)).append(", ")
            sb.append("\"latitude\": ").append(place.latitude).append(", ")
            sb.append("\"longitude\": ").append(place.longitude).append(", ")
            sb.append("\"radiusMeters\": ").append(place.radiusMeters)
            sb.append('}')
        }
        if (backup.savedPlaces.isNotEmpty()) sb.append("\n  ")
        sb.append("]\n")
        sb.append("}\n")
        return sb.toString()
    }

    @Suppress("UNCHECKED_CAST")
    fun fromJson(json: String): DrivePulseBackup? {
        if (json.isBlank()) return null
        val root = runCatching { MiniJsonParser(json).parse() as? Map<String, Any?> }.getOrNull()
            ?: return null

        if (!root.containsKey("trips") &&
            !root.containsKey("journeys") &&
            !root.containsKey("events") &&
            !root.containsKey("savedPlaces")
        ) {
            return null
        }

        val schemaVersion = root["schemaVersion"].asInt(SCHEMA_VERSION)
        val exportedAtMillis = root["exportedAtMillis"].asLong(System.currentTimeMillis())

        val journeys = (root["journeys"] as? List<*>).orEmpty().mapNotNull { item ->
            val obj = item as? Map<String, Any?> ?: return@mapNotNull null
            val name = obj["name"] as? String ?: return@mapNotNull null
            Journey(
                id = obj["id"].asLong(0L),
                name = name,
                createdAtMillis = obj["createdAtMillis"].asLong(System.currentTimeMillis())
            )
        }

        val trips = (root["trips"] as? List<*>).orEmpty().mapNotNull { item ->
            val obj = item as? Map<String, Any?> ?: return@mapNotNull null
            val startMs = obj["startTimeMillis"].asNullableLong() ?: return@mapNotNull null
            val endMs = obj["endTimeMillis"].asNullableLong() ?: startMs
            DriveSession(
                id = obj["id"].asLong(0L),
                startTimeMillis = startMs,
                endTimeMillis = endMs,
                durationMinutes = obj["durationMinutes"].asInt(1),
                distanceKm = obj["distanceKm"].asFloat(0f),
                topSpeedKmh = obj["topSpeedKmh"].asFloat(0f),
                avgSpeedKmh = obj["avgSpeedKmh"].asFloat(0f),
                harshBrakeCount = obj["harshBrakeCount"].asInt(0),
                rapidAccelerationCount = obj["rapidAccelerationCount"].asInt(0),
                screenDistractionCount = obj["screenDistractionCount"].asInt(0),
                safetyScore = obj["safetyScore"].asInt(100).coerceIn(0, 100),
                tripName = obj["tripName"] as? String ?: "",
                movingSeconds = obj["movingSeconds"].asInt(0),
                stoppedSeconds = obj["stoppedSeconds"].asInt(0),
                journeyId = obj["journeyId"].asNullableLong(),
                startLat = obj["startLat"].asNullableDouble(),
                startLng = obj["startLng"].asNullableDouble(),
                endLat = obj["endLat"].asNullableDouble(),
                endLng = obj["endLng"].asNullableDouble(),
                note = obj["note"] as? String ?: "",
                stopCount = obj["stopCount"].asInt(0),
                longestStopSeconds = obj["longestStopSeconds"].asInt(0)
            )
        }

        val events = (root["events"] as? List<*>).orEmpty().mapNotNull { item ->
            val obj = item as? Map<String, Any?> ?: return@mapNotNull null
            val sessionId = obj["sessionId"].asNullableLong() ?: return@mapNotNull null
            val timestampMs = obj["timestampMillis"].asNullableLong() ?: return@mapNotNull null
            val eventType = obj["eventType"] as? String ?: return@mapNotNull null
            DriveEvent(
                id = obj["id"].asLong(0L),
                sessionId = sessionId,
                timestampMillis = timestampMs,
                eventType = eventType,
                speedBeforeKmh = obj["speedBeforeKmh"].asFloat(0f),
                speedAfterKmh = obj["speedAfterKmh"].asFloat(0f),
                deltaMps2 = obj["deltaMps2"].asFloat(0f),
                latitude = obj["latitude"].asNullableDouble(),
                longitude = obj["longitude"].asNullableDouble()
            )
        }

        val savedPlaces = (root["savedPlaces"] as? List<*>).orEmpty().mapNotNull { item ->
            val obj = item as? Map<String, Any?> ?: return@mapNotNull null
            val name = (obj["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val lat = obj["latitude"].asNullableDouble() ?: return@mapNotNull null
            val lng = obj["longitude"].asNullableDouble() ?: return@mapNotNull null
            SavedPlace(
                id = obj["id"].asLong(0L),
                name = name,
                latitude = lat,
                longitude = lng,
                radiusMeters = obj["radiusMeters"].asFloat(300f)
            )
        }

        return DrivePulseBackup(
            schemaVersion = schemaVersion,
            exportedAtMillis = exportedAtMillis,
            journeys = journeys,
            trips = trips,
            events = events,
            savedPlaces = savedPlaces
        )
    }

    fun writeBackupToUri(context: Context, uri: Uri, backup: DrivePulseBackup): Boolean {
        return runCatching {
            val content = toJson(backup)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun readBackupFromUri(context: Context, uri: Uri): DrivePulseBackup? {
        return runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() } ?: return null
            fromJson(text)
        }.getOrNull()
    }

    private fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (c in value) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c.code < 0x20) {
                    sb.append(String.format(Locale.US, "\\u%04x", c.code))
                } else {
                    sb.append(c)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun Any?.asLong(default: Long): Long = when (this) {
        is Number -> this.toLong()
        is String -> this.toLongOrNull() ?: default
        else -> default
    }

    private fun Any?.asNullableLong(): Long? = when (this) {
        null -> null
        is Number -> this.toLong()
        is String -> this.toLongOrNull()
        else -> null
    }

    private fun Any?.asInt(default: Int): Int = when (this) {
        is Number -> this.toInt()
        is String -> this.toIntOrNull() ?: default
        else -> default
    }

    private fun Any?.asFloat(default: Float): Float = when (this) {
        is Number -> this.toFloat()
        is String -> this.toFloatOrNull() ?: default
        else -> default
    }

    private fun Any?.asNullableDouble(): Double? = when (this) {
        null -> null
        is Number -> this.toDouble()
        is String -> this.toDoubleOrNull()
        else -> null
    }

    /**
     * Minimal RFC 8259 recursive-descent JSON parser with zero Android/external dependencies
     * so full backup round-trip tests execute identically on JVM and Android devices.
     */
    private class MiniJsonParser(private val src: String) {
        private var pos = 0

        fun parse(): Any? {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            if (pos != src.length) {
                throw IllegalArgumentException("Unexpected trailing JSON content at index $pos")
            }
            return value
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val c = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected character '$c' at index $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at index $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                list += parseValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at index $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun parseLiteral(literal: String, value: Any?): Any? {
            if (!src.startsWith(literal, pos)) {
                throw IllegalArgumentException("Expected '$literal' at index $pos")
            }
            pos += literal.length
            return value
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek() == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloating = false
            if (peek() == '.') {
                isFloating = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (peek() == 'e' || peek() == 'E') {
                isFloating = true
                pos++
                if (peek() == '+' || peek() == '-') pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloating) {
                token.toDouble()
            } else {
                token.toLongOrNull() ?: token.toDouble()
            }
        }

        private fun skipWhitespace() {
            while (pos < src.length && (src[pos] == ' ' || src[pos] == '\n' || src[pos] == '\r' || src[pos] == '\t')) {
                pos++
            }
        }

        private fun expect(ch: Char) {
            if (pos >= src.length || src[pos] != ch) {
                throw IllegalArgumentException("Expected '$ch' at index $pos")
            }
            pos++
        }

        private fun peek(): Char? = if (pos < src.length) src[pos] else null
    }
}
