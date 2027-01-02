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
 * The approved design prints Egyptian Arabic-Indic digits (٦٠ ج.م, ٢:٣٠), so on an Arabic screen every number the
 * app prints goes through here. One switch: flip ARABIC_INDIC to false and the whole app prints Latin digits again.
 */
private const val ARABIC_INDIC = true

private fun digits(text: String, decimalMark: Boolean = false): String {
    if (!ARABIC_INDIC || !languageIsArabic()) return text
    val out = StringBuilder(text.length)
    for (c in text) out.append(
        when {
            c in '0'..'9' -> '\u0660' + (c - '0')
            // Arabic has its own decimal separator. Without it a Latin dot between Arabic-Indic digits is swallowed
            // by the bidi run and 25.00 reads as 2500, which is a hundred times the price.
            decimalMark && c == '.' -> '\u066B'
            else -> c
        },
    )
    return out.toString()
}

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
    bidi(digits(pattern("d MMM yyyy, HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(iso))))
} catch (e: Exception) {
    bidi(digits(iso.take(16).replace('T', ' ')))
}

/** A day on its own, for dates without a time: "4 يناير 2027". */
fun formatDay(date: java.time.LocalDate): String = bidi(digits(pattern("d MMMM yyyy").format(date)))

/** A whole number with Latin digits, whatever the interface language is. */
fun latin(value: Long): String = digits(String.format(LATIN, "%d", value))
fun latin(value: Int): String = digits(String.format(LATIN, "%d", value))

/** A decimal with Latin digits and a point, to the number of places asked for, without trailing zeros. */
fun latin(value: Double, decimals: Int = 2): String =
    digits(java.math.BigDecimal(value).setScale(decimals, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString(), decimalMark = true)

/** A number already written as text, its digits made Latin. */
fun latin(value: String): String = digits(value, decimalMark = true)

/** Money as people read it: two decimals, Latin digits. The server sends four; nobody wants to see them. */
fun money(amount: String): String = digits(plainMoney(amount), decimalMark = true)

/** The amount with two decimals and a Latin point, before any digit or separator conversion. */
private fun plainMoney(amount: String): String = try {
    java.math.BigDecimal(amount.trim()).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
} catch (e: Exception) {
    amount
}

/** Money the way the design prints it: no trailing zeros, so 60.00 reads ٦٠ and 95.50 stays ٩٥٫٥٠. */
fun moneyShort(amount: String): String {
    val full = plainMoney(amount)
    return digits(if (full.endsWith(".00")) full.dropLast(3) else full, decimalMark = true)
}

/** Marks a mixed string so the bidi algorithm keeps its pieces in the order they were written. */
fun bidi(text: String): String = "\u2068" + text + "\u2069"

/** A clock time today, in the reader's digits: "١:٣٠ م". Used by the delivery-time chips. */
fun clockOf(instant: Instant): String = digits(DateTimeFormatter.ofPattern("h:mm a", if (languageIsArabic()) ARABIC else LATIN).withZone(ZoneId.systemDefault()).format(instant))

/**
 * Just the time of day, for chat bubbles. The phone's own locale is not the app's language: an English phone running the
 * Arabic app printed "1:30 PM" inside an Arabic sentence, so the same formatter as every other clock is used here.
 */
fun formatTime(iso: String): String = try {
    clockOf(Instant.parse(iso))
} catch (e: Exception) {
    iso.take(16).takeLast(5)
}

/** A number typed or sent as text, printed the way every other number on the screen is printed. */
fun numberText(text: String): String = digits(text, decimalMark = true)

/**
 * Reads what a person typed back to Latin digits. A field on the Arabic screen shows ٢٥٫٠٠, and the code behind it
 * still needs 25.00 to send. Without this the number silently becomes null and the save button never lights up.
 */
fun toLatinDigits(text: String): String {
    if (text.isEmpty()) return text
    val out = StringBuilder(text.length)
    for (c in text) out.append(
        when (c) {
            in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
            '\u066B', '\u060C' -> '.'
            else -> c
        },
    )
    return out.toString()
}

/** Reads a number a person typed, whether the phone's keyboard gave Latin digits or Arabic-Indic ones. */
fun parseNumber(text: String): Double? {
    val latinText = buildString {
        for (c in text.trim()) append(
            when (c) {
                in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
                '\u066B', '\u060C', ',' -> '.'
                else -> c
            },
        )
    }
    return latinText.toDoubleOrNull()
}
