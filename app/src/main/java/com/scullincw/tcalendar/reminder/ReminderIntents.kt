package com.scullincw.tcalendar.reminder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object ReminderIntents {
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REQUEST_CODE = "extra_request_code"
    const val EXTRA_TRIGGER_AT = "extra_trigger_at"

    fun pendingBroadcast(
        context: Context,
        requestCode: Int,
        eventId: Long,
        reminderId: Long,
        triggerAt: Long = 0L
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_EVENT_ID, eventId)
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_REQUEST_CODE, requestCode)
            putExtra(EXTRA_TRIGGER_AT, triggerAt)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}


