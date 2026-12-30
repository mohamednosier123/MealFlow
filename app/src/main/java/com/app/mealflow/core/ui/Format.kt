package com.app.mealflow.core.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Every number and date the app shows goes through this file. Two rules, and they are the whole reason it exists:
 * digits are always Latin (an Arabic screen prints 25.00, not ٢٥٫٠٠), and any string that mixes Arabic with Latin
 * letters or digits is wrapped in bidi isolates so the two runs cannot swap places.
 */
private val LATIN = java.util.Locale.forLanguageTag("en")

/**
 * A fixed date-time pattern rather than a localized one: the same shape in both languages, and the month name in the
 * language the app is running in. Digits stay Latin either way, so an Arabic screen reads "4 يناير 2027, 14:05".
 */
private val ARABIC = java.util.Locale.forLanguageTag("ar-EG")

private fun pattern(format: String): DateTimeFormatter {
    val locale = if (languageIsArabic()) ARABIC else LATIN
    return DateTimeFormatter.ofPattern(format, locale).withDecimalStyle(java.time.format.DecimalStyle.of(LATIN))
}

/** ISO instant from the server, shown in the device time zone with Latin digits. */
fun formatInstant(iso: String): String = try {
    // isolated, so an Arabic line cannot reorder the day, the month and the hour around it
    bidi(pattern("d MMM yyyy, HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(iso)))
} catch (e: Exception) {
    bidi(iso.take(16).replace('T', ' '))
}

/** A day on its own, for dates without a time: "4 يناير 2027". */
fun formatDay(date: java.time.LocalDate): String = bidi(pattern("d MMMM yyyy").format(date))

/** A whole number with Latin digits, whatever the interface language is. */
fun latin(value: Long): String = String.format(LATIN, "%d", value)
fun latin(value: Int): String = String.format(LATIN, "%d", value)

/** Money as people read it: two decimals, Latin digits. The server sends four; nobody wants to see them. */
fun money(amount: String): String = try {
    java.math.BigDecimal(amount.trim()).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
} catch (e: Exception) {
    amount
}

/** Marks a mixed string so the bidi algorithm keeps its pieces in the order they were written. */
fun bidi(text: String): String = "\u2068" + text + "\u2069"

private val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

/** Just the time of day, for chat bubbles. */
fun formatTime(iso: String): String = try {
    timeFormatter.withZone(ZoneId.systemDefault()).format(Instant.parse(iso))
} catch (e: Exception) {
    iso.take(16).takeLast(5)
}
