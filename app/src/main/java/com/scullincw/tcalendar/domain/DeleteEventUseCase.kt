package com.scullincw.tcalendar.domain

import com.scullincw.tcalendar.data.EventRepository
import com.scullincw.tcalendar.data.ReminderEntity

data class DeleteEventResult(
    val oldReminders: List<ReminderEntity>
)

class DeleteEventUseCase(
    private val repository: EventRepository
) {
    suspend operator fun invoke(eventId: Long): UseCaseResult<DeleteEventResult> {
        if (eventId <= 0L) return UseCaseResult.Error("非法 eventId")
        val existing = repository.getEventById(eventId) ?: return UseCaseResult.Error("日程不存在")
        val old = repository.deleteEvent(existing.id)
        return UseCaseResult.Success(DeleteEventResult(old))
    }
}


