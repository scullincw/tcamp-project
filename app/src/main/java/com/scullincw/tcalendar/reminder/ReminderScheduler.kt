package com.scullincw.tcalendar.reminder

import com.scullincw.tcalendar.data.ReminderEntity

interface ReminderScheduler {
    fun schedule(reminder: ReminderEntity)
    fun cancel(reminder: ReminderEntity)
}


