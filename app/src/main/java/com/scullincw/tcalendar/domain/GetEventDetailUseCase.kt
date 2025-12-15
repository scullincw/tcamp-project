package com.scullincw.tcalendar.domain

import com.scullincw.tcalendar.data.EventRepository
import com.scullincw.tcalendar.data.EventWithReminders
import kotlinx.coroutines.flow.Flow

class GetEventDetailUseCase(
    private val repository: EventRepository
) {
    operator fun invoke(eventId: Long): Flow<EventWithReminders?> =
        repository.observeEventWithReminders(eventId)
}


