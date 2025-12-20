@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.scullincw.tcalendar.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.scullincw.tcalendar.TCalendarApp
import com.scullincw.tcalendar.domain.CreateEventUseCase
import com.scullincw.tcalendar.domain.UpdateEventUseCase
import com.scullincw.tcalendar.ui.viewmodel.AppViewModelFactory
import com.scullincw.tcalendar.ui.viewmodel.EventEditViewModel
import java.time.format.DateTimeFormatter

@Composable
fun EventEditScreen(
    eventId: Long?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val app = LocalContext.current.applicationContext as TCalendarApp
    val vm: EventEditViewModel = viewModel(
        factory = AppViewModelFactory(app) { a ->
            EventEditViewModel(
                eventId = eventId,
                repository = a.eventRepository,
                createEventUseCase = CreateEventUseCase(a.eventRepository),
                updateEventUseCase = UpdateEventUseCase(a.eventRepository),
                reminderScheduler = a.reminderScheduler
            )
        }
    )
    val s = vm.uiState.collectAsState().value
    val ctx = LocalContext.current
    val dateFmt = remember { DateTimeFormatter.ofPattern("yyyy/MM/dd") }
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (eventId == null) "新建日程" else "编辑日程") },
                navigationIcon = {
                    TextButton(onClick = onDone) { Text("取消") }
                },
                actions = {
                    TextButton(onClick = { vm.save(onDone) }) { Text("保存") }
                }
            )
        },
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = s.title,
                onValueChange = { vm.updateTitle(it) },
                label = { Text("标题") },
                singleLine = true
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("全天")
                Spacer(Modifier.weight(1f))
                Switch(checked = s.allDay, onCheckedChange = { vm.updateAllDay(it) })
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "日期：${s.date.format(dateFmt)}",
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        android.app.DatePickerDialog(
                            ctx,
                            { _, y, m, d ->
                                vm.updateDate(java.time.LocalDate.of(y, m + 1, d))
                            },
                            s.date.year,
                            s.date.monthValue - 1,
                            s.date.dayOfMonth
                        ).show()
                    }
                    .padding(vertical = 8.dp)
            )

            if (!s.allDay) {
                Text(
                    text = "开始：${s.startTime.format(timeFmt)}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            android.app.TimePickerDialog(
                                ctx,
                                { _, hh, mm ->
                                    vm.updateStartTime(java.time.LocalTime.of(hh, mm))
                                },
                                s.startTime.hour,
                                s.startTime.minute,
                                true
                            ).show()
                        }
                        .padding(vertical = 8.dp)
                )

                Text(
                    text = buildString {
                        append("结束：")
                        append(s.endTime.format(timeFmt))
                        if (!s.endTime.isAfter(s.startTime)) append("（+1天）")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            android.app.TimePickerDialog(
                                ctx,
                                { _, hh, mm ->
                                    vm.updateEndTime(java.time.LocalTime.of(hh, mm))
                                },
                                s.endTime.hour,
                                s.endTime.minute,
                                true
                            ).show()
                        }
                        .padding(vertical = 8.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = s.location,
                onValueChange = { vm.updateLocation(it) },
                label = { Text("地点") },
                singleLine = true
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = s.notes,
                onValueChange = { vm.updateNotes(it) },
                label = { Text("备注") }
            )

            Spacer(Modifier.height(12.dp))

            Text("提醒（提前）")
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf(-30, -10, 0).forEach { off ->
                    val label = if (off == 0) "准点" else "${-off}分钟"
                    FilterChip(
                        selected = s.reminderOffsets.contains(off),
                        onClick = { vm.toggleReminderOffset(off) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors()
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }

            if (s.errorMessage != null) {
                Spacer(Modifier.height(8.dp))
                Text(text = s.errorMessage, color = androidx.compose.ui.graphics.Color.Red)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}


