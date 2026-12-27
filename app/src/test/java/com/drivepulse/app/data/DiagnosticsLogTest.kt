package com.drivepulse.app.data

import com.drivepulse.app.data.local.DiagnosticsBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class DiagnosticsLogTest {

    @Test
    fun ringBufferCapsAtMaxEntriesAndKeepsNewest() {
        val buffer = DiagnosticsBuffer(maxEntries = 5)
        var entries = emptyList<String>()
        for (i in 1..8) {
            entries = buffer.append(entries, "entry-$i")
        }

        assertEquals(5, entries.size)
        assertEquals(listOf("entry-4", "entry-5", "entry-6", "entry-7", "entry-8"), entries)

        val serialized = buffer.serialize(entries)
        assertEquals(entries, buffer.deserialize(serialized))

        // Display puts newest first
        val display = buffer.formatForDisplay(entries)
        assertTrue(display.startsWith("entry-8\nentry-7"))
    }

    @Test
    fun formatsDiagnosticLineWithoutNewlines() {
        val buffer = DiagnosticsBuffer()
        val line = buffer.formatLine(1_765_000_000_000L, "SAVED_TRIP", "id=5\n12.4 km", Locale.US)
        assertTrue(line.contains("[SAVED_TRIP]"))
        assertTrue(line.contains("id=5 12.4 km"))
        assertTrue(!line.contains("\n"))
    }

    @Test
    fun emptyOrLongSerializedInputIsHandledSafely() {
        val buffer = DiagnosticsBuffer(maxEntries = 3)
        assertEquals(emptyList<String>(), buffer.deserialize(null))
        assertEquals(emptyList<String>(), buffer.deserialize("   \n  "))
        assertEquals("", buffer.formatForDisplay(emptyList()))
        assertEquals(listOf("c", "d", "e"), buffer.deserialize("a\nb\nc\nd\ne"))
    }
}
