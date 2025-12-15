package com.scullincw.tcalendar.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object TimeUtils {
    private val zoneId: ZoneId get() = ZoneId.systemDefault()

    fun toLocalDate(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()

    fun startOfDayMillis(date: LocalDate): Long =
        date.atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun nextDayStartMillis(date: LocalDate): Long =
        date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

    /**
     * 统一全日事件存储：以 [startOfDay, nextDayStart) 表示一天（半开区间）。
     */
    fun normalizeAllDay(startAt: Long): Pair<Long, Long> {
        val d = toLocalDate(startAt)
        return startOfDayMillis(d) to nextDayStartMillis(d)
    }
}


