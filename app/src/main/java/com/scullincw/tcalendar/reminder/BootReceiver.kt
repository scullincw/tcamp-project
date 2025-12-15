package com.scullincw.tcalendar.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val work = OneTimeWorkRequestBuilder<RebuildRemindersWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "rebuild_reminders_on_boot",
            ExistingWorkPolicy.REPLACE,
            work
        )
    }
}


