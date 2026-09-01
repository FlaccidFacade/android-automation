package com.example.scheduledsms.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.scheduledsms.domain.model.MessageStatus
import com.example.scheduledsms.domain.model.RecurrenceConfig
import com.example.scheduledsms.domain.model.ScheduleType
import java.time.LocalDate
import java.time.LocalTime

@Entity(tableName = "scheduled_messages")
data class ScheduledMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val recipient: String,
    val messageBody: String,
    val scheduleType: ScheduleType,
    val scheduledDate: LocalDate,
    val scheduledTime: LocalTime,
    val recurrenceConfig: RecurrenceConfig,
    val enabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val nextRunAt: Long?,
    val lastRunAt: Long?,
    val status: MessageStatus
)
