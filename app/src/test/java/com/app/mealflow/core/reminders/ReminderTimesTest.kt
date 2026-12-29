package com.app.mealflow.core.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** The offsets are the part nobody notices until a reminder arrives at the wrong hour, so they are tested directly. */
class ReminderTimesTest {

    private val zone: ZoneId = ZoneId.of("Africa/Cairo")

    @Test
    fun `a buffet booked a week ahead gets the day before and the morning of`() {
        val now = Instant.parse("2026-12-29T10:00:00Z")
        val startsAt = Instant.parse("2027-01-07T15:00:00Z")           // 17:00 in Cairo

        val times = ReminderTimes.forBuffet(startsAt, now, zone)

        assertEquals(2, times.size)
        assertEquals(startsAt.minusSeconds(24 * 3600), times[0])
        assertEquals("2027-01-07T07:00:00Z", times[1].toString())      // 09:00 Cairo on the day
    }

    @Test
    fun `a buffet booked for this afternoon gets two hours before, not a morning that has passed`() {
        val now = Instant.parse("2026-12-29T10:00:00Z")                // 12:00 Cairo
        val startsAt = Instant.parse("2026-12-29T13:00:00Z")           // 15:00 Cairo

        val times = ReminderTimes.forBuffet(startsAt, now, zone)

        assertEquals(listOf(startsAt.minusSeconds(2 * 3600)), times)
    }

    @Test
    fun `nothing is scheduled for a buffet that already started`() {
        val now = Instant.parse("2026-12-29T10:00:00Z")
        val startsAt = Instant.parse("2026-12-29T09:00:00Z")

        assertTrue(ReminderTimes.forBuffet(startsAt, now, zone).isEmpty())
    }

    @Test
    fun `a scheduled order is reminded an hour before the chosen time`() {
        val now = Instant.parse("2026-12-29T10:00:00Z")
        val dueAt = Instant.parse("2026-12-29T12:00:00Z")

        assertEquals(Instant.parse("2026-12-29T11:00:00Z"), ReminderTimes.forScheduledOrder(dueAt, now))
    }

    @Test
    fun `an order due in less than an hour is not reminded`() {
        val now = Instant.parse("2026-12-29T10:00:00Z")
        val dueAt = Instant.parse("2026-12-29T10:30:00Z")

        assertNull(ReminderTimes.forScheduledOrder(dueAt, now))
    }

    @Test
    fun `the morning nudge uses the app zone, not the device default`() {
        val now = Instant.parse("2026-12-28T00:00:00Z")
        val startsAt = Instant.parse("2026-12-30T12:00:00Z")

        val times = ReminderTimes.forBuffet(startsAt, now, zone, LocalTime.of(8, 30))

        assertEquals("2026-12-30T06:30:00Z", times[1].toString())
    }
}
