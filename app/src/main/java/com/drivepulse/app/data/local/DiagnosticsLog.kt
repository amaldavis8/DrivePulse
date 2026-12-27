package com.drivepulse.app.data.local

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure, unit-testable ring buffer for offline diagnostic event lines.
 * Keeps the most recent [maxEntries] entries, newest last (chronological).
 */
class DiagnosticsBuffer(private val maxEntries: Int = MAX_ENTRIES) {

    fun append(existing: List<String>, line: String): List<String> {
        val clean = line.replace('\n', ' ').trim()
        if (clean.isEmpty()) return existing
        val updated = existing + clean
        return if (updated.size > maxEntries) {
            updated.subList(updated.size - maxEntries, updated.size)
        } else {
            updated
        }
    }

    fun formatLine(timestampMillis: Long, tag: String, detail: String, locale: Locale = Locale.US): String {
        val fmt = SimpleDateFormat("MMM d HH:mm:ss", locale)
        val stamp = fmt.format(Date(timestampMillis))
        val cleanDetail = detail.replace('\n', ' ').trim()
        return if (cleanDetail.isEmpty()) {
            "$stamp [$tag]"
        } else {
            "$stamp [$tag] $cleanDetail"
        }
    }

    fun serialize(entries: List<String>): String = entries.joinToString("\n")

    fun deserialize(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        return if (lines.size > maxEntries) lines.takeLast(maxEntries) else lines
    }

    fun formatForDisplay(entries: List<String>): String =
        if (entries.isEmpty()) "" else entries.asReversed().joinToString("\n")

    companion object {
        const val MAX_ENTRIES = 60
    }
}

/**
 * Lightweight 100% offline diagnostics log stored in local SharedPreferences.
 * Helps troubleshoot Bluetooth / Android Auto triggers and trip persistence directly on-device.
 */
object DiagnosticsLog {
    private const val PREFS_NAME = "drivepulse_diagnostics"
    private const val KEY_ENTRIES = "entries"

    private val lock = Any()
    private val buffer = DiagnosticsBuffer()

    fun record(context: Context, tag: String, detail: String = "") {
        val line = buffer.formatLine(System.currentTimeMillis(), tag, detail)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(lock) {
            val current = buffer.deserialize(prefs.getString(KEY_ENTRIES, null))
            val updated = buffer.append(current, line)
            prefs.edit().putString(KEY_ENTRIES, buffer.serialize(updated)).apply()
        }
    }

    fun getEntries(context: Context): List<String> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(lock) {
            return buffer.deserialize(prefs.getString(KEY_ENTRIES, null))
        }
    }

    /** Newest entries first so the latest drive events appear immediately at the top. */
    fun getDisplayText(context: Context): String = buffer.formatForDisplay(getEntries(context))

    fun clear(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(lock) {
            prefs.edit().remove(KEY_ENTRIES).apply()
        }
    }
}
