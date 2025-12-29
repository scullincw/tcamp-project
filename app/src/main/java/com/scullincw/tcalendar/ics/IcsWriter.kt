package com.scullincw.tcalendar.ics

import com.scullincw.tcalendar.data.EventEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class IcsWriter(
    private val systemZone: ZoneId = ZoneId.systemDefault()
) {
    fun write(events: List<EventEntity>): String {
        val lines = ArrayList<String>(events.size * 10 + 8)
        lines += "BEGIN:VCALENDAR"
        lines += "VERSION:2.0"
        lines += "PRODID:-//TCalendar//CN"
        lines += "CALSCALE:GREGORIAN"

        val nowStamp = formatUtcDateTime(Instant.now().toEpochMilli())

        for (e in events) {
            lines += "BEGIN:VEVENT"
            val uid = e.icsUid ?: "${java.util.UUID.randomUUID()}@tcalendar"
            lines += "UID:$uid"
            lines += "DTSTAMP:$nowStamp"
            if (e.allDay) {
                val startDate = epochToLocalDate(e.startAt)
                val endDateExclusive = epochToLocalDate(e.endAt) // expected to be next day 00:00
                lines += "DTSTART;VALUE=DATE:${formatDate(startDate)}"
                lines += "DTEND;VALUE=DATE:${formatDate(endDateExclusive)}"
            } else {
                lines += "DTSTART:${formatUtcDateTime(e.startAt)}"
                lines += "DTEND:${formatUtcDateTime(e.endAt)}"
            }
            lines += "SUMMARY:${IcsText.escapeText(e.title)}"
            e.location?.takeIf { it.isNotBlank() }?.let {
                lines += "LOCATION:${IcsText.escapeText(it)}"
            }
            e.notes?.takeIf { it.isNotBlank() }?.let {
                lines += "DESCRIPTION:${IcsText.escapeText(it)}"
            }
            lines += "END:VEVENT"
        }

        lines += "END:VCALENDAR"

        val folded = ArrayList<String>(lines.size)
        for (l in lines) {
            folded += IcsText.foldLineIfNeeded(l)
        }
        // RFC 5545 requires CRLF
        return folded.joinToString(separator = "\r\n", postfix = "\r\n")
    }

    private fun epochToLocalDate(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(systemZone).toLocalDate()

    private fun formatDate(date: LocalDate): String =
        date.format(DateTimeFormatter.BASIC_ISO_DATE)

    private fun formatUtcDateTime(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.of("UTC"))
            .format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))
}


