package com.app.mealflow.core.push

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.app.mealflow.MealFlowApp
import com.app.mealflow.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Runs the buttons of a phone alert: accept / reject an order, send a typed reply to a chat. */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as MealFlowApp).container
        val action = intent.getStringExtra(EXTRA_ACTION).orEmpty()
        val kind = intent.getStringExtra(EXTRA_KIND).orEmpty()
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        val notification = intent.getIntExtra(EXTRA_NOTIFICATION, 0)
        val reply = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_REPLY)?.toString().orEmpty()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    "ACCEPT", "REJECT" -> {
                        val verb = if (action == "ACCEPT") "accept" else "reject"
                        if (kind == "VENDOR_GROUP") container.groups.action(id, verb) else container.orders.action(id, verb)
                    }
                    "REPLY" -> if (reply.isNotBlank()) container.groups.sendMessage(id, reply)
                }
                Alerts.cancel(context, notification)
            } catch (e: Exception) {
                Alerts.simple(context, notification, context.getString(R.string.notif_action_failed))
            } finally {
                pending.finish()
            }
        }
    }
}
