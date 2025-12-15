package com.scullincw.tcalendar.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.scullincw.tcalendar.data.AppDatabase

class RebuildRemindersWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val reminders = db.reminderDao().listFuture(System.currentTimeMillis())
        val scheduler = SystemReminderScheduler(applicationContext)

        reminders.forEach { scheduler.schedule(it) }
        return Result.success()
    }
}


