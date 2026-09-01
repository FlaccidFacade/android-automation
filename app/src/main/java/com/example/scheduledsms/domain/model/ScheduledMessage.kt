package com.example.scheduledsms.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Represents a scheduled SMS message.
 */
data class ScheduledMessage(
    val id: Long = 0,
    val recipient: String,
    val messageBody: String,
    val scheduleType: ScheduleType,
    /** For one-time schedules: the specific date. For recurring: the start date. */
    val scheduledDate: LocalDate,
    val scheduledTime: LocalTime,
    val recurrenceConfig: RecurrenceConfig = RecurrenceConfig.None,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** Epoch millis of next planned execution. Null if no future run. */
    val nextRunAt: Long? = null,
    /** Epoch millis of last execution attempt. */
    val lastRunAt: Long? = null,
    val status: MessageStatus = MessageStatus.PENDING
)

enum class ScheduleType {
    ONE_TIME,
    RECURRING
}

enum class MessageStatus {
    PENDING,    // Waiting to be sent
    SENT,       // Successfully sent (one-time, or last recurrence was sent)
    FAILED,     // Last attempt failed
    MISSED,     // One-time schedule whose time passed while device was off
    PAUSED,     // User disabled it
    CANCELLED   // Deleted / no longer active
}

/**
 * Sealed class representing recurrence configuration.
 * Designed to be extensible for future recurrence types.
 */
sealed class RecurrenceConfig {
    /** No recurrence (one-time message). */
    object None : RecurrenceConfig()

    /** Send every day at the scheduled time. */
    object Daily : RecurrenceConfig()

    /** Send every weekday (Mon–Fri) at the scheduled time. */
    object Weekdays : RecurrenceConfig()

    /**
     * Send on specific days of the week.
     * @param days Set of DayOfWeek values (e.g., setOf(MONDAY, WEDNESDAY, FRIDAY))
     */
    data class Weekly(val days: Set<DayOfWeek>) : RecurrenceConfig()

    /**
     * Send on a specific day of the month.
     * @param dayOfMonth 1–28 (capped at 28 to avoid months that don't have the day)
     */
    data class Monthly(val dayOfMonth: Int) : RecurrenceConfig()
}
