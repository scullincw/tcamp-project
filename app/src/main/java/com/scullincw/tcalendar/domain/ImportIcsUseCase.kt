package com.scullincw.tcalendar.domain

import com.scullincw.tcalendar.data.EventRepository
import com.scullincw.tcalendar.data.EventSourceType
import com.scullincw.tcalendar.ics.IcsMapper
import com.scullincw.tcalendar.ics.IcsParser

data class ImportIcsSummary(
    val inserted: Int,
    val updated: Int,
    val skipped: Int
)

class ImportIcsUseCase(
    private val eventRepository: EventRepository
) {
    suspend operator fun invoke(
        icsText: String,
        sourceType: Int = EventSourceType.IMPORT
    ): UseCaseResult<ImportIcsSummary> {
        return try {
            val parser = IcsParser()
            val calendar = parser.parse(icsText)
            var inserted = 0
            var updated = 0
            var skipped = 0
            val now = System.currentTimeMillis()

            for (e in calendar.events) {
                val uid = e.uid.trim()
                if (uid.isBlank()) {
                    skipped++
                    continue
                }

                val incoming = IcsMapper.toEventEntity(
                    ics = e,
                    parser = parser,
                    nowMillis = now,
                    sourceType = sourceType,
                    subscriptionId = null
                )

                val existing = eventRepository.getEventByIcsUid(uid)
                if (existing == null) {
                    val id = eventRepository.insertEvent(incoming)
                    // 节假日不应该有提醒：显式清空（也能确保幂等导入后状态一致）
                    if (sourceType == EventSourceType.HOLIDAY) {
                        eventRepository.replaceReminders(id, emptyList())
                    }
                    inserted++
                } else {
                    val mergedSourceType =
                        if (sourceType == EventSourceType.HOLIDAY) {
                            EventSourceType.HOLIDAY
                        } else {
                            // 非节假日导入：尽量保持原来源（避免覆盖订阅/节假日等特殊来源）
                            if (existing.sourceType != EventSourceType.LOCAL) existing.sourceType else incoming.sourceType
                        }
                    eventRepository.updateEvent(
                        incoming.copy(
                            id = existing.id,
                            createdAt = existing.createdAt,
                            updatedAt = now,
                            // keep source markers stable
                            sourceType = mergedSourceType,
                            icsUid = existing.icsUid ?: incoming.icsUid,
                            subscriptionId = existing.subscriptionId
                        )
                    )
                    // 节假日不应该有提醒：显式清空
                    if (sourceType == EventSourceType.HOLIDAY) {
                        eventRepository.replaceReminders(existing.id, emptyList())
                    }
                    updated++
                }
            }

            UseCaseResult.Success(ImportIcsSummary(inserted = inserted, updated = updated, skipped = skipped))
        } catch (t: Throwable) {
            UseCaseResult.Error(t.message ?: "ICS 导入失败")
        }
    }
}


