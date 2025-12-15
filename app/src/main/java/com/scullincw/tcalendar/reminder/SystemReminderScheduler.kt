package com.scullincw.tcalendar.reminder

import android.app.AlarmManager
import android.content.Context

class SystemReminderScheduler(
    private val context: Context
) : ReminderScheduler {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(reminder: com.scullincw.tcalendar.data.ReminderEntity) {
        val pi = ReminderIntents.pendingBroadcast(
            context = context,
            requestCode = reminder.requestCode,
            eventId = reminder.eventId,
            reminderId = reminder.id
        )

        // MVP：以准时为优先；Android 12+ 精确闹钟限制在后续做兼容/引导
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            reminder.triggerAt,
            pi
        )
    }

    override fun cancel(reminder: com.scullincw.tcalendar.data.ReminderEntity) {
        val pi = ReminderIntents.pendingBroadcast(
            context = context,
            requestCode = reminder.requestCode,
            eventId = reminder.eventId,
            reminderId = reminder.id
        )
        alarmManager.cancel(pi)
    }
}


