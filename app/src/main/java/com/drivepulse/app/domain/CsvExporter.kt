package com.drivepulse.app.domain

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.drivepulse.app.data.local.DriveSession
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExporter {

    private const val HEADER =
        "id,trip_name,start_time,end_time,duration_min,moving_min,stopped_min," +
            "distance_km,avg_speed_kmh,top_speed_kmh,harsh_brakes,rapid_accels,screen_unlocks,safety_score"

    fun buildCsvContent(trips: List<DriveSession>): String {
        val isoFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.appendLine(HEADER)

        for (trip in trips) {
            val movingMin = trip.movingSeconds / 60
            val stoppedMin = trip.stoppedSeconds / 60
            val row = listOf(
                trip.id.toString(),
                escapeCsv(trip.tripName.ifBlank { "Drive" }),
                escapeCsv(isoFormat.format(Date(trip.startTimeMillis))),
                escapeCsv(isoFormat.format(Date(trip.endTimeMillis))),
                trip.durationMinutes.toString(),
                movingMin.toString(),
                stoppedMin.toString(),
                String.format(Locale.US, "%.1f", trip.distanceKm),
                String.format(Locale.US, "%.1f", trip.avgSpeedKmh),
                String.format(Locale.US, "%.1f", trip.topSpeedKmh),
                trip.harshBrakeCount.toString(),
                trip.rapidAccelerationCount.toString(),
                trip.screenDistractionCount.toString(),
                trip.safetyScore.toString()
            ).joinToString(",")
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun parseCsvContent(csvText: String): List<DriveSession> {
        val isoFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val lines = csvText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size <= 1) return emptyList()

        val imported = mutableListOf<DriveSession>()
        for (line in lines.drop(1)) {
            val cols = parseCsvRow(line)
            if (cols.size < 14) continue
            val startMs = runCatching { isoFormat.parse(cols[2])?.time }.getOrNull() ?: continue
            val endMs = runCatching { isoFormat.parse(cols[3])?.time }.getOrNull() ?: startMs
            imported += DriveSession(
                id = 0L,
                tripName = cols[1],
                startTimeMillis = startMs,
                endTimeMillis = endMs,
                durationMinutes = cols[4].toIntOrNull() ?: 1,
                movingSeconds = (cols[5].toIntOrNull() ?: 0) * 60,
                stoppedSeconds = (cols[6].toIntOrNull() ?: 0) * 60,
                distanceKm = cols[7].toFloatOrNull() ?: 0f,
                avgSpeedKmh = cols[8].toFloatOrNull() ?: 0f,
                topSpeedKmh = cols[9].toFloatOrNull() ?: 0f,
                harshBrakeCount = cols[10].toIntOrNull() ?: 0,
                rapidAccelerationCount = cols[11].toIntOrNull() ?: 0,
                screenDistractionCount = cols[12].toIntOrNull() ?: 0,
                safetyScore = cols[13].toIntOrNull()?.coerceIn(0, 100) ?: 100
            )
        }
        return imported
    }

    fun readCsvFromUri(context: Context, uri: Uri): List<DriveSession> {
        return runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return emptyList()
            parseCsvContent(text)
        }.getOrDefault(emptyList())
    }

    fun defaultExportFileName(): String {
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "DrivePulse_Trips_$dateStamp.csv"
    }

    fun writeCsvToUri(context: Context, uri: Uri, trips: List<DriveSession>): Boolean {
        return runCatching {
            val content = buildCsvContent(trips)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun exportAndShare(context: Context, trips: List<DriveSession>): Boolean {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val csvFile = File(exportDir, defaultExportFileName())
            csvFile.writeText(buildCsvContent(trips), Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                csvFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, "DrivePulse Trip History")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Export DrivePulse CSV"))
            true
        }.getOrDefault(false)
    }

    private fun parseCsvRow(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == ',' && !inQuotes -> {
                    result += current.toString()
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        result += current.toString()
        return result
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuotes) {
            val escaped = value.replace("\"", "\"\"")
            "\"$escaped\""
        } else {
            value
        }
    }
}
