package com.scullincw.tcalendar.data

import kotlinx.coroutines.flow.Flow

interface EventRepository {

    fun observeEventsInRange(rangeStart: Long, rangeEnd: Long): Flow<List<EventEntity>>

    fun observeEventWithReminders(eventId: Long): Flow<EventWithReminders?>

    suspend fun getEventById(eventId: Long): EventEntity?

    suspend fun getEventByIcsUid(icsUid: String): EventEntity?

    suspend fun listAllEvents(): List<EventEntity>

    suspend fun insertEvent(event: EventEntity): Long

    suspend fun updateEvent(event: EventEntity)

    /**
     * 用于新建/编辑后的提醒重建：先删后插（上层需先 cancel Alarm）
     */
    suspend fun replaceReminders(eventId: Long, reminders: List<ReminderEntity>)

    /**
     * 删除事件并返回旧 reminders（方便上层在删除 DB 前取消 Alarm）。
     */
    suspend fun deleteEvent(eventId: Long): List<ReminderEntity>

    suspend fun listRemindersByEventId(eventId: Long): List<ReminderEntity>

    suspend fun listFutureReminders(fromTime: Long): List<ReminderEntity>
}


