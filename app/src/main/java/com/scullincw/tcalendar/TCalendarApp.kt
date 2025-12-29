package com.scullincw.tcalendar

import android.app.Application
import com.scullincw.tcalendar.data.AppDatabase
import com.scullincw.tcalendar.data.EventRepository
import com.scullincw.tcalendar.data.EventRepositoryImpl
import com.scullincw.tcalendar.data.EventSourceType
import com.scullincw.tcalendar.data.SeedData
import com.scullincw.tcalendar.domain.ImportIcsUseCase
import com.scullincw.tcalendar.reminder.NotificationHelper
import com.scullincw.tcalendar.reminder.ReminderScheduler
import com.scullincw.tcalendar.reminder.SystemReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TCalendarApp : Application() {

    // MVP：先用简单容器，避免引入 DI（后续可替换为 Hilt）
    lateinit var database: AppDatabase
        private set

    lateinit var eventRepository: EventRepository
        private set

    lateinit var reminderScheduler: ReminderScheduler
        private set

    override fun onCreate() {
        super.onCreate()

        database = AppDatabase.create(this)
        eventRepository = EventRepositoryImpl(database.eventDao(), database.reminderDao())
        reminderScheduler = SystemReminderScheduler(this)
        NotificationHelper.ensureChannel(this)

        // 启动时：自动导入节假日（只导入一次）；并在首次启动插入示例日程
        CoroutineScope(Dispatchers.IO).launch {
            seedChinaHolidaysIfNeeded()
            SeedData.seedIfNeeded(this@TCalendarApp, eventRepository)
        }
    }

    private suspend fun seedChinaHolidaysIfNeeded() {
        val prefs = getSharedPreferences("tcalendar_prefs", MODE_PRIVATE)
        val key = "seeded_china_holidays_2025_2026_v1"
        if (prefs.getBoolean(key, false)) return

        try {
            val icsText = assets.open("ics/china_holidays_2025_2026.ics")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            val res = ImportIcsUseCase(eventRepository)(
                icsText = icsText,
                sourceType = EventSourceType.HOLIDAY
            )
            if (res is com.scullincw.tcalendar.domain.UseCaseResult.Success) {
                prefs.edit().putBoolean(key, true).apply()
            }
        } catch (_: Throwable) {
            // 忽略：下次启动会重试
        }
    }
}


