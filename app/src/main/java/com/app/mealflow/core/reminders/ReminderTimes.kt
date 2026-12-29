package com.app.mealflow.core.reminders

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * When a reminder should fire, kept away from Android so it can be tested: the arithmetic is the part that goes wrong
 * quietly, a reminder an hour early or one that fires for something that already happened.
 *
 * Both rules refuse to schedule anything in the past, and both drop a reminder that would land within a minute of now,
 * because a notification that appears the moment you booked teaches people to ignore notifications.
 */
object ReminderTimes {

    /** A booking nobody should forget: the day before, and again on the morning of the buffet. */
    fun forBuffet(startsAt: Instant, now: Instant, zone: ZoneId, morningOf: LocalTime = LocalTime.of(9, 0)): List<Instant> {
        val dayBefore = startsAt.minus(Duration.ofDays(1))
        val morning = startsAt.atZone(zone).toLocalDate().atTime(morningOf).atZone(zone).toInstant()
        // the morning nudge only when it really is before the buffet and still ahead of us; otherwise two hours before
        val onTheDay = if (morning.isAfter(now) && morning.isBefore(startsAt)) morning else startsAt.minus(Duration.ofHours(2))
        return listOf(dayBefore, onTheDay).filter { it.isAfter(now.plusSeconds(60)) }.distinct()
    }

    /** A scheduled order, pickup or delivery: an hour before the time the person chose, so he can leave. */
    fun forScheduledOrder(dueAt: Instant, now: Instant): Instant? =
        dueAt.minus(Duration.ofHours(1)).takeIf { it.isAfter(now.plusSeconds(60)) }
}
