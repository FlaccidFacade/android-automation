package com.example.scheduledsms.domain.usecase

import com.example.scheduledsms.domain.model.RecurrenceConfig
import com.example.scheduledsms.domain.model.ScheduledMessage
import com.example.scheduledsms.domain.model.ScheduleType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/**
 * Calculates the next execution time for a scheduled message.
 *
 * All calculations are based on the device's current time zone to correctly
 * handle daylight saving time and time zone changes.
 */
object RecurrenceCalculator {

    /**
     * Returns the next epoch-millis at which the message should fire,
     * or null if the message has no future occurrences.
     *
     * @param message   The scheduled message.
     * @param after     Calculate the next occurrence strictly after this instant (epoch millis).
     *                  Defaults to now.
     * @param zone      The time zone to use (defaults to system default).
     */
    fun nextRunAt(
        message: ScheduledMessage,
        after: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!message.enabled) return null

        val afterDt = ZonedDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(after),
            zone
        ).toLocalDateTime()

        return when (message.scheduleType) {
            ScheduleType.ONE_TIME -> nextOneTime(message.scheduledDate, message.scheduledTime, afterDt, zone)
            ScheduleType.RECURRING -> nextRecurring(
                message.scheduledDate,
                message.scheduledTime,
                message.recurrenceConfig,
                afterDt,
                zone
            )
        }
    }

    private fun nextOneTime(
        date: LocalDate,
        time: LocalTime,
        after: LocalDateTime,
        zone: ZoneId
    ): Long? {
        val scheduled = LocalDateTime.of(date, time)
        return if (scheduled.isAfter(after)) {
            toEpochMillis(scheduled, zone)
        } else {
            null // Past, no future run
        }
    }

    private fun nextRecurring(
        startDate: LocalDate,
        time: LocalTime,
        config: RecurrenceConfig,
        after: LocalDateTime,
        zone: ZoneId
    ): Long? {
        // Start searching from the later of startDate or (after.date if after.time >= time, else after.date)
        val searchFrom: LocalDate = when {
            after.toLocalDate() < startDate -> startDate
            else -> after.toLocalDate()
        }

        return when (config) {
            is RecurrenceConfig.None -> null
            is RecurrenceConfig.Daily -> {
                val candidate = LocalDateTime.of(searchFrom, time)
                val actual = if (candidate.isAfter(after)) candidate
                             else LocalDateTime.of(searchFrom.plusDays(1), time)
                toEpochMillis(actual, zone)
            }
            is RecurrenceConfig.Weekdays -> {
                nextMatchingDay(searchFrom, time, after, zone) { it.dayOfWeek in WEEKDAYS }
            }
            is RecurrenceConfig.Weekly -> {
                if (config.days.isEmpty()) return null
                nextMatchingDay(searchFrom, time, after, zone) { it.dayOfWeek in config.days }
            }
            is RecurrenceConfig.Monthly -> {
                nextMonthly(searchFrom, time, config.dayOfMonth, after, zone)
            }
        }
    }

    private fun nextMatchingDay(
        from: LocalDate,
        time: LocalTime,
        after: LocalDateTime,
        zone: ZoneId,
        predicate: (LocalDate) -> Boolean
    ): Long? {
        var date = from
        // Search at most 8 days ahead to find a matching day
        repeat(8) {
            if (predicate(date)) {
                val candidate = LocalDateTime.of(date, time)
                if (candidate.isAfter(after)) {
                    return toEpochMillis(candidate, zone)
                }
            }
            date = date.plusDays(1)
        }
        // If none found in 8 days, search one more full week
        date = from.plusDays(1)
        repeat(7) {
            if (predicate(date)) {
                val candidate = LocalDateTime.of(date, time)
                if (candidate.isAfter(after)) {
                    return toEpochMillis(candidate, zone)
                }
            }
            date = date.plusDays(1)
        }
        return null
    }

    private fun nextMonthly(
        from: LocalDate,
        time: LocalTime,
        dayOfMonth: Int,
        after: LocalDateTime,
        zone: ZoneId
    ): Long? {
        // Try current month, then next months
        var month = from.withDayOfMonth(1)
        repeat(13) { // Check up to 13 months ahead
            val maxDay = month.lengthOfMonth()
            val actualDay = minOf(dayOfMonth, maxDay)
            val candidate = LocalDateTime.of(month.withDayOfMonth(actualDay), time)
            if (candidate.isAfter(after) && !candidate.toLocalDate().isBefore(from)) {
                return toEpochMillis(candidate, zone)
            }
            month = month.plusMonths(1)
        }
        return null
    }

    private fun toEpochMillis(localDateTime: LocalDateTime, zone: ZoneId): Long {
        // Use atZone which handles DST transitions correctly
        return localDateTime.atZone(zone).toInstant().toEpochMilli()
    }

    private val WEEKDAYS = setOf(
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
    )

    /**
     * Returns a human-readable description of the recurrence.
     */
    fun describe(config: RecurrenceConfig, time: LocalTime): String = when (config) {
        is RecurrenceConfig.None -> "One time"
        is RecurrenceConfig.Daily -> "Every day at ${formatTime(time)}"
        is RecurrenceConfig.Weekdays -> "Weekdays at ${formatTime(time)}"
        is RecurrenceConfig.Weekly -> {
            val days = config.days.sortedBy { it.value }.joinToString(", ") { it.displayName() }
            "Every $days at ${formatTime(time)}"
        }
        is RecurrenceConfig.Monthly -> "Monthly on the ${ordinal(config.dayOfMonth)} at ${formatTime(time)}"
    }

    private fun formatTime(time: LocalTime): String {
        val hour = time.hour
        val minute = time.minute
        val amPm = if (hour < 12) "AM" else "PM"
        val h = if (hour % 12 == 0) 12 else hour % 12
        return "%d:%02d %s".format(h, minute, amPm)
    }

    private fun ordinal(n: Int): String = when {
        n in 11..13 -> "${n}th"
        n % 10 == 1 -> "${n}st"
        n % 10 == 2 -> "${n}nd"
        n % 10 == 3 -> "${n}rd"
        else -> "${n}th"
    }

    private fun DayOfWeek.displayName(): String = when (this) {
        DayOfWeek.MONDAY -> "Monday"
        DayOfWeek.TUESDAY -> "Tuesday"
        DayOfWeek.WEDNESDAY -> "Wednesday"
        DayOfWeek.THURSDAY -> "Thursday"
        DayOfWeek.FRIDAY -> "Friday"
        DayOfWeek.SATURDAY -> "Saturday"
        DayOfWeek.SUNDAY -> "Sunday"
    }
}
