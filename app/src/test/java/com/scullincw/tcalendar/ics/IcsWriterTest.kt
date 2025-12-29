package com.scullincw.tcalendar.ics

import com.scullincw.tcalendar.data.EventEntity
import org.junit.Assert.assertTrue
import org.junit.Test

class IcsWriterTest {

    @Test
    fun write_has_required_structure_and_crlf() {
        val e = EventEntity(
            id = 1L,
            title = "标题A",
            startAt = 1735606800000L, // 2024-12-31T01:00:00Z-ish (exact value not important)
            endAt = 1735610400000L,
            allDay = false,
            location = "地点",
            notes = "第一行\n第二行",
            createdAt = 0L,
            updatedAt = 0L
        )
        val out = IcsWriter().write(listOf(e))
        assertTrue(out.contains("BEGIN:VCALENDAR\r\n"))
        assertTrue(out.contains("BEGIN:VEVENT\r\n"))
        assertTrue(out.contains("SUMMARY:标题A\r\n"))
        assertTrue(out.contains("END:VEVENT\r\n"))
        assertTrue(out.endsWith("\r\n"))
        // Ensure we didn't accidentally use only LF.
        assertTrue(out.contains("\r\n"))
    }
}


