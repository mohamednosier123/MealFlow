package com.app.mealflow.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.app.mealflow.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Business time zone: the same one the server uses to evaluate policy windows and recurring orders. */
private val BUSINESS_ZONE: ZoneId = ZoneId.of("Africa/Cairo")

/** Now plus some hours, rounded to the next quarter hour, as an ISO-8601 string with offset: a sensible starting value for a picker. */
fun defaultDateTime(hoursFromNow: Long): String {
    val t = ZonedDateTime.now(BUSINESS_ZONE).plusHours(hoursFromNow)
    val rounded = t.withSecond(0).withNano(0).withMinute((t.minute / 15) * 15)
    return rounded.toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
}

/** A read-only field that opens a picker when tapped; [onClear] shows a clear button when given. */
@Composable
private fun PickerField(text: String, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, onClear: (() -> Unit)?) {
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text, onValueChange = {}, readOnly = true, singleLine = true, label = { Text(label) },
            trailingIcon = {
                if (onClear != null && text.isNotEmpty()) IconButton(onClick = onClear) { Icon(Icons.Filled.Clear, contentDescription = null) }
                else Icon(icon, contentDescription = null)
            },
            modifier = Modifier.fillMaxWidth(),
        )
        // The text field swallows taps when read-only, so a transparent layer on top opens the picker.
        Box(Modifier.matchParentSize().clickable(onClick = onClick))
    }
}

/** A date chosen from a calendar. [value] and the result are yyyy-MM-dd (empty when nothing is chosen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, clearable: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    val date = runCatching { LocalDate.parse(value) }.getOrNull()
    PickerField(
        // The same rule as every other number on an Arabic screen: the digits come from Format, not from the formatter.
        text = com.app.mealflow.core.ui.numberText(date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)).orEmpty()), label = label,
        icon = Icons.Filled.CalendarMonth, onClick = { open = true }, onClear = if (clearable) ({ onChange("") }) else null,
    )
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (date ?: LocalDate.now(BUSINESS_ZONE)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    open = false
                }) { Text(stringResource(R.string.dialog_ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state = state) }
    }
}

/** A clock time chosen from a dial. [value] and the result are HH:mm. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val time = runCatching { LocalTime.parse(value) }.getOrNull()
    PickerField(text = time?.format(DateTimeFormatter.ofPattern("HH:mm")).orEmpty(), label = label, icon = Icons.Filled.AccessTime, onClick = { open = true }, onClear = null)
    if (open) TimeDialog(time ?: LocalTime.NOON, onDismiss = { open = false }) { onChange(it.format(DateTimeFormatter.ofPattern("HH:mm"))); open = false }
}

/**
 * A date and a time: the calendar first, then the dial. [value] and the result are ISO-8601 with the business time zone's offset
 * (what the server expects), or empty when [clearable] and nothing is chosen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, clearable: Boolean = false) {
    var step by remember { mutableStateOf(0) }            // 0 closed, 1 choosing the date, 2 choosing the time
    var pickedDate by remember { mutableStateOf<LocalDate?>(null) }
    val current = runCatching { OffsetDateTime.parse(value).atZoneSameInstant(BUSINESS_ZONE) }.getOrNull()
    PickerField(
        // The phone's locale is not the app's language: the field reads like every other date on the screen.
        text = current?.let { formatDay(it.toLocalDate()) + " · " + clockOf(it.toInstant()) }.orEmpty(), label = label,
        icon = Icons.Filled.CalendarMonth, onClick = { step = 1 }, onClear = if (clearable) ({ onChange("") }) else null,
    )
    if (step == 1) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (current?.toLocalDate() ?: LocalDate.now(BUSINESS_ZONE)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { step = 0 },
            confirmButton = {
                TextButton(onClick = {
                    pickedDate = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    step = if (pickedDate != null) 2 else 0
                }) { Text(stringResource(R.string.dialog_next)) }
            },
            dismissButton = { TextButton(onClick = { step = 0 }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state = state) }
    }
    if (step == 2) {
        TimeDialog(current?.toLocalTime() ?: LocalTime.of(12, 0), onDismiss = { step = 0 }) { time ->
            pickedDate?.let { d -> onChange(ZonedDateTime.of(d, time.withSecond(0).withNano(0), BUSINESS_ZONE).toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)) }
            step = 0
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onDismiss: () -> Unit, onPicked: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onPicked(LocalTime.of(state.hour, state.minute)) }) { Text(stringResource(R.string.dialog_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
