package com.example.scheduledsms.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduledMessageDao {

    @Query("SELECT * FROM scheduled_messages ORDER BY nextRunAt ASC NULLS LAST")
    fun getAllFlow(): Flow<List<ScheduledMessageEntity>>

    @Query("SELECT * FROM scheduled_messages WHERE id = :id")
    suspend fun getById(id: Long): ScheduledMessageEntity?

    @Query("SELECT * FROM scheduled_messages WHERE enabled = 1 AND status NOT IN ('CANCELLED', 'MISSED')")
    suspend fun getAllActive(): List<ScheduledMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ScheduledMessageEntity): Long

    @Update
    suspend fun update(message: ScheduledMessageEntity)

    @Query("DELETE FROM scheduled_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE scheduled_messages SET enabled = :enabled, updatedAt = :now WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE scheduled_messages SET nextRunAt = :nextRunAt, lastRunAt = :lastRunAt, status = :status, updatedAt = :now WHERE id = :id")
    suspend fun updateRunInfo(
        id: Long,
        nextRunAt: Long?,
        lastRunAt: Long?,
        status: String,
        now: Long = System.currentTimeMillis()
    )
}
