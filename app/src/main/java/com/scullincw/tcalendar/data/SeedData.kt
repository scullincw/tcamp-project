package com.scullincw.tcalendar.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object SeedData {
    private const val PREFS = "tcalendar_prefs"
    private const val KEY_SEEDED = "seeded_sample_events_v1"

    suspend fun seedIfNeeded(context: Context, repository: EventRepository) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_SEEDED, false)) return

        withContext(Dispatchers.IO) {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now()

            fun at(date: LocalDate, time: LocalTime): Long =
                date.atTime(time).atZone(zone).toInstant().toEpochMilli()

            fun dayStart(date: LocalDate): Long =
                date.atStartOfDay(zone).toInstant().toEpochMilli()

            fun nextDayStart(date: LocalDate): Long =
                date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

            val now = System.currentTimeMillis()

            // 1) 当天：产品评审
            val e1 = EventEntity(
                title = "产品评审（示例）",
                startAt = at(today, LocalTime.of(10, 0)),
                endAt = at(today, LocalTime.of(11, 0)),
                allDay = false,
                location = "会议室 A",
                notes = "准备 PRD & Demo",
                createdAt = now,
                updatedAt = now
            )

            // 2) 当天：健身
            val e2 = EventEntity(
                title = "健身（示例）",
                startAt = at(today, LocalTime.of(19, 30)),
                endAt = at(today, LocalTime.of(20, 30)),
                allDay = false,
                location = "健身房",
                notes = "有氧 + 拉伸",
                createdAt = now,
                updatedAt = now
            )

            // 3) 明天：全天事件
            val tomorrow = today.plusDays(1)
            val e3 = EventEntity(
                title = "请假/休息（全天示例）",
                startAt = dayStart(tomorrow),
                endAt = nextDayStart(tomorrow),
                allDay = true,
                location = null,
                notes = "全天事件示例",
                createdAt = now,
                updatedAt = now
            )

            // 4) 跨天事件：夜间维护
            val e4 = EventEntity(
                title = "夜间维护（跨天示例）",
                startAt = at(tomorrow, LocalTime.of(23, 30)),
                endAt = at(tomorrow.plusDays(1), LocalTime.of(0, 30)),
                allDay = false,
                location = "线上",
                notes = "跨天事件展示/保存示例",
                createdAt = now,
                updatedAt = now
            )

            // 不创建提醒，避免首次启动就弹通知；只用于 UI 展示示例
            val ids = listOf(e1, e2, e3, e4).map { repository.insertEvent(it) }
            ids.forEach { repository.replaceReminders(it, emptyList()) }

            prefs.edit().putBoolean(KEY_SEEDED, true).apply()
        }
    }
}


