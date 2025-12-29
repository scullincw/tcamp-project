@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.scullincw.tcalendar.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
    initialDate: java.time.LocalDate?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val app = LocalContext.current.applicationContext as TCalendarApp
    val vm: EventEditViewModel = viewModel(
        factory = AppViewModelFactory(app) { a ->
            EventEditViewModel(
                eventId = eventId,
                initialDate = initialDate,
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
    val showReminderSheet = remember { mutableStateOf(false) }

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
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            TextField(
                value = s.title,
                onValueChange = { vm.updateTitle(it) },
                placeholder = { Text("输入标题…") },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                    disabledContainerColor = androidx.compose.ui.graphics.Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            Surface(
                tonalElevation = 1.dp,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("全天", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.weight(1f))
                        Switch(checked = s.allDay, onCheckedChange = { vm.updateAllDay(it) })
                    }

                    Spacer(Modifier.height(8.dp))

                    EditRow(
                        icon = { Icon(Icons.Default.AccessTime, contentDescription = null) },
                        title = "日期",
                        value = s.date.format(dateFmt),
                        onClick = {
                            android.app.DatePickerDialog(
                                ctx,
                                { _, y, m, d -> vm.updateDate(java.time.LocalDate.of(y, m + 1, d)) },
                                s.date.year,
                                s.date.monthValue - 1,
                                s.date.dayOfMonth
                            ).show()
                        }
                    )

                    if (!s.allDay) {
                        Spacer(Modifier.height(6.dp))
                        EditRow(
                            icon = { Box(modifier = Modifier.size(24.dp)) },
                            title = "开始",
                            value = s.startTime.format(timeFmt),
                            onClick = {
                                android.app.TimePickerDialog(
                                    ctx,
                                    { _, hh, mm -> vm.updateStartTime(java.time.LocalTime.of(hh, mm)) },
                                    s.startTime.hour,
                                    s.startTime.minute,
                                    true
                                ).show()
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                        EditRow(
                            icon = { Box(modifier = Modifier.size(24.dp)) },
                            title = "结束",
                            value = buildString {
                                append(s.endTime.format(timeFmt))
                                if (!s.endTime.isAfter(s.startTime)) append("（+1天）")
                            },
                            onClick = {
                                android.app.TimePickerDialog(
                                    ctx,
                                    { _, hh, mm -> vm.updateEndTime(java.time.LocalTime.of(hh, mm)) },
                                    s.endTime.hour,
                                    s.endTime.minute,
                                    true
                                ).show()
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Surface(
                tonalElevation = 1.dp,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    EditInputRow(
                        icon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                        placeholder = "添加地点…",
                        value = s.location,
                        onValueChange = { vm.updateLocation(it) }
                    )
                    Spacer(Modifier.height(10.dp))
                    EditInputRow(
                        icon = { Icon(Icons.Default.Description, contentDescription = null) },
                        placeholder = "添加备注…",
                        value = s.notes,
                        onValueChange = { vm.updateNotes(it) },
                        singleLine = false
                    )
                    Spacer(Modifier.height(10.dp))

                    EditRow(
                        icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                        title = "提醒",
                        value = if (s.reminderOffsets.isEmpty()) "不提醒" else s.reminderOffsets.joinToString { off ->
                            if (off == 0) "准点" else "${-off}分钟"
                        },
                        onClick = { showReminderSheet.value = true }
                    )
                }
            }

            if (s.errorMessage != null) {
                Spacer(Modifier.height(8.dp))
                Text(text = s.errorMessage, color = androidx.compose.ui.graphics.Color.Red)
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showReminderSheet.value) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showReminderSheet.value = false },
            sheetState = sheetState
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("选择提醒（可多选）", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                listOf(-30, -10, 0).forEach { off ->
                    val selected = s.reminderOffsets.contains(off)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.toggleReminderOffset(off) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = selected, onCheckedChange = { vm.toggleReminderOffset(off) })
                        Spacer(Modifier.width(10.dp))
                        Text(if (off == 0) "准点" else "${-off}分钟前")
                    }
                }

                Spacer(Modifier.height(12.dp))
                Button(onClick = { showReminderSheet.value = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("完成")
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun EditRow(
    icon: @Composable () -> Unit,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(12.dp))
        Text(title, modifier = Modifier.width(56.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun EditInputRow(
    icon: @Composable () -> Unit,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = true
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(12.dp))
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder) },
            singleLine = singleLine,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                disabledContainerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}


