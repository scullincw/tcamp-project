package com.scullincw.tcalendar.reminder

import android.app.AlarmManager
import android.content.Context
import android.os.Build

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
            reminderId = reminder.id,
            triggerAt = reminder.triggerAt
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true

        // Android 12+：如果没有精确闹钟授权，直接降级，避免 SecurityException 闪退
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canExact) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pi)
            } catch (t: Throwable) {
                // last resort: non-exact, non-while-idle
                alarmManager.set(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pi)
            }
            return
        }

        try {
            // MVP：以准时为优先；Android 12+ 精确闹钟限制需兼容/引导
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminder.triggerAt,
                pi
            )
        } catch (se: SecurityException) {
            // 兜底：降级为非精确闹钟，保证不闪退
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pi)
            } catch (t: Throwable) {
                alarmManager.set(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pi)
            }
        }
    }

    override fun cancel(reminder: com.scullincw.tcalendar.data.ReminderEntity) {
        val pi = ReminderIntents.pendingBroadcast(
            context = context,
            requestCode = reminder.requestCode,
            eventId = reminder.eventId,
            reminderId = reminder.id,
            triggerAt = reminder.triggerAt
        )
        alarmManager.cancel(pi)
    }
}


