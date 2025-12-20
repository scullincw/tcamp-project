package com.scullincw.tcalendar.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scullincw.tcalendar.common.TimeUtils
import com.scullincw.tcalendar.data.EventRepository
import com.scullincw.tcalendar.domain.CreateEventParams
import com.scullincw.tcalendar.domain.CreateEventUseCase
import com.scullincw.tcalendar.domain.UpdateEventParams
import com.scullincw.tcalendar.domain.UpdateEventUseCase
import com.scullincw.tcalendar.domain.UseCaseResult
import com.scullincw.tcalendar.reminder.ReminderScheduler
import com.scullincw.tcalendar.common.DebugNdjson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class EventEditUiState(
    val eventId: Long? = null,
    val title: String = "",
    val allDay: Boolean = false,
    val date: LocalDate = LocalDate.now(),
    val startTime: LocalTime = LocalTime.now().withSecond(0).withNano(0),
    val endTime: LocalTime = LocalTime.now().plusHours(1).withSecond(0).withNano(0),
    val location: String = "",
    val notes: String = "",
    val reminderOffsets: Set<Int> = setOf(-10),
    val errorMessage: String? = null
)

class EventEditViewModel(
    eventId: Long?,
    private val repository: EventRepository,
    private val createEventUseCase: CreateEventUseCase,
    private val updateEventUseCase: UpdateEventUseCase,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    private val _uiState = MutableStateFlow(EventEditUiState(eventId = eventId))
    val uiState: StateFlow<EventEditUiState> = _uiState

    init {
        if (eventId != null) {
            viewModelScope.launch {
                val e = repository.getEventById(eventId) ?: return@launch
                val zone = ZoneId.systemDefault()
                val start = Instant.ofEpochMilli(e.startAt).atZone(zone)
                val end = Instant.ofEpochMilli(e.endAt).atZone(zone)
                val offsets = repository.listRemindersByEventId(eventId).map { it.offsetMinutes }.toSet()

                _uiState.update {
                    it.copy(
                        title = e.title,
                        allDay = e.allDay,
                        date = start.toLocalDate(),
                        startTime = start.toLocalTime().withSecond(0).withNano(0),
                        endTime = end.toLocalTime().withSecond(0).withNano(0),
                        location = e.location.orEmpty(),
                        notes = e.notes.orEmpty(),
                        reminderOffsets = if (offsets.isEmpty()) setOf(-10) else offsets,
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun updateTitle(v: String) = _uiState.update { it.copy(title = v, errorMessage = null) }
    fun updateAllDay(v: Boolean) = _uiState.update { it.copy(allDay = v, errorMessage = null) }
    fun updateDate(v: LocalDate) = _uiState.update { it.copy(date = v, errorMessage = null) }
    fun updateStartTime(v: LocalTime) = _uiState.update { it.copy(startTime = v, errorMessage = null) }
    fun updateEndTime(v: LocalTime) = _uiState.update { it.copy(endTime = v, errorMessage = null) }
    fun updateLocation(v: String) = _uiState.update { it.copy(location = v, errorMessage = null) }
    fun updateNotes(v: String) = _uiState.update { it.copy(notes = v, errorMessage = null) }

    fun toggleReminderOffset(offset: Int) {
        _uiState.update {
            val next = it.reminderOffsets.toMutableSet()
            if (next.contains(offset)) next.remove(offset) else next.add(offset)
            it.copy(reminderOffsets = next, errorMessage = null)
        }
    }

    fun save(onDone: () -> Unit) {
        viewModelScope.launch {
            val s = _uiState.value
            val zone = ZoneId.systemDefault()
            val startAt = if (s.allDay) {
                TimeUtils.startOfDayMillis(s.date)
            } else {
                s.date.atTime(s.startTime).atZone(zone).toInstant().toEpochMilli()
            }
            val endAt = if (s.allDay) {
                TimeUtils.nextDayStartMillis(s.date)
            } else {
                // 支持“跨天日程”：若结束时间 <= 开始时间，默认认为结束在次日
                val endDate = if (!s.endTime.isAfter(s.startTime)) s.date.plusDays(1) else s.date
                endDate.atTime(s.endTime).atZone(zone).toInstant().toEpochMilli()
            }

            val offsets = s.reminderOffsets.toList()
            // #region agent log
            DebugNdjson.log(
                runId = "run1",
                hypothesisId = "H3",
                location = "EventEditViewModel.kt:save",
                message = "before_usecase",
                data = mapOf(
                    "eventId" to (s.eventId ?: -1L),
                    "allDay" to s.allDay,
                    "startAt" to startAt,
                    "endAt" to endAt,
                    "offsets" to offsets
                )
            )
            // #endregion

            if (s.eventId == null) {
                when (val r = createEventUseCase(
                    CreateEventParams(
                        title = s.title,
                        startAt = startAt,
                        endAt = endAt,
                        allDay = s.allDay,
                        location = s.location,
                        notes = s.notes,
                        reminderOffsets = offsets
                    )
                )) {
                    is UseCaseResult.Error -> _uiState.update { it.copy(errorMessage = r.message) }
                    is UseCaseResult.Success -> {
                        // #region agent log
                        DebugNdjson.log(
                            runId = "run1",
                            hypothesisId = "H3",
                            location = "EventEditViewModel.kt:save",
                            message = "usecase_success_create",
                            data = mapOf("eventId" to r.value.eventId, "remindersCount" to r.value.reminders.size)
                        )
                        // #endregion
                        r.value.reminders.forEach { reminderScheduler.schedule(it) }
                        onDone()
                    }
                }
            } else {
                when (val r = updateEventUseCase(
                    UpdateEventParams(
                        id = s.eventId,
                        title = s.title,
                        startAt = startAt,
                        endAt = endAt,
                        allDay = s.allDay,
                        location = s.location,
                        notes = s.notes,
                        reminderOffsets = offsets
                    )
                )) {
                    is UseCaseResult.Error -> _uiState.update { it.copy(errorMessage = r.message) }
                    is UseCaseResult.Success -> {
                        // #region agent log
                        DebugNdjson.log(
                            runId = "run1",
                            hypothesisId = "H3",
                            location = "EventEditViewModel.kt:save",
                            message = "usecase_success_update",
                            data = mapOf(
                                "oldReminders" to r.value.oldReminders.size,
                                "newReminders" to r.value.newReminders.size
                            )
                        )
                        // #endregion
                        // 先取消旧提醒，再注册新提醒
                        r.value.oldReminders.forEach { reminderScheduler.cancel(it) }
                        r.value.newReminders.forEach { reminderScheduler.schedule(it) }
                        onDone()
                    }
                }
            }
        }
    }
}


