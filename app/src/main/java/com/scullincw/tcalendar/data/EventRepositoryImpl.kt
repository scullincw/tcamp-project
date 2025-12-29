package com.scullincw.tcalendar.data

import kotlinx.coroutines.flow.Flow

class EventRepositoryImpl(
    private val eventDao: EventDao,
    private val reminderDao: ReminderDao
) : EventRepository {

    override fun observeEventsInRange(rangeStart: Long, rangeEnd: Long): Flow<List<EventEntity>> =
        eventDao.observeInRange(rangeStart, rangeEnd)

    override fun observeEventWithReminders(eventId: Long): Flow<EventWithReminders?> =
        eventDao.observeWithReminders(eventId)

    override suspend fun getEventById(eventId: Long): EventEntity? =
        eventDao.getById(eventId)

    override suspend fun getEventByIcsUid(icsUid: String): EventEntity? =
        eventDao.getByIcsUid(icsUid)

    override suspend fun listAllEvents(): List<EventEntity> =
        eventDao.listAll()

    override suspend fun insertEvent(event: EventEntity): Long =
        eventDao.insert(event.copy(id = 0L))

    override suspend fun updateEvent(event: EventEntity) {
        eventDao.update(event)
    }

    override suspend fun replaceReminders(eventId: Long, reminders: List<ReminderEntity>) {
        reminderDao.deleteByEventId(eventId)
        if (reminders.isNotEmpty()) {
            reminderDao.insertAll(reminders.map { it.copy(id = 0L, eventId = eventId) })
        }
    }

    override suspend fun deleteEvent(eventId: Long): List<ReminderEntity> {
        val old = reminderDao.listByEventId(eventId)
        // 提醒表外键 CASCADE 也能删除，但这里显式删除，逻辑更清晰
        reminderDao.deleteByEventId(eventId)
        eventDao.deleteById(eventId)
        return old
    }

    override suspend fun listRemindersByEventId(eventId: Long): List<ReminderEntity> =
        reminderDao.listByEventId(eventId)

    override suspend fun listFutureReminders(fromTime: Long): List<ReminderEntity> =
        reminderDao.listFuture(fromTime)
}


