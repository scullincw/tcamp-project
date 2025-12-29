package com.scullincw.tcalendar.domain

import com.scullincw.tcalendar.data.EventRepository
import com.scullincw.tcalendar.ics.IcsWriter
import java.util.UUID

class ExportIcsUseCase(
    private val eventRepository: EventRepository
) {
    /**
     * v3.0：先导出全部事件。后续可以按“当前月/选中日”再细分。
     */
    suspend operator fun invoke(): UseCaseResult<String> {
        return try {
            val all = eventRepository.listAllEvents()
            val now = System.currentTimeMillis()

            // 为本地事件补齐稳定 UID（写回 DB），避免每次导出 UID 都变化导致幂等性变差。
            val withUid = all.map { e ->
                if (e.icsUid.isNullOrBlank()) {
                    val uid = "${UUID.randomUUID()}@tcalendar"
                    val updated = e.copy(icsUid = uid, updatedAt = now)
                    eventRepository.updateEvent(updated)
                    updated
                } else {
                    e
                }
            }

            UseCaseResult.Success(IcsWriter().write(withUid))
        } catch (t: Throwable) {
            UseCaseResult.Error(t.message ?: "ICS 导出失败")
        }
    }
}


