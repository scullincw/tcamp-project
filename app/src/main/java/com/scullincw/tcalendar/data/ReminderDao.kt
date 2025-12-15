package com.scullincw.tcalendar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ReminderDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(reminders: List<ReminderEntity>): List<Long>

    @Query("SELECT * FROM reminders WHERE eventId = :eventId ORDER BY triggerAt ASC")
    suspend fun listByEventId(eventId: Long): List<ReminderEntity>

    @Query("DELETE FROM reminders WHERE eventId = :eventId")
    suspend fun deleteByEventId(eventId: Long)

    @Query("SELECT * FROM reminders WHERE triggerAt >= :fromTime ORDER BY triggerAt ASC")
    suspend fun listFuture(fromTime: Long): List<ReminderEntity>
}


