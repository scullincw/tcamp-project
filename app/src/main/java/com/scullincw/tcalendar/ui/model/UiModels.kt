package com.scullincw.tcalendar.ui.model

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class EventUiModel(
    val id: Long,
    val title: String,
    val startAt: Long,
    val endAt: Long,
    val allDay: Boolean,
    val location: String?,
    val sourceType: Int
) {
    fun timeText(): String {
        if (allDay) return "全天"
        val zone = ZoneId.systemDefault()
        val fmt = DateTimeFormatter.ofPattern("HH:mm")
        val s = Instant.ofEpochMilli(startAt).atZone(zone).toLocalTime().format(fmt)
        val e = Instant.ofEpochMilli(endAt).atZone(zone).toLocalTime().format(fmt)
        return "$s-$e"
    }
}


