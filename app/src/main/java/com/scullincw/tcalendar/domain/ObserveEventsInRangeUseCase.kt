package com.scullincw.tcalendar.domain

import com.scullincw.tcalendar.data.EventEntity
import com.scullincw.tcalendar.data.EventRepository
import kotlinx.coroutines.flow.Flow

class ObserveEventsInRangeUseCase(
    private val repository: EventRepository
) {
    operator fun invoke(rangeStart: Long, rangeEnd: Long): Flow<List<EventEntity>> =
        repository.observeEventsInRange(rangeStart, rangeEnd)
}


