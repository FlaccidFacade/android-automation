package com.example.scheduledsms.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageHistoryDao {

    @Query("SELECT * FROM message_history ORDER BY attemptedAt DESC")
    fun getAllFlow(): Flow<List<MessageHistoryEntity>>

    @Query("SELECT * FROM message_history WHERE scheduledMessageId = :scheduleId ORDER BY attemptedAt DESC")
    fun getForScheduleFlow(scheduleId: Long): Flow<List<MessageHistoryEntity>>

    @Query("SELECT * FROM message_history WHERE scheduledMessageId = :scheduleId ORDER BY attemptedAt DESC")
    suspend fun getForSchedule(scheduleId: Long): List<MessageHistoryEntity>

    @Insert
    suspend fun insert(history: MessageHistoryEntity): Long

    @Query("DELETE FROM message_history WHERE scheduledMessageId = :scheduleId")
    suspend fun deleteForSchedule(scheduleId: Long)
}
