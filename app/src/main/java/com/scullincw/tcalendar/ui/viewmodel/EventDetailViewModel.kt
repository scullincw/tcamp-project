package com.scullincw.tcalendar.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scullincw.tcalendar.domain.DeleteEventUseCase
import com.scullincw.tcalendar.domain.GetEventDetailUseCase
import com.scullincw.tcalendar.domain.UseCaseResult
import com.scullincw.tcalendar.reminder.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class EventDetailUiState(
    val title: String = "",
    val timeText: String = "",
    val location: String? = null,
    val notes: String? = null,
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
                val dtFmt = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
                val start = Instant.ofEpochMilli(e.event.startAt).atZone(zone).format(dtFmt)
                val end = Instant.ofEpochMilli(e.event.endAt).atZone(zone).format(dtFmt)
                EventDetailUiState(
                    title = e.event.title,
                    timeText = if (e.event.allDay) "全天" else "开始：$start\n结束：$end",
                    location = e.event.location,
                    notes = e.event.notes,
                    canDelete = true
                )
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


