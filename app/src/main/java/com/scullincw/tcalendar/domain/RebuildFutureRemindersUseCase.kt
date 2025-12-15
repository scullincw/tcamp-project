package com.scullincw.tcalendar.domain

import com.scullincw.tcalendar.data.EventRepository
import com.scullincw.tcalendar.data.ReminderEntity

class RebuildFutureRemindersUseCase(
    private val repository: EventRepository
) {
    suspend operator fun invoke(fromTime: Long = System.currentTimeMillis()): List<ReminderEntity> =
        repository.listFutureReminders(fromTime)
}


