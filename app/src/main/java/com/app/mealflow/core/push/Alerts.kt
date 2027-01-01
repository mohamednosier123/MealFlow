package com.app.mealflow.core.push

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.app.mealflow.MainActivity
import com.app.mealflow.R

const val EXTRA_ACTION = "mealflow.action"
const val EXTRA_KIND = "mealflow.kind"
const val EXTRA_ID = "mealflow.id"
const val EXTRA_NOTIFICATION = "mealflow.notification"
const val KEY_REPLY = "mealflow.reply"

/**
 * Builds the phone alert for a notification, with buttons you can act on without opening the app:
 * accept / reject a new order (vendor), answer an app call (vendor), reply to a chat message (typed right in the alert).
 */
object Alerts {

    fun show(context: Context, notificationId: String, type: String, title: String, body: String, targetType: String, targetId: String) {
        val code = notificationId.hashCode()      // the same notification arriving twice (push and the app) replaces itself
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_TYPE, targetType)
            putExtra(EXTRA_TARGET_ID, targetId)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification).setColor(0xFF1F5B47.toInt())
            .setContentTitle(title).setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, code, open, immutable()))

        when {
            // A reminder to answer is the same decision as a new order, so it carries the same two buttons.
            (type == "VENDOR_NEW_ORDER" || type == "VENDOR_ORDER_REMINDER") && (targetType == "VENDOR_ORDER" || targetType == "VENDOR_GROUP") -> {
                builder.addAction(0, context.getString(R.string.notif_action_accept), broadcast(context, code, "ACCEPT", targetType, targetId, code))
                builder.addAction(0, context.getString(R.string.notif_action_reject), broadcast(context, code + 1, "REJECT", targetType, targetId, code))
            }
            type == "VENDOR_CALL" -> {
                // answering opens the call room, so this button opens the app (Android does not let a background receiver launch it)
                val answer = Intent(open).putExtra(EXTRA_TARGET_TYPE, "CALL").putExtra(EXTRA_TARGET_ID, targetId)
                builder.addAction(0, context.getString(R.string.notif_action_answer), PendingIntent.getActivity(context, code + 2, answer, immutable()))
            }
            type == "GROUP_MESSAGE" && targetType == "GROUP_CHAT" -> {
                val reply = RemoteInput.Builder(KEY_REPLY).setLabel(context.getString(R.string.notif_action_reply)).build()
                val action = NotificationCompat.Action.Builder(0, context.getString(R.string.notif_action_reply),
                    broadcast(context, code + 3, "REPLY", targetType, targetId, code, mutable = true)).addRemoteInput(reply).build()
                builder.addAction(action)
            }
        }
        post(context, code, builder.build())
    }

    /** A plain alert (for example "the action did not go through"). */
    fun simple(context: Context, id: Int, title: String) {
        post(context, id, NotificationCompat.Builder(context, CHANNEL_ID).setSmallIcon(R.drawable.ic_notification).setColor(0xFF1F5B47.toInt()).setContentTitle(title).setAutoCancel(true).build())
    }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)

    private fun post(context: Context, id: Int, notification: android.app.Notification) {
        try {
            context.getSystemService(NotificationManager::class.java).notify(id, notification)
        } catch (e: SecurityException) {
            // notifications are not allowed on this phone: everything is still in the app's list
        }
    }

    private fun broadcast(context: Context, request: Int, action: String, kind: String, id: String, notification: Int, mutable: Boolean = false): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            putExtra(EXTRA_ACTION, action); putExtra(EXTRA_KIND, kind); putExtra(EXTRA_ID, id); putExtra(EXTRA_NOTIFICATION, notification)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (mutable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, request, intent, flags)
    }

    private fun immutable() = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
}
