package com.scullincw.tcalendar.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scullincw.tcalendar.domain.DeleteEventUseCase
import com.scullincw.tcalendar.domain.GetEventDetailUseCase
import com.scullincw.tcalendar.domain.UseCaseResult
import com.scullincw.tcalendar.data.EventSourceType
import com.scullincw.tcalendar.reminder.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class EventDetailUiState(
    val title: String = "",
    val timeText: String = "",
    val location: String? = null,
    val notes: String? = null,
    val reminderEnabled: Boolean = false,
    val isHoliday: Boolean = false,
    val canEdit: Boolean = false,
    val canDelete: Boolean = false
)

class EventDetailViewModel(
    eventId: Long,
    getEventDetailUseCase: GetEventDetailUseCase,
    private val deleteEventUseCase: DeleteEventUseCase,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    val uiState: StateFlow<EventDetailUiState> = getEventDetailUseCase(eventId)
        .map { e ->
            if (e == null) {
                EventDetailUiState()
            } else {
                val zone = ZoneId.systemDefault()
                val dateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)
                val weekFmt = DateTimeFormatter.ofPattern("EEEE", Locale.CHINA)
                val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)

                fun dateWithWeek(epochMillis: Long): String {
                    val z = Instant.ofEpochMilli(epochMillis).atZone(zone)
                    val d = z.toLocalDate().format(dateFmt)
                    val w = z.format(weekFmt)
                    return "$d $w"
                }

                fun dateTimeWithWeek(epochMillis: Long): String {
                    val z = Instant.ofEpochMilli(epochMillis).atZone(zone)
                    val d = z.toLocalDate().format(dateFmt)
                    val w = z.format(weekFmt)
                    val t = z.toLocalTime().format(timeFmt)
                    return "$d $w $t"
                }

                val timeText = if (e.event.allDay) {
                    val startZ = Instant.ofEpochMilli(e.event.startAt).atZone(zone)
                    val endZ = Instant.ofEpochMilli(e.event.endAt).atZone(zone)
                    val startDate: LocalDate = startZ.toLocalDate()
                    val endDateExclusive: LocalDate = endZ.toLocalDate()
                    val endTime: LocalTime = endZ.toLocalTime()
                    val endInclusive =
                        if (endTime == LocalTime.MIDNIGHT) endDateExclusive.minusDays(1) else endDateExclusive

                    if (startDate == endInclusive) {
                        "日期：${startDate.format(dateFmt)} ${startZ.format(weekFmt)}\n全天"
                    } else {
                        val endW = endInclusive.atStartOfDay(zone).format(weekFmt)
                        "开始：${startDate.format(dateFmt)} ${startZ.format(weekFmt)}\n结束：${endInclusive.format(dateFmt)} $endW\n全天"
                    }
                } else {
                    val start = dateTimeWithWeek(e.event.startAt)
                    val end = dateTimeWithWeek(e.event.endAt)
                    "开始：$start\n结束：$end"
                }

                val state = EventDetailUiState(
                    title = e.event.title,
                    timeText = timeText,
                    location = e.event.location,
                    notes = e.event.notes,
                    reminderEnabled = e.reminders.isNotEmpty(),
                    isHoliday = e.event.sourceType == EventSourceType.HOLIDAY,
                    canEdit = e.event.sourceType != EventSourceType.HOLIDAY,
                    canDelete = e.event.sourceType != EventSourceType.HOLIDAY
                )
                state
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EventDetailUiState())

    fun delete(eventId: Long, onDone: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            when (val r = deleteEventUseCase(eventId)) {
                is UseCaseResult.Error -> onError(r.message)
                is UseCaseResult.Success -> {
                    r.value.oldReminders.forEach { reminderScheduler.cancel(it) }
                    onDone()
                }
            }
        }
    }
}


