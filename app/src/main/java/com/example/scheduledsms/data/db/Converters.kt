package com.example.scheduledsms.data.db

import androidx.room.TypeConverter
import com.example.scheduledsms.domain.model.MessageStatus
import com.example.scheduledsms.domain.model.RecurrenceConfig
import com.example.scheduledsms.domain.model.ScheduleType
import com.example.scheduledsms.domain.model.SendResult
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Room TypeConverters for all custom types.
 */
class Converters {

    // ---- LocalDate ----
    @TypeConverter
    fun fromLocalDate(date: LocalDate): String = date.toString() // ISO-8601 e.g. "2026-10-15"

    @TypeConverter
    fun toLocalDate(value: String): LocalDate = LocalDate.parse(value)

    // ---- LocalTime ----
    @TypeConverter
    fun fromLocalTime(time: LocalTime): String = time.toString() // e.g. "08:30"

    @TypeConverter
    fun toLocalTime(value: String): LocalTime = LocalTime.parse(value)

    // ---- ScheduleType ----
    @TypeConverter
    fun fromScheduleType(type: ScheduleType): String = type.name

    @TypeConverter
    fun toScheduleType(value: String): ScheduleType = ScheduleType.valueOf(value)

    // ---- MessageStatus ----
    @TypeConverter
    fun fromMessageStatus(status: MessageStatus): String = status.name

    @TypeConverter
    fun toMessageStatus(value: String): MessageStatus = MessageStatus.valueOf(value)

    // ---- SendResult ----
    @TypeConverter
    fun fromSendResult(result: SendResult): String = result.name

    @TypeConverter
    fun toSendResult(value: String): SendResult = SendResult.valueOf(value)

    // ---- RecurrenceConfig ----
    // Stored as a compact string:
    // "NONE" | "DAILY" | "WEEKDAYS" | "WEEKLY:1,3,5" | "MONTHLY:15"
    @TypeConverter
    fun fromRecurrenceConfig(config: RecurrenceConfig): String = when (config) {
        is RecurrenceConfig.None -> "NONE"
        is RecurrenceConfig.Daily -> "DAILY"
        is RecurrenceConfig.Weekdays -> "WEEKDAYS"
        is RecurrenceConfig.Weekly -> {
            val days = config.days.map { it.value }.sorted().joinToString(",")
            "WEEKLY:$days"
        }
        is RecurrenceConfig.Monthly -> "MONTHLY:${config.dayOfMonth}"
    }

    @TypeConverter
    fun toRecurrenceConfig(value: String): RecurrenceConfig {
        return when {
            value == "NONE" -> RecurrenceConfig.None
            value == "DAILY" -> RecurrenceConfig.Daily
            value == "WEEKDAYS" -> RecurrenceConfig.Weekdays
            value.startsWith("WEEKLY:") -> {
                val days = value.removePrefix("WEEKLY:").split(",")
                    .map { DayOfWeek.of(it.toInt()) }.toSet()
                RecurrenceConfig.Weekly(days)
            }
            value.startsWith("MONTHLY:") -> {
                val day = value.removePrefix("MONTHLY:").toInt()
                RecurrenceConfig.Monthly(day)
            }
            else -> RecurrenceConfig.None
        }
    }
}
