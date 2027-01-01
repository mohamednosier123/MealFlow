package com.app.mealflow.feature.assistant

import com.app.mealflow.core.ui.localizedName
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.DraftDto
import com.app.mealflow.core.network.userMessage
import com.app.mealflow.core.voice.modeLabel
import com.app.mealflow.core.voice.rememberVoiceInput
import com.app.mealflow.core.ui.Divider
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.toastOf
import java.util.Locale
import kotlinx.coroutines.CancellationException

private data class ChatItem(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val quickReplies: List<String> = emptyList(),
    val draft: DraftDto? = null,
    val placed: Boolean = false,
)

/**
 * Talk or type in Arabic (including Egyptian) or English. The assistant answers from the real menus and the person's own past orders,
 * prepares an order with the exact price, and only the Place order button on its card sends it.
 */
@Composable
fun AssistantScreen(container: AppContainer, onOpenOrder: (String) -> Unit) {
    val context = LocalContext.current
    val actions = rememberActions()
    val toast = toastOf()
    val welcome = stringResource(R.string.assistant_welcome)
    val placedText = stringResource(R.string.draft_placed)
    val voiceMissing = stringResource(R.string.assistant_voice_missing)

    val items = remember { mutableStateListOf<ChatItem>() }
    var nextId by remember { mutableLongStateOf(1L) }
    var input by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var speakReplies by rememberSaveable { mutableStateOf(false) }
    val speak = rememberSpeaker()
    val listState = rememberLazyListState()

    fun add(item: (Long) -> ChatItem) { items.add(item(nextId)); nextId += 1 }

    LaunchedEffect(Unit) {
        try {
            container.assistant.history().forEach { m -> add { ChatItem(it, m.role == "USER", m.text) } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // history is a convenience; the conversation works without it
        }
        if (items.isEmpty()) add { ChatItem(it, fromUser = false, text = welcome) }
    }
    LaunchedEffect(items.size, busy) { if (items.isNotEmpty()) listState.animateScrollToItem(items.lastIndex) }

    fun send(text: String) {
        val message = text.trim()
        if (message.isEmpty() || busy) return
        input = ""
        add { ChatItem(it, fromUser = true, text = message) }
        busy = true
        actions.run(onSuccess = { busy = false }) {
            try {
                val reply = container.assistant.chat(message)
                add { ChatItem(it, fromUser = false, text = reply.text, quickReplies = reply.quickReplies, draft = reply.draft) }
                if (speakReplies) speak(reply.text, reply.language)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                busy = false
                add { ChatItem(it, fromUser = false, text = e.userMessage(context)) }
            }
        }
    }

    val voice = rememberVoiceInput { heard -> send(heard) }

    ScreenScaffold(
        title = stringResource(R.string.assistant_title),
        actions = {
            IconButton(onClick = { actions.run(onSuccess = { items.clear(); add { ChatItem(it, fromUser = false, text = welcome) } }) { container.assistant.clear() } }) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.assistant_clear))
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            // Two settings, each on its own line with its own label: side by side they overlapped and the
            // label of the voice mode was unreadable on a phone.
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.assistant_voice_mode), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    androidx.compose.material3.TextButton(onClick = voice.cycleMode) { Text(voice.modeLabel(), style = MaterialTheme.typography.labelMedium) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.assistant_speak_replies), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = speakReplies, onCheckedChange = { speakReplies = it })
                }
            }
            LazyColumn(Modifier.weight(1f), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { item ->
                    Bubble(item)
                    item.draft?.let { d ->
                        DraftCard(d, placed = item.placed, onConfirm = {
                            actions.run {
                                val confirmed = container.assistant.confirm(d.id)
                                val index = items.indexOfFirst { it.id == item.id }
                                if (index >= 0) items[index] = item.copy(placed = true)
                                toast(placedText)
                                onOpenOrder(confirmed.orderId)
                            }
                        })
                    }
                    if (item.quickReplies.isNotEmpty() && item.id == items.lastOrNull()?.id) {
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item.quickReplies.forEach { q -> AssistChip(onClick = { send(q) }, label = { Text(q) }) }
                        }
                    }
                }
                // A first-timer opens an empty box and has no idea what to type, so the screen offers real examples.
                if (items.size <= 1 && !busy) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                            Text(stringResource(R.string.assistant_examples_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            listOf(
                                stringResource(R.string.assistant_example_1),
                                stringResource(R.string.assistant_example_2),
                                stringResource(R.string.assistant_example_3),
                            ).forEach { example ->
                                androidx.compose.material3.AssistChip(onClick = { send(example) }, label = { Text(example) })
                            }
                        }
                    }
                }
                if (busy) item { Text(stringResource(R.string.assistant_thinking), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = if (voice.listening && voice.partial.isNotBlank()) voice.partial else input,
                    onValueChange = { input = it.take(1000) },
                    placeholder = { Text(stringResource(if (voice.listening) R.string.voice_listening else R.string.assistant_hint)) },
                    modifier = Modifier.weight(1f), maxLines = 4,
                )
                IconButton(onClick = { if (voice.listening) voice.stop() else voice.start() }) {
                    Icon(Icons.Default.Mic, contentDescription = stringResource(R.string.assistant_voice),
                        tint = if (voice.listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(enabled = input.isNotBlank() && !busy, onClick = { send(input) }) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.chat_send))
                }
            }
        }
    }
}

@Composable
private fun Bubble(item: ChatItem) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (item.fromUser) Arrangement.End else Arrangement.Start) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (item.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 300.dp),
        ) { Text(item.text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium) }
    }
}

/** The order the assistant prepared, with the exact price from the server. Nothing is ordered until the button is pressed. */
@Composable
private fun DraftCard(d: DraftDto, placed: Boolean, onConfirm: () -> Unit) {
    SectionCard {
        Text(stringResource(R.string.draft_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        Text(d.vendorName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        d.lines.forEach { LabeledRow("${it.quantity} x ${it.name.localizedName()}", it.unitPrice.label()) }
        Divider()
        LabeledRow(stringResource(R.string.items_total), d.itemsTotal.label())
        LabeledRow(stringResource(R.string.delivery_fee), d.deliveryFee.label())
        LabeledRow(stringResource(R.string.company_subsidy), "- " + d.companySubsidy.label())
        Divider()
        LabeledRow(stringResource(R.string.you_pay), d.employeePays.label(), emphasized = true)
        d.notes.forEach { note -> Text(com.app.mealflow.core.ui.subsidyNoteText(note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Text(stringResource(R.string.assistant_confirm_hint), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        Button(onClick = onConfirm, enabled = !placed, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(stringResource(if (placed) R.string.draft_placed else R.string.place_order))
        }
    }
}

/** Reads a text aloud in the given language (ar or en) with the phone's own voice. */
@Composable
private fun rememberSpeaker(): (String, String) -> Unit {
    val context = LocalContext.current
    var engine by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val created = TextToSpeech(context) { }
        engine = created
        onDispose { created.stop(); created.shutdown() }
    }
    return { text, language ->
        engine?.let {
            it.setLanguage(Locale(language))
            it.speak(text, TextToSpeech.QUEUE_FLUSH, null, "assistant-reply")
        }
    }
}
