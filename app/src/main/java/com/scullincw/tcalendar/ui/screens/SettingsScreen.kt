@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.scullincw.tcalendar.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.scullincw.tcalendar.TCalendarApp
import com.scullincw.tcalendar.domain.ExportIcsUseCase
import com.scullincw.tcalendar.domain.ImportIcsUseCase
import com.scullincw.tcalendar.domain.UseCaseResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = context.applicationContext as TCalendarApp
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val pendingExportText = remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch(Dispatchers.IO) {
                try {
                    val text = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: ""
                    val result = ImportIcsUseCase(app.eventRepository)(text)
                    withContext(Dispatchers.Main) {
                        when (result) {
                            is UseCaseResult.Success -> {
                                val s = result.value
                                snackbarHostState.showSnackbar("导入完成：新增 ${s.inserted}，更新 ${s.updated}，跳过 ${s.skipped}")
                            }
                            is UseCaseResult.Error -> {
                                snackbarHostState.showSnackbar(result.message)
                            }
                        }
                    }
                } catch (t: Throwable) {
                    withContext(Dispatchers.Main) {
                        snackbarHostState.showSnackbar(t.message ?: "导入失败")
                    }
                }
            }
        }
    )

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/calendar"),
        onResult = { uri: Uri? ->
            val text = pendingExportText.value
            pendingExportText.value = null
            if (uri == null || text == null) return@rememberLauncherForActivityResult

            scope.launch(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)
                        ?.bufferedWriter(Charsets.UTF_8)
                        ?.use { it.write(text) }
                    withContext(Dispatchers.Main) {
                        snackbarHostState.showSnackbar("已导出 ICS")
                    }
                } catch (t: Throwable) {
                    withContext(Dispatchers.Main) {
                        snackbarHostState.showSnackbar(t.message ?: "导出写入失败")
                    }
                }
            }
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "导入/导出",
                style = MaterialTheme.typography.titleMedium
            )

            ListItem(
                headlineContent = { Text("导入 ICS 文件") },
                supportingContent = { Text("选择一个 .ics 文件并导入到本地事件中") },
                leadingContent = { Icon(Icons.Filled.FileUpload, contentDescription = null) },
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Button(onClick = { importLauncher.launch(arrayOf("text/calendar", "application/octet-stream")) }) {
                Text("选择文件导入")
            }

            Button(
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        try {
                            val text = context.assets.open("ics/basic.ics")
                                .bufferedReader(Charsets.UTF_8)
                                .use { it.readText() }
                            val result = ImportIcsUseCase(app.eventRepository)(text)
                            withContext(Dispatchers.Main) {
                                when (result) {
                                    is UseCaseResult.Success -> {
                                        val s = result.value
                                        snackbarHostState.showSnackbar("导入完成：新增 ${s.inserted}，更新 ${s.updated}，跳过 ${s.skipped}")
                                    }
                                    is UseCaseResult.Error -> snackbarHostState.showSnackbar(result.message)
                                }
                            }
                        } catch (t: Throwable) {
                            withContext(Dispatchers.Main) {
                                snackbarHostState.showSnackbar(t.message ?: "导入失败")
                            }
                        }
                    }
                }
            ) {
                Text("导入示例 basic.ics")
            }

            ListItem(
                headlineContent = { Text("导出 ICS") },
                supportingContent = { Text("将当前所有事件导出为 .ics 文件") },
                leadingContent = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Button(
                onClick = {
                    scope.launch {
                        when (val res = ExportIcsUseCase(app.eventRepository)()) {
                            is UseCaseResult.Success -> {
                                pendingExportText.value = res.value
                                val name = "tcalendar_export_" +
                                    LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) +
                                    ".ics"
                                exportLauncher.launch(name)
                            }
                            is UseCaseResult.Error -> snackbarHostState.showSnackbar(res.message)
                        }
                    }
                }
            ) { Text("导出") }
        }
    }
}


