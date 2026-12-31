package com.app.mealflow.core.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.app.mealflow.MainActivity
import com.app.mealflow.MealFlowApp
import com.app.mealflow.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

const val CHANNEL_ID = "mealflow_orders"
const val EXTRA_TARGET_TYPE = "targetType"
const val EXTRA_TARGET_ID = "targetId"

fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.notifications_channel), NotificationManager.IMPORTANCE_HIGH),
        )
    }
}

/** Shows a phone alert while the app is open (when the app is closed Android shows Firebase's own notification) and handles new tokens. */
class MealFlowMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        (application as MealFlowApp).container.push.send(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        // A message that carries a notification is drawn by Android itself, with the app's own notification icon and
        // sound. Drawing it here as well is what put two identical alerts on the phone, so this only handles data-only
        // messages (the ones that need the accept / reject / reply buttons).
        if (message.notification != null) return
        val data = message.data
        val title = data["title"] ?: message.notification?.title ?: return
        val body = data["body"] ?: message.notification?.body.orEmpty()
        Alerts.show(
            this, data["notificationId"] ?: message.messageId.orEmpty(), data["type"].orEmpty(), title, body,
            data["targetType"].orEmpty(), data["targetId"].orEmpty(),
        )
    }
}
