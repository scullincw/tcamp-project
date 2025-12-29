package com.scullincw.tcalendar.ics

data class IcsCalendar(
    val events: List<IcsEvent>
)

data class IcsEvent(
    val uid: String,
    val dtStart: IcsDateTime,
    val dtEnd: IcsDateTime?,
    val summary: String,
    val description: String? = null,
    val location: String? = null,
    val dtStampMillis: Long? = null
)

sealed class IcsDateTime {
    data class Date(val yyyymmdd: String) : IcsDateTime()
    data class DateTime(
        val yyyymmddThhmmss: String,
        val isUtc: Boolean,
        val tzid: String?
    ) : IcsDateTime()
}


