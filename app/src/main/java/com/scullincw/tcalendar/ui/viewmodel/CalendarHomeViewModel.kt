@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.scullincw.tcalendar.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scullincw.tcalendar.common.TimeUtils
import com.scullincw.tcalendar.domain.ObserveEventsInRangeUseCase
import com.scullincw.tcalendar.ui.model.EventUiModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

enum class CalendarViewMode { Month, Week, Day }

data class CalendarHomeUiState(
    val viewMode: CalendarViewMode = CalendarViewMode.Month,
    val month: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val monthGridStart: LocalDate = LocalDate.now(),
    val monthGridDays: List<LocalDate> = emptyList(),
    val eventsForMonthGrid: List<EventUiModel> = emptyList(),
    val eventsForSelectedDate: List<EventUiModel> = emptyList()
)

class CalendarHomeViewModel(
    observeEventsInRangeUseCase: ObserveEventsInRangeUseCase
) : ViewModel() {

    private val month = kotlinx.coroutines.flow.MutableStateFlow(YearMonth.now())
    private val selectedDate = kotlinx.coroutines.flow.MutableStateFlow(LocalDate.now())
    private val viewMode = kotlinx.coroutines.flow.MutableStateFlow(CalendarViewMode.Month)

    private val monthRangeFlow = month.map { ym ->
        val firstOfMonth = ym.atDay(1)
        val gridStart = firstOfMonth.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        // 6 rows * 7 days
        val gridDays = (0 until 42).map { gridStart.plusDays(it.toLong()) }
        val rangeStart = TimeUtils.startOfDayMillis(gridStart)
        val rangeEnd = TimeUtils.nextDayStartMillis(gridDays.last())
        Triple(gridStart, gridDays, rangeStart to rangeEnd)
    }

    private val eventsForMonthFlow = monthRangeFlow
        .map { it.third }
        .flatMapLatest { (start, end) ->
            observeEventsInRangeUseCase(start, end)
        }
        .map { list ->
            list.map {
                EventUiModel(
                    id = it.id,
                    title = it.title,
                    startAt = it.startAt,
                    endAt = it.endAt,
                    allDay = it.allDay,
                    location = it.location,
                    sourceType = it.sourceType
                )
            }
        }

    val uiState: StateFlow<CalendarHomeUiState> = combine(
        viewMode,
        month,
        selectedDate,
        monthRangeFlow,
        eventsForMonthFlow
    ) { mode, ym, sel, monthInfo, eventsForMonth ->
        val (gridStart, gridDays, _) = monthInfo
        val eventsForSelected = eventsForMonth
            .filter { e ->
                val dayStart = TimeUtils.startOfDayMillis(sel)
                val dayEnd = TimeUtils.nextDayStartMillis(sel)
                e.endAt > dayStart && e.startAt < dayEnd
            }
            // 全天事件置顶（节假日为全天事件），其余按开始时间
            .sortedWith(compareByDescending<EventUiModel> { it.allDay }.thenBy { it.startAt })
        CalendarHomeUiState(
            viewMode = mode,
            month = ym,
            selectedDate = sel,
            monthGridStart = gridStart,
            monthGridDays = gridDays,
            eventsForMonthGrid = eventsForMonth,
            eventsForSelectedDate = eventsForSelected
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarHomeUiState())

    fun setViewMode(mode: CalendarViewMode) {
        viewMode.value = mode
    }

    fun setSelectedDate(date: LocalDate) {
        selectedDate.value = date
        month.value = YearMonth.from(date)
    }

    fun prevMonth() {
        month.value = month.value.minusMonths(1)
    }

    fun nextMonth() {
        month.value = month.value.plusMonths(1)
    }

    fun prevWeek() {
        setSelectedDate(selectedDate.value.minusDays(7))
    }

    fun nextWeek() {
        setSelectedDate(selectedDate.value.plusDays(7))
    }

    fun goToToday() {
        setSelectedDate(LocalDate.now())
    }
}


