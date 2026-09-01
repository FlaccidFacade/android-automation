package com.example.scheduledsms.data.db

import com.example.scheduledsms.domain.model.MessageHistory
import com.example.scheduledsms.domain.model.ScheduledMessage

fun ScheduledMessageEntity.toDomain() = ScheduledMessage(
    id = id,
    recipient = recipient,
    messageBody = messageBody,
    scheduleType = scheduleType,
    scheduledDate = scheduledDate,
    scheduledTime = scheduledTime,
    recurrenceConfig = recurrenceConfig,
    enabled = enabled,
    createdAt = createdAt,
    updatedAt = updatedAt,
    nextRunAt = nextRunAt,
    lastRunAt = lastRunAt,
    status = status
)

fun ScheduledMessage.toEntity() = ScheduledMessageEntity(
    id = id,
    recipient = recipient,
    messageBody = messageBody,
    scheduleType = scheduleType,
    scheduledDate = scheduledDate,
    scheduledTime = scheduledTime,
    recurrenceConfig = recurrenceConfig,
    enabled = enabled,
    createdAt = createdAt,
    updatedAt = updatedAt,
    nextRunAt = nextRunAt,
    lastRunAt = lastRunAt,
    status = status
)

fun MessageHistoryEntity.toDomain() = MessageHistory(
    id = id,
    scheduledMessageId = scheduledMessageId ?: 0L,
    recipient = recipient,
    messageBody = messageBody,
    attemptedAt = attemptedAt,
    result = result,
    errorMessage = errorMessage
)

fun MessageHistory.toEntity() = MessageHistoryEntity(
    id = id,
    scheduledMessageId = scheduledMessageId,
    recipient = recipient,
    messageBody = messageBody,
    attemptedAt = attemptedAt,
    result = result,
    errorMessage = errorMessage
)
