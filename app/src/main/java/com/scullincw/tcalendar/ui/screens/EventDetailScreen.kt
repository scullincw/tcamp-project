@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.scullincw.tcalendar.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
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
                title = { Text("") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.Close, contentDescription = "关闭")
                    }
                },
                actions = {
                    if (state.canEdit) {
                        IconButton(onClick = { onEdit(eventId) }) {
                            Icon(Icons.Default.Edit, contentDescription = "编辑")
                        }
                    }
                    if (state.canDelete) {
                        IconButton(onClick = { showConfirm.value = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "删除")
                        }
                    }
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
            Text(
                text = state.title.ifBlank { "（未找到）" },
                style = MaterialTheme.typography.headlineSmall
            )

            Spacer(Modifier.height(16.dp))

            DetailRow(
                icon = { Icon(Icons.Default.AccessTime, contentDescription = null) },
                title = state.timeText.ifBlank { "—" }
            )

            if (!state.location.isNullOrBlank()) {
                DetailRow(
                    icon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    title = state.location ?: ""
                )
            }

            if (!state.isHoliday && state.reminderEnabled) {
                DetailRow(
                    icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                    title = "提醒：已开启"
                )
            }

            if (!state.notes.isNullOrBlank()) {
                DetailRow(
                    icon = { Icon(Icons.Default.Description, contentDescription = null) },
                    title = state.notes ?: ""
                )
            }
        }
    }

    if (showConfirm.value) {
        AlertDialog(
            onDismissRequest = { showConfirm.value = false },
            title = { Text("确认删除？") },
            text = { Text("删除后不可恢复，且会取消对应提醒。") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm.value = false
                    vm.delete(
                        eventId = eventId,
                        onDone = onBack,
                        onError = { /* MVP：先忽略弹错 */ }
                    )
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm.value = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun DetailRow(
    icon: @Composable () -> Unit,
    title: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            icon()
        }
        Spacer(Modifier.width(12.dp))
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
    }
}


