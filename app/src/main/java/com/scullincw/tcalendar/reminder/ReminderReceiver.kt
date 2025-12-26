package com.scullincw.tcalendar.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.scullincw.tcalendar.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getLongExtra(ReminderIntents.EXTRA_EVENT_ID, -1L)
        val requestCode = intent.getIntExtra(ReminderIntents.EXTRA_REQUEST_CODE, 0)
        val triggerAt = intent.getLongExtra(ReminderIntents.EXTRA_TRIGGER_AT, 0L)
        if (eventId <= 0L) return

        // Receiver 里不要做太重的工作；这里只做一次 DB 查询 + 发通知
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getInstance(context)
            val event = db.eventDao().getById(eventId) ?: return@launch

            val title = event.title
            val content = if (event.location.isNullOrBlank()) {
                "日程即将开始"
            } else {
                "地点：${event.location}"
            }

            NotificationHelper.showReminderNotification(
                context = context,
                notificationId = requestCode,
                title = title,
                content = content,
                eventId = eventId
            )
        }
    }
}


