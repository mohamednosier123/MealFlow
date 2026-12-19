package com.app.mealflow.core.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

/** ISO instant from the server, shown in the device time zone and language. */
fun formatInstant(iso: String): String = try {
    formatter.withZone(ZoneId.systemDefault()).format(Instant.parse(iso))
} catch (e: Exception) {
    iso.take(16).replace('T', ' ')
}

private val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

/** Just the time of day, for chat bubbles. */
fun formatTime(iso: String): String = try {
    timeFormatter.withZone(ZoneId.systemDefault()).format(Instant.parse(iso))
} catch (e: Exception) {
    iso.take(16).takeLast(5)
}
