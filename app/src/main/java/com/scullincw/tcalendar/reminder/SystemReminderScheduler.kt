package com.scullincw.tcalendar.reminder

import android.app.AlarmManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.scullincw.tcalendar.common.DebugNdjson
import com.scullincw.tcalendar.common.DebugNdjsonHttp

class SystemReminderScheduler(
    private val context: Context
) : ReminderScheduler {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private val tag = "TCAL_DEBUG"

    override fun schedule(reminder: com.scullincw.tcalendar.data.ReminderEntity) {
        val pi = ReminderIntents.pendingBroadcast(
            context = context,
            requestCode = reminder.requestCode,
            eventId = reminder.eventId,
            reminderId = reminder.id,
            triggerAt = reminder.triggerAt
        )

        // #region agent log
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true
        DebugNdjson.log(
            runId = "run1",
            hypothesisId = "H1",
            location = "SystemReminderScheduler.kt:schedule",
            message = "before_setExactAndAllowWhileIdle",
            data = mapOf(
                "sdkInt" to Build.VERSION.SDK_INT,
                "canScheduleExactAlarms" to canExact,
                "eventId" to reminder.eventId,
                "reminderId" to reminder.id,
                "requestCode" to reminder.requestCode,
                "triggerAt" to reminder.triggerAt
            )
        )
        // #endregion

        // #region agent log
        DebugNdjsonHttp.log(
            runId = "run1",
            hypothesisId = "H1",
            location = "SystemReminderScheduler.kt:schedule",
            message = "before_setExactAndAllowWhileIdle",
            data = mapOf(
                "sdkInt" to Build.VERSION.SDK_INT,
                "canScheduleExactAlarms" to canExact,
                "eventId" to reminder.eventId,
                "reminderId" to reminder.id,
                "requestCode" to reminder.requestCode,
                "triggerAt" to reminder.triggerAt
            )
        )
        // #endregion

        Log.i(tag, "H1 before_schedule sdk=${Build.VERSION.SDK_INT} canExact=$canExact eventId=${reminder.eventId} req=${reminder.requestCode} triggerAt=${reminder.triggerAt}")

        // Android 12+：如果没有精确闹钟授权，直接降级，避免 SecurityException 闪退
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canExact) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pi)
                Log.i(tag, "H1 scheduled_inexact_fallback canExact=false req=${reminder.requestCode}")
            } catch (t: Throwable) {
                Log.e(tag, "H1 inexact_fallback_throwable req=${reminder.requestCode} err=${t.javaClass.simpleName}:${t.message}")
                // last resort: non-exact, non-while-idle
                alarmManager.set(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pi)
                Log.i(tag, "H1 scheduled_plain_set_last_resort req=${reminder.requestCode}")
            }
            // #region agent log
            DebugNdjsonHttp.log(
                runId = "run1",
                hypothesisId = "H1",
                location = "SystemReminderScheduler.kt:schedule",
                message = "scheduled_inexact_fallback_due_to_canExact_false",
                data = mapOf("requestCode" to reminder.requestCode)
            )
            // #endregion
            return
        }

        try {
            // MVP：以准时为优先；Android 12+ 精确闹钟限制需兼容/引导
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminder.triggerAt,
                pi
            )
            Log.i(tag, "H1 scheduled_exact_ok req=${reminder.requestCode}")
            // #region agent log
            DebugNdjson.log(
                runId = "run1",
                hypothesisId = "H1",
                location = "SystemReminderScheduler.kt:schedule",
                message = "after_setExactAndAllowWhileIdle_ok",
                data = mapOf("requestCode" to reminder.requestCode)
            )
            // #endregion

            // #region agent log
            DebugNdjsonHttp.log(
                runId = "run1",
                hypothesisId = "H1",
                location = "SystemReminderScheduler.kt:schedule",
                message = "after_setExactAndAllowWhileIdle_ok",
                data = mapOf("requestCode" to reminder.requestCode)
            )
            // #endregion
        } catch (se: SecurityException) {
            Log.e(tag, "H1 exact_security_exception req=${reminder.requestCode} msg=${se.message}")
            // #region agent log
            DebugNdjson.log(
                runId = "run1",
                hypothesisId = "H1",
                location = "SystemReminderScheduler.kt:schedule",
                message = "setExact_security_exception",
                data = mapOf("error" to (se.message ?: "SecurityException"))
            )
            // #endregion
            // #region agent log
            DebugNdjsonHttp.log(
                runId = "run1",
                hypothesisId = "H1",
                location = "SystemReminderScheduler.kt:schedule",
                message = "setExact_security_exception",
                data = mapOf("error" to (se.message ?: "SecurityException"))
            )
            // #endregion

            // 兜底：降级为非精确闹钟，保证不闪退
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pi)
                Log.i(tag, "H1 scheduled_inexact_after_security_exception req=${reminder.requestCode}")
            } catch (t: Throwable) {
                Log.e(tag, "H1 inexact_after_se_throwable req=${reminder.requestCode} err=${t.javaClass.simpleName}:${t.message}")
                alarmManager.set(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pi)
                Log.i(tag, "H1 scheduled_plain_set_last_resort req=${reminder.requestCode}")
            }
            // #region agent log
            DebugNdjsonHttp.log(
                runId = "run1",
                hypothesisId = "H1",
                location = "SystemReminderScheduler.kt:schedule",
                message = "scheduled_inexact_after_security_exception",
                data = mapOf("requestCode" to reminder.requestCode)
            )
            // #endregion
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
        // #region agent log
        DebugNdjson.log(
            runId = "run1",
            hypothesisId = "H2",
            location = "SystemReminderScheduler.kt:cancel",
            message = "cancel_alarm",
            data = mapOf("requestCode" to reminder.requestCode, "eventId" to reminder.eventId)
        )
        // #endregion
        // #region agent log
        DebugNdjsonHttp.log(
            runId = "run1",
            hypothesisId = "H2",
            location = "SystemReminderScheduler.kt:cancel",
            message = "cancel_alarm",
            data = mapOf("requestCode" to reminder.requestCode, "eventId" to reminder.eventId)
        )
        // #endregion
        Log.i(tag, "H2 cancel_alarm req=${reminder.requestCode} eventId=${reminder.eventId}")
        alarmManager.cancel(pi)
    }
}


