package com.app.mealflow.feature.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.NotificationDto
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** The bell with the unread count; it refreshes itself while the screen is open. */
@Composable
fun NotificationBell(container: AppContainer, onClick: () -> Unit) {
    var count by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            try {
                count = container.notifications.unread()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // offline or not an employee: keep the last known value
            }
            delay(20_000)
        }
    }
    IconButton(onClick = onClick) {
        BadgedBox(badge = { if (count > 0) Badge { Text(if (count > 99) "99+" else count.toString()) } }) {
            Icon(Icons.Default.Notifications, contentDescription = stringResource(R.string.notifications_title))
        }
    }
}

@Composable
fun NotificationsScreen(container: AppContainer, onBack: () -> Unit, onOpenTarget: (type: String?, id: String?) -> Unit) {
    val vm = rememberLoader("notifications") { container.notifications.list() }
    LaunchedEffect(Unit) { while (true) { delay(15_000); vm.load() } }
    val actions = rememberActions()

    ScreenScaffold(
        title = stringResource(R.string.notifications_title),
        onBack = onBack,
        actions = { TextButton(onClick = { actions.run(onSuccess = vm::load) { container.notifications.markAllRead() } }) { Text(stringResource(R.string.mark_all_read)) } },
    ) { padding ->
        StateContent(vm, Modifier.padding(padding)) { list ->
            if (list.isEmpty()) EmptyView(stringResource(R.string.notifications_empty))
            else LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
                items(list, key = { it.id }) { n ->
                    NotificationRow(n, onClick = {
                        actions.run(onSuccess = { onOpenTarget(n.targetType, n.targetId) }) { if (!n.read) container.notifications.markRead(n.id) }
                    })
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(n: NotificationDto, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(top = 6.dp).size(10.dp).background(if (n.read) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.primary, CircleShape))
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            // The server writes the sentence in both languages, but the figures inside it are Latin: on an Arabic screen
            // they are printed the way every other number on the screen is printed.
            Text(com.app.mealflow.core.ui.numberText(n.title), style = MaterialTheme.typography.titleSmall, fontWeight = if (n.read) FontWeight.Normal else FontWeight.Bold)
            if (n.body.isNotBlank()) Text(com.app.mealflow.core.ui.numberText(n.body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatInstant(n.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
