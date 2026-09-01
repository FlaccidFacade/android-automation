package com.example.scheduledsms.data.repository

import com.example.scheduledsms.data.db.AppDatabase
import com.example.scheduledsms.data.db.MessageHistoryEntity
import com.example.scheduledsms.data.db.toDomain
import com.example.scheduledsms.data.db.toEntity
import com.example.scheduledsms.domain.model.MessageHistory
import com.example.scheduledsms.domain.model.MessageStatus
import com.example.scheduledsms.domain.model.ScheduledMessage
import com.example.scheduledsms.domain.model.SendResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ScheduledMessageRepository(db: AppDatabase) {

    private val scheduleDao = db.scheduledMessageDao()
    private val historyDao = db.messageHistoryDao()

    // ---- Scheduled Messages ----

    fun getAllSchedulesFlow(): Flow<List<ScheduledMessage>> =
        scheduleDao.getAllFlow().map { list -> list.map { it.toDomain() } }

    suspend fun getScheduleById(id: Long): ScheduledMessage? =
        scheduleDao.getById(id)?.toDomain()

    suspend fun getAllActiveSchedules(): List<ScheduledMessage> =
        scheduleDao.getAllActive().map { it.toDomain() }

    suspend fun saveSchedule(message: ScheduledMessage): Long {
        val entity = message.toEntity()
        return if (message.id == 0L) {
            scheduleDao.insert(entity)
        } else {
            scheduleDao.update(entity)
            message.id
        }
    }

    suspend fun deleteSchedule(id: Long) {
        scheduleDao.deleteById(id)
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        scheduleDao.setEnabled(id, enabled)
    }

    suspend fun updateRunInfo(
        id: Long,
        nextRunAt: Long?,
        lastRunAt: Long?,
        status: MessageStatus
    ) {
        scheduleDao.updateRunInfo(
            id = id,
            nextRunAt = nextRunAt,
            lastRunAt = lastRunAt,
            status = status.name
        )
    }

    // ---- Message History ----

    fun getAllHistoryFlow(): Flow<List<MessageHistory>> =
        historyDao.getAllFlow().map { list -> list.map { it.toDomain() } }

    fun getHistoryForScheduleFlow(scheduleId: Long): Flow<List<MessageHistory>> =
        historyDao.getForScheduleFlow(scheduleId).map { list -> list.map { it.toDomain() } }

    suspend fun recordHistory(history: MessageHistory): Long =
        historyDao.insert(history.toEntity())

    suspend fun deleteHistoryForSchedule(scheduleId: Long) {
        historyDao.deleteForSchedule(scheduleId)
    }
}
