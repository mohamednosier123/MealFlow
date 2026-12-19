package com.app.mealflow.feature.notifications

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.app.mealflow.AppContainer
import com.app.mealflow.core.push.Alerts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Shows new notifications as phone alerts (with their buttons) while the app is running, so notifications reach the phone even before
 * Firebase is configured. With Firebase, closed-app delivery comes from push; both use the same alert id so nothing shows twice.
 */
@Composable
fun LocalAlerts(container: AppContainer) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val shown = mutableSetOf<String>()
        var first = true
        while (true) {
            try {
                val unread = container.notifications.list().filter { !it.read }
                if (first) {
                    shown.addAll(unread.map { it.id })          // what was already waiting when the app opened is not turned into alerts
                    first = false
                } else {
                    unread.filter { shown.add(it.id) }.forEach {
                        Alerts.show(context, it.id, it.type, it.title, it.body, it.targetType.orEmpty(), it.targetId.orEmpty())
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // offline: try again at the next tick
            }
            delay(15_000)
        }
    }
}
