package com.app.mealflow.core.reminders

import android.content.Context
import com.app.mealflow.core.network.OfficeCreditDto
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * The two nudges a debt between an employee and the office boy needs, scheduled on the phone that cares about them:
 * the employee is reminded the day before it is due, and the office boy is reminded the morning after it is late.
 *
 * Both are scheduled from the screen that shows the debt, because that is when the app knows about it. If the debt is
 * settled first, [cancel] removes the reminder.
 */
object CreditReminders {

    fun scheduleForEmployee(context: Context, rows: List<OfficeCreditDto>, zone: ZoneId = ZoneId.systemDefault()) {
        rows.filter { it.status == "DUE" }.forEach { row ->
            val due = parse(row.dueDate) ?: return@forEach
            val fireAt = due.minusDays(1).atTime(LocalTime.of(9, 0)).atZone(zone).toInstant()
            Reminders.schedule(
                context, "credit-employee-${row.id}", fireAt,
                "A payment to the office boy is due tomorrow", "عليك دفعة للأوفيس بوي بكرة",
                row.amount.toString() + " EGP", row.amount.toString() + " جنيه",
            )
        }
    }

    fun scheduleForProvider(context: Context, rows: List<OfficeCreditDto>, zone: ZoneId = ZoneId.systemDefault()) {
        rows.filter { it.status == "DUE" }.forEach { row ->
            val due = parse(row.dueDate) ?: return@forEach
            val fireAt = due.plusDays(1).atTime(LocalTime.of(9, 0)).atZone(zone).toInstant()
            Reminders.schedule(
                context, "credit-provider-${row.id}", fireAt,
                "An employee is late paying you", "موظف متأخر في السداد",
                row.employeeName + " · " + row.amount + " EGP", row.employeeName + " · " + row.amount + " جنيه",
            )
        }
    }

    fun cancel(context: Context, creditId: String) {
        Reminders.cancel(context, "credit-employee-$creditId")
        Reminders.cancel(context, "credit-provider-$creditId")
    }

    private fun parse(date: String?): LocalDate? = date?.takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
}
