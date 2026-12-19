package com.app.mealflow.feature.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.ChatMessageDto
import com.app.mealflow.core.network.GroupOrderDto
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.formatTime
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** The conversation of a shared order: what people type, and what happens to the order (joined, items changed, confirmed, status). */
@Composable
fun GroupChatScreen(groupId: String, container: AppContainer, onBack: () -> Unit) {
    val vm = rememberLoader("chat-group-$groupId") { container.groups.get(groupId) }
    ScreenScaffold(title = stringResource(R.string.chat_title), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { group -> ChatBody(group, container) }
    }
}

@Composable
private fun ChatBody(group: GroupOrderDto, container: AppContainer) {
    val messages = remember(group.id) { mutableStateListOf<ChatMessageDto>() }
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val actions = rememberActions()
    val toast = toastOf()
    val nudgeText = stringResource(R.string.nudge_sent)

    // Poll for what is new every few seconds (push notifications bring people here, this keeps the open chat live).
    LaunchedEffect(group.id) {
        while (true) {
            try {
                val fresh = container.groups.messages(group.id, messages.lastOrNull()?.createdAt)
                fresh.filter { f -> messages.none { it.id == f.id } }.forEach { messages.add(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // temporary network problem: try again at the next tick
            }
            delay(4_000)
        }
    }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex) }

    val othersWithoutItems = group.members.any { it.employeeId != group.me && it.lines.isEmpty() }
    Column(Modifier.fillMaxSize()) {
        if (group.canAddItems && othersWithoutItems) {
            TextButton(onClick = { actions.run(onSuccess = { toast(nudgeText) }) { container.groups.nudge(group.id) } }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ask_to_add_items))
            }
        }
        LazyColumn(Modifier.weight(1f), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(messages, key = { it.id }) { m ->
                if (m.kind == "TEXT") Bubble(m, mine = m.senderId == group.me) else SystemLine(m)
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input, onValueChange = { input = it.take(500) }, placeholder = { Text(stringResource(R.string.chat_hint)) },
                modifier = Modifier.weight(1f), maxLines = 4,
            )
            IconButton(
                enabled = input.isNotBlank(),
                onClick = {
                    val text = input.trim()
                    input = ""
                    actions.run { messages.add(container.groups.sendMessage(group.id, text)) }
                },
            ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.chat_send)) }
        }
    }
}

@Composable
private fun Bubble(m: ChatMessageDto, mine: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 280.dp),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!mine) Text(m.senderName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(m.text.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                Text(formatTime(m.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.End))
            }
        }
    }
}

/** Events of the order, worded in the reader's language. */
@Composable
private fun SystemLine(m: ChatMessageDto) {
    val text = when (m.kind) {
        "JOINED" -> stringResource(R.string.chat_joined, m.senderName)
        "INVITED" -> stringResource(R.string.chat_invited, m.senderName, m.payload.orEmpty())
        "ITEMS_CHANGED" -> stringResource(R.string.chat_items_changed, m.senderName, m.payload.orEmpty())
        "CONFIRMED" -> stringResource(R.string.chat_confirmed, m.senderName)
        "NUDGE" -> stringResource(R.string.chat_nudge, m.senderName)
        "CANCELLED" -> stringResource(R.string.chat_cancelled, m.senderName)
        "STATUS" -> stringResource(R.string.chat_status, statusLabel(m.status.orEmpty()))
        "CALL_NOTE" -> stringResource(R.string.chat_call_note, m.senderName, outcomeText(androidx.compose.ui.platform.LocalContext.current, m.status, m.payload?.toIntOrNull()))
        else -> m.text.orEmpty()
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 2.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelMedium, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
