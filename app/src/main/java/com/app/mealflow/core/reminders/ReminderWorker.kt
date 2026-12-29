package com.app.mealflow.core.reminders

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.app.mealflow.core.push.Alerts
import com.app.mealflow.core.ui.tx

/**
 * Fires at the moment a reminder was scheduled for and puts it on the phone. It carries both wordings and picks the one
 * the app is set to right now, not the one it was set to when the reminder was booked.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val id = inputData.getString(KEY_ID).orEmpty()
        val title = tx(inputData.getString(KEY_TITLE_EN).orEmpty(), inputData.getString(KEY_TITLE_AR).orEmpty())
        val body = tx(inputData.getString(KEY_BODY_EN).orEmpty(), inputData.getString(KEY_BODY_AR).orEmpty())
        if (title.isNotBlank()) Alerts.simple(applicationContext, id.hashCode(), if (body.isBlank()) title else "$title\n$body")
        Reminders.forget(applicationContext, id)
        return Result.success()
    }

    companion object {
        const val KEY_ID = "reminder.id"
        const val KEY_TITLE_EN = "reminder.title.en"
        const val KEY_TITLE_AR = "reminder.title.ar"
        const val KEY_BODY_EN = "reminder.body.en"
        const val KEY_BODY_AR = "reminder.body.ar"
    }
}
