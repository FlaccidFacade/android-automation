package com.example.scheduledsms.domain

import com.example.scheduledsms.domain.model.RecurrenceConfig
import com.example.scheduledsms.domain.model.ScheduledMessage
import com.example.scheduledsms.domain.model.MessageStatus
import com.example.scheduledsms.domain.model.ScheduleType
import com.example.scheduledsms.domain.usecase.RecurrenceCalculator
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class RecurrenceCalculatorTest {

    private val zone = ZoneId.of("America/New_York")

    // Helper: build a ScheduledMessage for testing
    private fun makeMessage(
        scheduleType: ScheduleType,
        date: LocalDate,
        time: LocalTime,
        recurrence: RecurrenceConfig = RecurrenceConfig.None,
        enabled: Boolean = true
    ) = ScheduledMessage(
        id = 1L,
        recipient = "+15551234567",
        messageBody = "Test",
        scheduleType = scheduleType,
        scheduledDate = date,
        scheduledTime = time,
        recurrenceConfig = recurrence,
        enabled = enabled,
        createdAt = 0L,
        updatedAt = 0L,
        status = MessageStatus.PENDING
    )

    private fun epochMillis(dateTime: LocalDateTime): Long =
        dateTime.atZone(zone).toInstant().toEpochMilli()

    private fun epochMillisBefore(dateTime: LocalDateTime): Long =
        epochMillis(dateTime) - 1_000L // 1 second before

    // ---- One-time schedules ----

    @Test
    fun `one-time future schedule returns correct time`() {
        val future = LocalDate.now().plusDays(1)
        val time = LocalTime.of(10, 0)
        val msg = makeMessage(ScheduleType.ONE_TIME, future, time)
        val after = System.currentTimeMillis()
        val result = RecurrenceCalculator.nextRunAt(msg, after, zone)
        assertNotNull(result)
        val expected = epochMillis(LocalDateTime.of(future, time))
        assertEquals(expected, result)
    }

    @Test
    fun `one-time past schedule returns null`() {
        val past = LocalDate.now().minusDays(1)
        val time = LocalTime.of(10, 0)
        val msg = makeMessage(ScheduleType.ONE_TIME, past, time)
        val result = RecurrenceCalculator.nextRunAt(msg, System.currentTimeMillis(), zone)
        assertNull(result)
    }

    @Test
    fun `one-time disabled schedule returns null`() {
        val future = LocalDate.now().plusDays(1)
        val time = LocalTime.of(10, 0)
        val msg = makeMessage(ScheduleType.ONE_TIME, future, time, enabled = false)
        val result = RecurrenceCalculator.nextRunAt(msg, System.currentTimeMillis(), zone)
        assertNull(result)
    }

    // ---- Daily schedules ----

    @Test
    fun `daily schedule returns today if time is in the future`() {
        val today = LocalDate.now(zone)
        // Use a time far in the future (23:59) so test doesn't flap
        val time = LocalTime.of(23, 59)
        val msg = makeMessage(ScheduleType.RECURRING, today, time, RecurrenceConfig.Daily)
        val after = epochMillisBefore(LocalDateTime.of(today, time))
        val result = RecurrenceCalculator.nextRunAt(msg, after, zone)
        assertNotNull(result)
        val expected = epochMillis(LocalDateTime.of(today, time))
        assertEquals(expected, result)
    }

    @Test
    fun `daily schedule returns tomorrow if time already passed today`() {
        val today = LocalDate.now(zone)
        val time = LocalTime.of(0, 1) // 00:01, very early — likely already passed
        val msg = makeMessage(ScheduleType.RECURRING, today, time, RecurrenceConfig.Daily)
        // Simulate "after" being 00:02 today
        val after = epochMillis(LocalDateTime.of(today, LocalTime.of(0, 2)))
        val result = RecurrenceCalculator.nextRunAt(msg, after, zone)
        assertNotNull(result)
        val expected = epochMillis(LocalDateTime.of(today.plusDays(1), time))
        assertEquals(expected, result)
    }

    // ---- Weekday schedules ----

    @Test
    fun `weekdays schedule skips weekend`() {
        // Find next Saturday
        val today = LocalDate.now(zone)
        var saturday = today
        while (saturday.dayOfWeek != DayOfWeek.SATURDAY) {
            saturday = saturday.plusDays(1)
        }
        val time = LocalTime.of(9, 0)
        val msg = makeMessage(ScheduleType.RECURRING, saturday, time, RecurrenceConfig.Weekdays)
        // "after" is Saturday morning just before 9:00
        val after = epochMillisBefore(LocalDateTime.of(saturday, time))
        val result = RecurrenceCalculator.nextRunAt(msg, after, zone)
        assertNotNull(result)
        // Result should be Monday
        val monday = saturday.plusDays(2)
        val expected = epochMillis(LocalDateTime.of(monday, time))
        assertEquals(expected, result)
    }

    @Test
    fun `weekdays schedule returns same day if it is a weekday and time is future`() {
        // Find next Monday
        val today = LocalDate.now(zone)
        var monday = today
        while (monday.dayOfWeek != DayOfWeek.MONDAY) {
            monday = monday.plusDays(1)
        }
        val time = LocalTime.of(23, 59)
        val msg = makeMessage(ScheduleType.RECURRING, monday, time, RecurrenceConfig.Weekdays)
        val after = epochMillisBefore(LocalDateTime.of(monday, time))
        val result = RecurrenceCalculator.nextRunAt(msg, after, zone)
        val expected = epochMillis(LocalDateTime.of(monday, time))
        assertEquals(expected, result)
    }

    // ---- Weekly schedules ----

    @Test
    fun `weekly schedule on Monday returns next Monday`() {
        val today = LocalDate.now(zone)
        var monday = today
        while (monday.dayOfWeek != DayOfWeek.MONDAY) {
            monday = monday.plusDays(1)
        }
        val time = LocalTime.of(9, 0)
        val msg = makeMessage(
            ScheduleType.RECURRING, monday, time,
            RecurrenceConfig.Weekly(setOf(DayOfWeek.MONDAY))
        )
        // "after" is just after Monday 9:00 so it should skip to NEXT Monday
        val after = epochMillis(LocalDateTime.of(monday, time)) + 1_000L
        val result = RecurrenceCalculator.nextRunAt(msg, after, zone)
        assertNotNull(result)
        val nextMonday = monday.plusWeeks(1)
        val expected = epochMillis(LocalDateTime.of(nextMonday, time))
        assertEquals(expected, result)
    }

    @Test
    fun `weekly schedule with multiple days picks nearest`() {
        // Mon, Wed, Fri weekly
        val today = LocalDate.now(zone)
        var monday = today
        while (monday.dayOfWeek != DayOfWeek.MONDAY) {
            monday = monday.plusDays(1)
        }
        val time = LocalTime.of(9, 0)
        val msg = makeMessage(
            ScheduleType.RECURRING, monday, time,
            RecurrenceConfig.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        )
        // "after" is Monday 9:01 — should pick Wednesday
        val after = epochMillis(LocalDateTime.of(monday, time)) + 60_000L
        val result = RecurrenceCalculator.nextRunAt(msg, after, zone)
        assertNotNull(result)
        val wednesday = monday.plusDays(2)
        val expected = epochMillis(LocalDateTime.of(wednesday, time))
        assertEquals(expected, result)
    }

    @Test
    fun `weekly schedule with empty days returns null`() {
        val today = LocalDate.now(zone)
        val time = LocalTime.of(9, 0)
        val msg = makeMessage(
            ScheduleType.RECURRING, today, time,
            RecurrenceConfig.Weekly(emptySet())
        )
        val result = RecurrenceCalculator.nextRunAt(msg, System.currentTimeMillis(), zone)
        assertNull(result)
    }

    // ---- Monthly schedules ----

    @Test
    fun `monthly schedule on day 1 returns first of next month if past`() {
        // Use the 1st of this month's next month
        val today = LocalDate.now(zone)
        val firstOfThisMonth = today.withDayOfMonth(1)
        val time = LocalTime.of(8, 0)
        val msg = makeMessage(
            ScheduleType.RECURRING, firstOfThisMonth, time,
            RecurrenceConfig.Monthly(1)
        )
        // "after" is just after the 1st this month at 8:00
        val afterDt = LocalDateTime.of(firstOfThisMonth, time).plusMinutes(1)
        val after = epochMillis(afterDt)
        val result = RecurrenceCalculator.nextRunAt(msg, after, zone)
        assertNotNull(result)
        val firstOfNextMonth = firstOfThisMonth.plusMonths(1)
        val expected = epochMillis(LocalDateTime.of(firstOfNextMonth, time))
        assertEquals(expected, result)
    }

    @Test
    fun `monthly schedule day 31 uses last available day of month`() {
        // Feb has only 28 or 29 days; day 31 should map to 28 (or 29 in leap year)
        val time = LocalTime.of(8, 0)
        // Pick a date in January so we can test February
        val jan1 = LocalDate.of(2026, 1, 1)
        val msg = makeMessage(
            ScheduleType.RECURRING, jan1, time,
            RecurrenceConfig.Monthly(31)
        )
        // "after" = Feb 1 2026 → should schedule for Feb 28 (capped at 28 in our impl)
        val after = epochMillis(LocalDateTime.of(LocalDate.of(2026, 2, 1), time))
        val result = RecurrenceCalculator.nextRunAt(msg, after, zone)
        assertNotNull(result)
        // Our implementation caps at 28, so Feb 28
        val expected = epochMillis(LocalDateTime.of(LocalDate.of(2026, 2, 28), time))
        assertEquals(expected, result)
    }

    // ---- Disabled schedule ----

    @Test
    fun `disabled recurring schedule returns null`() {
        val today = LocalDate.now(zone)
        val time = LocalTime.of(9, 0)
        val msg = makeMessage(
            ScheduleType.RECURRING, today, time,
            RecurrenceConfig.Daily,
            enabled = false
        )
        val result = RecurrenceCalculator.nextRunAt(msg, System.currentTimeMillis(), zone)
        assertNull(result)
    }

    // ---- describe() ----

    @Test
    fun `describe returns correct strings`() {
        val time = LocalTime.of(8, 30)
        assertEquals("One time", RecurrenceCalculator.describe(RecurrenceConfig.None, time))
        assertEquals("Every day at 8:30 AM", RecurrenceCalculator.describe(RecurrenceConfig.Daily, time))
        assertEquals("Weekdays at 8:30 AM", RecurrenceCalculator.describe(RecurrenceConfig.Weekdays, time))
        assertEquals("Every Monday at 8:30 AM",
            RecurrenceCalculator.describe(RecurrenceConfig.Weekly(setOf(DayOfWeek.MONDAY)), time))
        assertTrue(RecurrenceCalculator.describe(RecurrenceConfig.Monthly(1), time).contains("1st"))
        assertTrue(RecurrenceCalculator.describe(RecurrenceConfig.Monthly(2), time).contains("2nd"))
        assertTrue(RecurrenceCalculator.describe(RecurrenceConfig.Monthly(3), time).contains("3rd"))
        assertTrue(RecurrenceCalculator.describe(RecurrenceConfig.Monthly(4), time).contains("4th"))
        assertTrue(RecurrenceCalculator.describe(RecurrenceConfig.Monthly(11), time).contains("11th"))
        assertTrue(RecurrenceCalculator.describe(RecurrenceConfig.Monthly(21), time).contains("21st"))
    }
}
