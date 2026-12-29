package com.app.mealflow.core.reminders

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Reminders that live on the phone, so they work before push exists. Each one is a piece of work scheduled for its
 * moment: the system keeps it across a reboot and across the app being closed, which is why there is no boot receiver
 * here, and why nothing depends on the server being awake.
 *
 * Every reminder is also written down locally, so the app can list what is coming even when the phone has notifications
 * turned off.
 */
object Reminders {

    private const val PREFS = "mealflow_reminders"

    /** What the in-app list shows: the moment, and both wordings of the line. */
    data class Upcoming(val id: String, val fireAt: Instant, val titleEn: String, val titleAr: String)

    fun schedule(context: Context, id: String, fireAt: Instant, titleEn: String, titleAr: String, bodyEn: String = "", bodyAr: String = "") {
        val delay = Duration.between(Instant.now(), fireAt)
        if (delay.isNegative || delay.isZero) return          // a reminder for a moment that has passed is noise
        val data = workDataOf(
            ReminderWorker.KEY_ID to id,
            ReminderWorker.KEY_TITLE_EN to titleEn,
            ReminderWorker.KEY_TITLE_AR to titleAr,
            ReminderWorker.KEY_BODY_EN to bodyEn,
            ReminderWorker.KEY_BODY_AR to bodyAr,
        )
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay.toMinutes().coerceAtLeast(1), TimeUnit.MINUTES)
            .setInputData(data)
            .addTag(id)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(id, ExistingWorkPolicy.REPLACE, request)
        remember(context, Upcoming(id, fireAt, titleEn, titleAr))
    }

    /** Drops a reminder, for example when the booking behind it is cancelled. */
    fun cancel(context: Context, id: String) {
        WorkManager.getInstance(context).cancelUniqueWork(id)
        forget(context, id)
    }

    /** Everything still ahead of us, soonest first. Anything already past is dropped as it is read. */
    fun upcoming(context: Context): List<Upcoming> {
        val now = Instant.now()
        val all = read(context)
        val ahead = all.filter { it.fireAt.isAfter(now) }
        if (ahead.size != all.size) write(context, ahead)
        return ahead.sortedBy { it.fireAt }
    }

    internal fun forget(context: Context, id: String) = write(context, read(context).filterNot { it.id == id })

    private fun remember(context: Context, reminder: Upcoming) = write(context, read(context).filterNot { it.id == reminder.id } + reminder)

    private fun read(context: Context): List<Upcoming> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("list", "").orEmpty()
            .lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
                val parts = line.split('\u001f')
                if (parts.size < 4) null
                else runCatching { Upcoming(parts[0], Instant.ofEpochMilli(parts[1].toLong()), parts[2], parts[3]) }.getOrNull()
            }.toList()

    private fun write(context: Context, reminders: List<Upcoming>) {
        val text = reminders.joinToString("\n") { "${it.id}\u001f${it.fireAt.toEpochMilli()}\u001f${it.titleEn}\u001f${it.titleAr}" }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("list", text).apply()
    }
}
