package com.scullincw.tcalendar.ics

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class IcsParser(
    private val systemZone: ZoneId = ZoneId.systemDefault()
) {

    fun parse(text: String): IcsCalendar {
        val lines = IcsText.unfold(text)
        val events = ArrayList<IcsEvent>()

        var inVEvent = false
        var uid: String? = null
        var dtStart: IcsDateTime? = null
        var dtEnd: IcsDateTime? = null
        var summary: String? = null
        var description: String? = null
        var location: String? = null
        var dtStampMillis: Long? = null

        fun flushEventIfPossible() {
            val u = uid
            val s = summary
            val start = dtStart
            if (u != null && s != null && start != null) {
                events.add(
                    IcsEvent(
                        uid = u,
                        dtStart = start,
                        dtEnd = dtEnd,
                        summary = s,
                        description = description,
                        location = location,
                        dtStampMillis = dtStampMillis
                    )
                )
            }
            uid = null
            dtStart = null
            dtEnd = null
            summary = null
            description = null
            location = null
            dtStampMillis = null
        }

        for (rawLine in lines) {
            val line = rawLine.trimEnd()
            if (line.equals("BEGIN:VEVENT", ignoreCase = true)) {
                inVEvent = true
                continue
            }
            if (line.equals("END:VEVENT", ignoreCase = true)) {
                if (inVEvent) flushEventIfPossible()
                inVEvent = false
                continue
            }
            if (!inVEvent) continue

            val (name, params, value) = parseContentLine(line) ?: continue
            when (name) {
                "UID" -> uid = value.trim()
                "SUMMARY" -> summary = IcsText.unescapeText(value)
                "DESCRIPTION" -> description = IcsText.unescapeText(value)
                "LOCATION" -> location = IcsText.unescapeText(value)
                "DTSTART" -> dtStart = parseDateTime(value, params)
                "DTEND" -> dtEnd = parseDateTime(value, params)
                "DTSTAMP" -> dtStampMillis = parseInstantMillis(value, params)
            }
        }

        return IcsCalendar(events = events)
    }

    private data class ParsedLine(
        val name: String,
        val params: Map<String, String>,
        val value: String
    )

    private fun parseContentLine(line: String): ParsedLine? {
        val colonIdx = line.indexOf(':')
        if (colonIdx <= 0) return null
        val left = line.substring(0, colonIdx)
        val value = line.substring(colonIdx + 1)

        val parts = left.split(';')
        val name = parts.firstOrNull()?.trim()?.uppercase() ?: return null
        val params = LinkedHashMap<String, String>()
        for (i in 1 until parts.size) {
            val p = parts[i]
            val eq = p.indexOf('=')
            if (eq > 0) {
                val k = p.substring(0, eq).trim().uppercase()
                val v = p.substring(eq + 1).trim()
                params[k] = v
            }
        }
        return ParsedLine(name = name, params = params, value = value)
    }

    private fun parseDateTime(valueRaw: String, params: Map<String, String>): IcsDateTime {
        val value = valueRaw.trim()
        val valueType = params["VALUE"]?.uppercase()
        if (valueType == "DATE" || (value.length == 8 && !value.contains('T'))) {
            return IcsDateTime.Date(yyyymmdd = value)
        }
        val isUtc = value.endsWith("Z")
        val tzid = params["TZID"]
        return IcsDateTime.DateTime(
            yyyymmddThhmmss = if (isUtc) value.dropLast(1) else value,
            isUtc = isUtc,
            tzid = tzid
        )
    }

    private fun parseInstantMillis(valueRaw: String, params: Map<String, String>): Long? {
        return try {
            val dt = parseDateTime(valueRaw, params)
            toEpochMillis(dt, isEndForAllDay = false)
        } catch (_: Throwable) {
            null
        }
    }

    fun toEpochMillis(dt: IcsDateTime, isEndForAllDay: Boolean): Long {
        return when (dt) {
            is IcsDateTime.Date -> {
                val date = LocalDate.parse(dt.yyyymmdd, DateTimeFormatter.BASIC_ISO_DATE)
                val local = if (isEndForAllDay) date.atStartOfDay() else date.atStartOfDay()
                local.atZone(systemZone).toInstant().toEpochMilli()
            }
            is IcsDateTime.DateTime -> {
                val zone = dt.tzid?.let {
                    try {
                        ZoneId.of(it)
                    } catch (_: Throwable) {
                        systemZone
                    }
                } ?: systemZone
                val ldt = parseLocalDateTime(dt.yyyymmddThhmmss)
                if (dt.isUtc) {
                    Instant.from(
                        ldt.atZone(ZoneId.of("UTC"))
                    ).toEpochMilli()
                } else {
                    ldt.atZone(zone).toInstant().toEpochMilli()
                }
            }
        }
    }

    private fun parseLocalDateTime(basic: String): LocalDateTime {
        // Support both YYYYMMDDTHHMMSS and YYYYMMDDTHHMM
        return when (basic.length) {
            15 -> LocalDateTime.parse(basic, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
            13 -> LocalDateTime.parse(basic, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmm"))
            else -> LocalDateTime.parse(basic, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
        }
    }
}


