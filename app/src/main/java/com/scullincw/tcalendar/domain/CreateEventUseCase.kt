package com.scullincw.tcalendar.domain

import com.scullincw.tcalendar.common.TimeUtils
import com.scullincw.tcalendar.data.EventEntity
import com.scullincw.tcalendar.data.EventRepository
import com.scullincw.tcalendar.data.ReminderEntity
import kotlin.math.abs

data class CreateEventParams(
    val title: String,
    val startAt: Long,
    val endAt: Long,
    val allDay: Boolean,
    val location: String? = null,
    val notes: String? = null,
    val reminderOffsets: List<Int> = emptyList() // minutes, e.g. -30/-10/0
)

data class CreateEventResult(
    val eventId: Long,
    val reminders: List<ReminderEntity>
)

class CreateEventUseCase(
    private val repository: EventRepository
) {
    suspend operator fun invoke(params: CreateEventParams): UseCaseResult<CreateEventResult> {
        val title = params.title.trim()
        if (title.isEmpty()) return UseCaseResult.Error("标题不能为空")
        if (title.length > 50) return UseCaseResult.Error("标题过长（最多 50 字）")

        val now = System.currentTimeMillis()
        val (startAt, endAt) = if (params.allDay) {
            val (s, e) = TimeUtils.normalizeAllDay(params.startAt)
            s to e
        } else {
            params.startAt to params.endAt
        }

        if (endAt < startAt) return UseCaseResult.Error("结束时间不能早于开始时间")

        val createdAt = now
        val updatedAt = now

        val eventId = repository.insertEvent(
            EventEntity(
                title = title,
                startAt = startAt,
                endAt = endAt,
                allDay = params.allDay,
                location = params.location?.takeIf { it.isNotBlank() },
                notes = params.notes?.takeIf { it.isNotBlank() },
                createdAt = createdAt,
                updatedAt = updatedAt
            )
        )

        val reminders = buildReminders(
            eventId = eventId,
            startAt = startAt,
            now = now,
            offsets = params.reminderOffsets
        )

        repository.replaceReminders(eventId, reminders)

        return UseCaseResult.Success(CreateEventResult(eventId, reminders))
    }

    private fun buildReminders(
        eventId: Long,
        startAt: Long,
        now: Long,
        offsets: List<Int>
    ): List<ReminderEntity> {
        val uniq = offsets.distinct().sorted()
        val createdAt = now
        return uniq.mapNotNull { offsetMin ->
            val triggerAt = startAt + offsetMin.toLong() * 60_000L
            if (triggerAt < now) return@mapNotNull null
            ReminderEntity(
                eventId = eventId,
                offsetMinutes = offsetMin,
                triggerAt = triggerAt,
                requestCode = stableRequestCode(eventId, offsetMin),
                createdAt = createdAt
            )
        }
    }

    private fun stableRequestCode(eventId: Long, offsetMin: Int): Int {
        // MVP：稳定、可重复计算（用于 cancel）；尽量避免负数
        val raw = (eventId * 31L + offsetMin.toLong()).toInt()
        return abs(raw)
    }
}


