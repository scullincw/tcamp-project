@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.scullincw.tcalendar.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.lifecycle.viewmodel.compose.viewModel
import com.scullincw.tcalendar.TCalendarApp
import com.scullincw.tcalendar.domain.ObserveEventsInRangeUseCase
import com.scullincw.tcalendar.data.EventSourceType
import com.scullincw.tcalendar.ui.model.EventUiModel
import com.scullincw.tcalendar.ui.viewmodel.AppViewModelFactory
import com.scullincw.tcalendar.ui.viewmodel.CalendarHomeViewModel
import com.scullincw.tcalendar.ui.viewmodel.CalendarViewMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun CalendarHomeScreen(
    onOpenEvent: (Long) -> Unit,
    onCreateEvent: (LocalDate) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val app = LocalContext.current.applicationContext as TCalendarApp
    val vm: CalendarHomeViewModel = viewModel(
        factory = AppViewModelFactory(app) { a ->
            CalendarHomeViewModel(
                observeEventsInRangeUseCase = ObserveEventsInRangeUseCase(a.eventRepository)
            )
        }
    )

    val state = vm.uiState.collectAsState().value
    val selectedTab = remember { mutableIntStateOf(0) } // 0月 1周 2日（仅用于 UI 选择）
    val monthTitleFmt = remember { DateTimeFormatter.ofPattern("yyyy年M月") }
    val weekFields = remember { WeekFields.of(java.time.DayOfWeek.MONDAY, 1) }
    val dayTitleFmt = remember { DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("轻历") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingActionButton(onClick = { vm.goToToday() }) { Text("今天") }
                FloatingActionButton(onClick = { onCreateEvent(state.selectedDate) }) { Text("+") }
            }
        },
        floatingActionButtonPosition = androidx.compose.material3.FabPosition.Center,
        modifier = modifier
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                TabRow(selectedTabIndex = selectedTab.intValue) {
                    Tab(
                        selected = selectedTab.intValue == 0,
                        onClick = { selectedTab.intValue = 0; vm.setViewMode(CalendarViewMode.Month) },
                        text = { Text("月") }
                    )
                    Tab(
                        selected = selectedTab.intValue == 1,
                        onClick = { selectedTab.intValue = 1; vm.setViewMode(CalendarViewMode.Week) },
                        text = { Text("周") }
                    )
                    Tab(
                        selected = selectedTab.intValue == 2,
                        onClick = { selectedTab.intValue = 2; vm.setViewMode(CalendarViewMode.Day) },
                        text = { Text("日") }
                    )
                }

                Spacer(Modifier.height(12.dp))

                // 月视图：月网格 + 列表；周/日视图：统一为“顶部条 + 列表”的风格
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    when (state.viewMode) {
                        CalendarViewMode.Month -> {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                AssistChip(
                                    onClick = { vm.prevMonth() },
                                    label = { Text("<") },
                                    colors = AssistChipDefaults.assistChipColors()
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = state.month.atDay(1).format(monthTitleFmt),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.weight(1f))
                                AssistChip(
                                    onClick = { vm.nextMonth() },
                                    label = { Text(">") },
                                    colors = AssistChipDefaults.assistChipColors()
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            MonthGrid(
                                gridDays = state.monthGridDays,
                                selectedDate = state.selectedDate,
                                currentMonth = state.month,
                                events = state.eventsForMonthGrid,
                                onSelectDate = { vm.setSelectedDate(it) }
                            )
                        }

                        CalendarViewMode.Week -> {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                AssistChip(
                                    onClick = { vm.prevWeek() },
                                    label = { Text("<") },
                                    colors = AssistChipDefaults.assistChipColors()
                                )
                                Spacer(Modifier.weight(1f))
                                val ym = YearMonth.from(state.selectedDate)
                                val wom = state.selectedDate.get(weekFields.weekOfMonth())
                                Text(
                                    text = "${ym.year}年${ym.monthValue}月 第${wom}周",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.weight(1f))
                                AssistChip(
                                    onClick = { vm.nextWeek() },
                                    label = { Text(">") },
                                    colors = AssistChipDefaults.assistChipColors()
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            WeekStrip(
                                selectedDate = state.selectedDate,
                                events = state.eventsForMonthGrid,
                                onSelectDate = { vm.setSelectedDate(it) }
                            )
                        }

                        CalendarViewMode.Day -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                Text(
                                    text = state.selectedDate.format(dayTitleFmt),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                Text(
                    text = if (state.viewMode == CalendarViewMode.Day) "日程" else "${state.selectedDate} 的日程",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    if (state.eventsForSelectedDate.isEmpty()) {
                        item {
                            Spacer(Modifier.height(24.dp))
                            Text(
                                text = "暂无日程",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(state.eventsForSelectedDate, key = { it.id }) { e ->
                            EventRow(e, onClick = { onOpenEvent(e.id) })
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }

        }
    }
}

@Composable
private fun MonthGrid(
    gridDays: List<LocalDate>,
    selectedDate: LocalDate,
    currentMonth: YearMonth,
    events: List<EventUiModel>,
    onSelectDate: (LocalDate) -> Unit
) {
    val today = remember { LocalDate.now() }
    val eventsByDay = remember(events, gridDays) {
        val gridStart = gridDays.firstOrNull()
        val gridEnd = gridDays.lastOrNull()?.plusDays(1) // exclusive
        if (gridStart == null || gridEnd == null) return@remember emptyMap()

        val zone = java.time.ZoneId.systemDefault()
        val map = mutableMapOf<LocalDate, MutableList<EventUiModel>>()

        events.forEach { e ->
            val startDate = java.time.Instant.ofEpochMilli(e.startAt).atZone(zone).toLocalDate()
            val endDateExclusive = java.time.Instant.ofEpochMilli(e.endAt).atZone(zone).toLocalDate()
                .let { d ->
                    // 若 endAt 恰好落在当天 00:00，仍应当认为该事件不覆盖该日；用半开区间处理
                    val endTime = java.time.Instant.ofEpochMilli(e.endAt).atZone(zone).toLocalTime()
                    if (endTime == java.time.LocalTime.MIDNIGHT) d else d.plusDays(1)
                }

            var d = maxOf(startDate, gridStart)
            val last = minOf(endDateExclusive, gridEnd)
            while (d.isBefore(last)) {
                map.getOrPut(d) { mutableListOf() }.add(e)
                d = d.plusDays(1)
            }
        }
        map
    }
    val weekTitles = listOf("一", "二", "三", "四", "五", "六", "日")

    Column {
        Row(Modifier.fillMaxWidth()) {
            weekTitles.forEach { w ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(2.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Text(
                        text = w,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        gridDays.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    val isSelected = day == selectedDate
                    val dotsCount = (eventsByDay[day]?.size ?: 0).coerceAtMost(3)
                    val isInCurrentMonth = day.month == currentMonth.month
                    val isToday = day == today

                    val selectedBg = MaterialTheme.colorScheme.primary
                    val selectedFg = MaterialTheme.colorScheme.onPrimary
                    val normalFg =
                        if (isInCurrentMonth) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    val dayTextColor = if (isSelected) selectedFg else normalFg
                    val todayBorderColor = MaterialTheme.colorScheme.primary

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp)
                            .clickable { onSelectDate(day) }
                    ) {
                        // 选中态：只包住“日期数字”的小圆背景（更贴近系统日历）
                        Box(
                            modifier = Modifier
                                .align(androidx.compose.ui.Alignment.TopCenter)
                                .padding(top = 6.dp)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) selectedBg else androidx.compose.ui.graphics.Color.Transparent)
                                .then(
                                    if (!isSelected && isToday) {
                                        Modifier.border(1.5.dp, todayBorderColor, CircleShape)
                                    } else Modifier
                                ),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            Text(
                                text = day.dayOfMonth.toString(),
                                color = dayTextColor,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        // 事件点：底部居中，最多 3 个点
                        if (dotsCount > 0) {
                            val hasHoliday = (eventsByDay[day] ?: emptyList()).any { it.sourceType == EventSourceType.HOLIDAY }
                            Row(
                                modifier = Modifier
                                    .align(androidx.compose.ui.Alignment.BottomCenter)
                                    .padding(bottom = 6.dp),
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
                            ) {
                                repeat(dotsCount) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (hasHoliday) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventRow(event: EventUiModel, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val isHoliday = event.sourceType == EventSourceType.HOLIDAY
    val cardBg =
        if (isHoliday) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        // 左侧时间轴
        Column(modifier = Modifier.width(72.dp)) {
            Text(
                text = event.timeText(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))

        // 右侧卡片内容
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(shape)
                .background(cardBg)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(text = event.title, style = MaterialTheme.typography.bodyLarge)
            if (!event.location.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(text = event.location ?: "", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun WeekStrip(
    selectedDate: LocalDate,
    events: List<EventUiModel>,
    onSelectDate: (LocalDate) -> Unit
) {
    val start = remember(selectedDate) {
        // 周一为一周起始
        selectedDate.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
    }
    val days = remember(start) { (0..6).map { start.plusDays(it.toLong()) } }
    val today = remember { LocalDate.now() }
    val eventsByDay = remember(events, start) {
        val zone = java.time.ZoneId.systemDefault()
        val map = mutableMapOf<LocalDate, MutableList<EventUiModel>>()
        val gridStart = days.first()
        val gridEnd = days.last().plusDays(1) // exclusive

        events.forEach { e ->
            val startDate = java.time.Instant.ofEpochMilli(e.startAt).atZone(zone).toLocalDate()
            val endDateExclusive = java.time.Instant.ofEpochMilli(e.endAt).atZone(zone).toLocalDate()
                .let { d ->
                    val endTime = java.time.Instant.ofEpochMilli(e.endAt).atZone(zone).toLocalTime()
                    if (endTime == java.time.LocalTime.MIDNIGHT) d else d.plusDays(1)
                }

            var d = maxOf(startDate, gridStart)
            val last = minOf(endDateExclusive, gridEnd)
            while (d.isBefore(last)) {
                map.getOrPut(d) { mutableListOf() }.add(e)
                d = d.plusDays(1)
            }
        }
        map
    }
    val weekTitles = listOf("一", "二", "三", "四", "五", "六", "日")

    Row(modifier = Modifier.fillMaxWidth()) {
        days.forEachIndexed { idx, day ->
            val isSelected = day == selectedDate
            val isToday = day == today
            val dotsCount = (eventsByDay[day]?.size ?: 0).coerceAtMost(3)
            val hasHoliday = (eventsByDay[day] ?: emptyList()).any { it.sourceType == EventSourceType.HOLIDAY }

            val selectedBg = MaterialTheme.colorScheme.primary
            val selectedFg = MaterialTheme.colorScheme.onPrimary
            val normalFg = MaterialTheme.colorScheme.onSurface

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelectDate(day) },
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
            ) {
                Text(
                    text = weekTitles[idx],
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) selectedBg else androidx.compose.ui.graphics.Color.Transparent)
                        .then(
                            if (!isSelected && isToday) {
                                Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            } else Modifier
                        ),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Text(
                        text = day.dayOfMonth.toString(),
                        color = if (isSelected) selectedFg else normalFg,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
                    repeat(dotsCount) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (hasHoliday) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
                        )
                    }
                }
            }
            if (idx != days.lastIndex) Spacer(Modifier.width(6.dp))
        }
    }
}


