package com.app.mealflow.feature.orders

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.CallDto
import com.app.mealflow.core.ui.Divider
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf
import com.app.mealflow.core.voice.modeLabel
import com.app.mealflow.core.voice.rememberVoiceInput

fun outcomeRes(outcome: String?): Int = when (outcome) {
    "CONFIRMED" -> R.string.outcome_CONFIRMED
    "REFUSED" -> R.string.outcome_REFUSED
    "DELAYED" -> R.string.outcome_DELAYED
    "CHANGED" -> R.string.outcome_CHANGED
    "ON_THE_WAY" -> R.string.outcome_ON_THE_WAY
    "DELIVERED" -> R.string.outcome_DELIVERED
    else -> R.string.outcome_UNKNOWN
}

/** "The vendor confirmed - about 20 minutes". */
fun outcomeText(context: Context, outcome: String?, eta: Int?): String =
    context.getString(outcomeRes(outcome)) + (if (eta != null) " - " + context.getString(R.string.eta_minutes, eta) else "")

/**
 * After an order is placed: wait for the vendor, or speed things up by calling the restaurant (normal phone call) or through the app.
 * Afterwards the person tells what the vendor said (typed or spoken, Arabic or English) and the assistant records it on the order.
 */
@Composable
fun ContactVendorCard(container: AppContainer, kind: String, targetId: String, vendorName: String, active: Boolean) {
    val vm = rememberLoader("calls-$kind-$targetId") { container.calls.list(kind, targetId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = rememberActions()
    val toast = toastOf()
    val context = LocalContext.current
    var noteFor by remember { mutableStateOf<CallDto?>(null) }
    var waiting by androidx.compose.runtime.saveable.rememberSaveable(targetId) { mutableStateOf(false) }
    val opening = stringResource(R.string.call_opening)
    val calls = (state as? UiState.Success)?.data.orEmpty()

    SectionCard {
        Text(stringResource(R.string.contact_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(vendorName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        calls.firstOrNull { it.etaMinutes != null }?.let {
            Text(outcomeText(context, it.outcome, it.etaMinutes), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
        }
        if (active) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (waiting) {
                    androidx.compose.material3.Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(stringResource(R.string.contact_waiting), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = { waiting = false }) { Text(stringResource(R.string.cancel)) }
                        }
                    }
                } else OutlinedButton(onClick = { waiting = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.contact_wait)) }
                Button(
                    onClick = {
                        actions.run(onSuccess = vm::load) {
                            val call = container.calls.start(kind, targetId, "PHONE")
                            noteFor = call
                            toast(opening)
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + call.vendorPhone.orEmpty())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))   // the phone itself makes the call
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.contact_phone)) }
                androidx.compose.material3.FilledTonalButton(
                    onClick = {
                        actions.run(onSuccess = vm::load) {
                            val call = container.calls.start(kind, targetId, "APP")
                            noteFor = call
                            toast(opening)
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(call.roomUrl.orEmpty())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))     // the call room; the vendor is notified to join it
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.contact_app)) }
            }
        }
        if (calls.isNotEmpty()) {
            Divider()
            Text(stringResource(R.string.call_history), style = MaterialTheme.typography.labelLarge)
            calls.take(3).forEach { c ->
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(if (c.outcome == null) c.channel else outcomeText(context, c.outcome, c.etaMinutes), style = MaterialTheme.typography.bodyMedium)
                        Text(formatInstant(c.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (c.outcome == null) TextButton(onClick = { noteFor = c }) { Text(stringResource(R.string.call_note_add)) }
                }
            }
        }
    }

    noteFor?.let { call -> CallNoteDialog(container, call, onDone = { noteFor = null; vm.load() }) }
}

@Composable
private fun CallNoteDialog(container: AppContainer, call: CallDto, onDone: () -> Unit) {
    var note by remember { mutableStateOf("") }
    val actions = rememberActions()
    val toast = toastOf()
    val context = LocalContext.current
    val voice = rememberVoiceInput { heard -> note = (note + " " + heard).trim() }

    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.call_note_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = if (voice.listening && voice.partial.isNotBlank()) voice.partial else note, onValueChange = { note = it.take(1000) },
                    placeholder = { Text(stringResource(if (voice.listening) R.string.voice_listening else R.string.call_note_hint)) }, minLines = 3, modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = voice.cycleMode) { Text(voice.modeLabel(), style = MaterialTheme.typography.labelMedium) }
                    IconButton(onClick = { if (voice.listening) voice.stop() else voice.start() }) {
                        Icon(Icons.Default.Mic, contentDescription = stringResource(R.string.assistant_voice),
                            tint = if (voice.listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = note.isNotBlank(),
                onClick = {
                    actions.run(onSuccess = onDone) {
                        val understood = container.calls.analyze(call.id, note)
                        toast(context.getString(R.string.call_note_understood, outcomeText(context, understood.outcome, understood.etaMinutes)))
                    }
                },
            ) { Text(stringResource(R.string.call_note_save)) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.cancel)) } },
    )
}
