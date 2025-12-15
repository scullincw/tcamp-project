@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.scullincw.tcalendar.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.scullincw.tcalendar.TCalendarApp
import com.scullincw.tcalendar.domain.DeleteEventUseCase
import com.scullincw.tcalendar.domain.GetEventDetailUseCase
import com.scullincw.tcalendar.ui.viewmodel.AppViewModelFactory
import com.scullincw.tcalendar.ui.viewmodel.EventDetailViewModel

@Composable
fun EventDetailScreen(
    eventId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val app = LocalContext.current.applicationContext as TCalendarApp
    val vm: EventDetailViewModel = viewModel(
        factory = AppViewModelFactory(app) { a ->
            EventDetailViewModel(
                eventId = eventId,
                getEventDetailUseCase = GetEventDetailUseCase(a.eventRepository),
                deleteEventUseCase = DeleteEventUseCase(a.eventRepository),
                reminderScheduler = a.reminderScheduler
            )
        }
    )
    val state = vm.uiState.collectAsState().value
    val showConfirm = remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("日程详情") }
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
            Text(state.title.ifBlank { "（未找到）" }, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Text(state.timeText, style = MaterialTheme.typography.bodyMedium)
            if (!state.location.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("地点：${state.location}", style = MaterialTheme.typography.bodyMedium)
            }
            if (!state.notes.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("备注：${state.notes}", style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(16.dp))

            Button(onClick = { onEdit(eventId) }, enabled = state.canDelete) {
                Text("编辑")
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { showConfirm.value = true }, enabled = state.canDelete) {
                Text("删除")
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = onBack) {
                Text("返回")
            }
        }
    }

    if (showConfirm.value) {
        AlertDialog(
            onDismissRequest = { showConfirm.value = false },
            title = { Text("确认删除？") },
            text = { Text("删除后不可恢复，且会取消对应提醒。") },
            confirmButton = {
                Button(onClick = {
                    showConfirm.value = false
                    vm.delete(
                        eventId = eventId,
                        onDone = onBack,
                        onError = { /* MVP：先忽略弹错 */ }
                    )
                }) { Text("删除") }
            },
            dismissButton = {
                Button(onClick = { showConfirm.value = false }) { Text("取消") }
            }
        )
    }
}


