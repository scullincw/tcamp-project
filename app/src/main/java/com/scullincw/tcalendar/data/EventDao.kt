package com.scullincw.tcalendar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(event: EventEntity): Long

    @Update
    suspend fun update(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM events WHERE id = :id")
    fun observeById(id: Long): Flow<EventEntity?>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun getById(id: Long): EventEntity?

    @Query("SELECT * FROM events WHERE icsUid = :icsUid LIMIT 1")
    suspend fun getByIcsUid(icsUid: String): EventEntity?

    @Query("SELECT * FROM events ORDER BY startAt ASC")
    suspend fun listAll(): List<EventEntity>

    /**
     * 区间相交查询（关键）：event.endAt > rangeStart && event.startAt < rangeEnd
     * 这样跨天事件也能在任意相交日期范围内展示。
     */
    @Query(
        """
        SELECT * FROM events
        WHERE endAt > :rangeStart AND startAt < :rangeEnd
        ORDER BY startAt ASC
        """
    )
    fun observeInRange(rangeStart: Long, rangeEnd: Long): Flow<List<EventEntity>>

    @Transaction
    @Query("SELECT * FROM events WHERE id = :eventId")
    fun observeWithReminders(eventId: Long): Flow<EventWithReminders?>
}


