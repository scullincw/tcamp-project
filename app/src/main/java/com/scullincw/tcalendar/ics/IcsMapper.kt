package com.scullincw.tcalendar.ics

import com.scullincw.tcalendar.data.EventEntity

internal object IcsMapper {

    fun toEventEntity(
        ics: IcsEvent,
        parser: IcsParser,
        nowMillis: Long,
        sourceType: Int,
        subscriptionId: Long? = null
    ): EventEntity {
        val isAllDay = ics.dtStart is IcsDateTime.Date

        val startAt = parser.toEpochMillis(ics.dtStart, isEndForAllDay = false)
        val endAt = when (val end = ics.dtEnd) {
            null -> {
                if (isAllDay) {
                    // default: one-day all-day event
                    startAt + 24L * 60L * 60L * 1000L
                } else {
                    // default: one hour
                    startAt + 60L * 60L * 1000L
                }
            }
            else -> parser.toEpochMillis(end, isEndForAllDay = isAllDay)
        }

        return EventEntity(
            id = 0L,
            title = ics.summary,
            startAt = startAt,
            endAt = endAt,
            allDay = isAllDay,
            location = ics.location,
            notes = ics.description,
            sourceType = sourceType,
            icsUid = ics.uid,
            subscriptionId = subscriptionId,
            createdAt = nowMillis,
            updatedAt = nowMillis
        )
    }
}


