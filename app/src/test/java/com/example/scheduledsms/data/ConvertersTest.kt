package com.example.scheduledsms.data

import com.example.scheduledsms.data.db.Converters
import com.example.scheduledsms.domain.model.MessageStatus
import com.example.scheduledsms.domain.model.RecurrenceConfig
import com.example.scheduledsms.domain.model.ScheduleType
import com.example.scheduledsms.domain.model.SendResult
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class ConvertersTest {

    private val converters = Converters()

    @Test
    fun `LocalDate round trips`() {
        val date = LocalDate.of(2026, 10, 15)
        assertEquals(date, converters.toLocalDate(converters.fromLocalDate(date)))
    }

    @Test
    fun `LocalTime round trips`() {
        val time = LocalTime.of(8, 30)
        assertEquals(time, converters.toLocalTime(converters.fromLocalTime(time)))
    }

    @Test
    fun `ScheduleType round trips`() {
        ScheduleType.values().forEach { type ->
            assertEquals(type, converters.toScheduleType(converters.fromScheduleType(type)))
        }
    }

    @Test
    fun `MessageStatus round trips`() {
        MessageStatus.values().forEach { status ->
            assertEquals(status, converters.toMessageStatus(converters.fromMessageStatus(status)))
        }
    }

    @Test
    fun `SendResult round trips`() {
        SendResult.values().forEach { result ->
            assertEquals(result, converters.toSendResult(converters.fromSendResult(result)))
        }
    }

    @Test
    fun `RecurrenceConfig None round trips`() {
        val config = RecurrenceConfig.None
        assertEquals(config, converters.toRecurrenceConfig(converters.fromRecurrenceConfig(config)))
    }

    @Test
    fun `RecurrenceConfig Daily round trips`() {
        val config = RecurrenceConfig.Daily
        assertEquals(config, converters.toRecurrenceConfig(converters.fromRecurrenceConfig(config)))
    }

    @Test
    fun `RecurrenceConfig Weekdays round trips`() {
        val config = RecurrenceConfig.Weekdays
        assertEquals(config, converters.toRecurrenceConfig(converters.fromRecurrenceConfig(config)))
    }

    @Test
    fun `RecurrenceConfig Weekly round trips`() {
        val config = RecurrenceConfig.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        val result = converters.toRecurrenceConfig(converters.fromRecurrenceConfig(config))
        assertEquals(config, result)
    }

    @Test
    fun `RecurrenceConfig Monthly round trips`() {
        val config = RecurrenceConfig.Monthly(15)
        assertEquals(config, converters.toRecurrenceConfig(converters.fromRecurrenceConfig(config)))
    }

    @Test
    fun `RecurrenceConfig Weekly single day round trips`() {
        val config = RecurrenceConfig.Weekly(setOf(DayOfWeek.SUNDAY))
        assertEquals(config, converters.toRecurrenceConfig(converters.fromRecurrenceConfig(config)))
    }
}
