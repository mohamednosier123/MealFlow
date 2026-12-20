package com.app.mealflow.feature.orders

import com.app.mealflow.core.network.GroupSummaryDto
import com.app.mealflow.core.network.OrderDto
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class OrderKind { ALL, ALONE, SHARED }

enum class OrderPeriod { ANY, TODAY, WEEK, MONTH, CUSTOM }

/**
 * What the person typed and chose on the orders screen. Pure logic (no screen code), so it is easy to test.
 * A "shared" order is a shared (group) order, or one of my own orders that I shared; "alone" is everything else.
 */
data class OrderFilter(
    val query: String = "",
    val kind: OrderKind = OrderKind.ALL,
    val period: OrderPeriod = OrderPeriod.ANY,
    val from: String = "",   // yyyy-MM-dd, used with OrderPeriod.CUSTOM
    val to: String = "",
) {
    val isActive: Boolean get() = query.isNotBlank() || kind != OrderKind.ALL || period != OrderPeriod.ANY

    fun matchesOrder(o: OrderDto, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): Boolean {
        val shared = o.status == "SHARED"
        if (kind == OrderKind.ALONE && shared) return false
        if (kind == OrderKind.SHARED && !shared) return false
        if (!inPeriod(o.createdAt, zone, today)) return false
        val text = buildString {
            append(o.vendorName).append(' ').append(o.status).append(' ').append(o.employeeName).append(' ')
            o.lines.forEach { append(it.name).append(' ').append(it.options.orEmpty()).append(' ') }
        }
        return matchesQuery(text)
    }

    fun matchesGroup(g: GroupSummaryDto, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): Boolean {
        if (kind == OrderKind.ALONE) return false
        if (!inPeriod(g.createdAt, zone, today)) return false
        return matchesQuery("${g.title} ${g.vendorName} ${g.organizerName} ${g.status}")
    }

    private fun inPeriod(createdAt: String, zone: ZoneId, today: LocalDate): Boolean {
        if (period == OrderPeriod.ANY) return true
        val day = try { Instant.parse(createdAt).atZone(zone).toLocalDate() } catch (e: Exception) { return true }   // an unreadable date is never hidden
        return when (period) {
            OrderPeriod.ANY -> true
            OrderPeriod.TODAY -> day == today
            OrderPeriod.WEEK -> !day.isBefore(today.minusDays(6))
            OrderPeriod.MONTH -> !day.isBefore(today.minusDays(29))
            OrderPeriod.CUSTOM -> {
                val start = runCatching { LocalDate.parse(from) }.getOrNull()
                val end = runCatching { LocalDate.parse(to) }.getOrNull()
                (start == null || !day.isBefore(start)) && (end == null || !day.isAfter(end))
            }
        }
    }

    /** Every word typed must appear somewhere in the order's text. */
    private fun matchesQuery(text: String): Boolean {
        val words = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val haystack = normalize(text)
        return words.all { haystack.contains(it) }
    }
}

/** Lower case, and Arabic written the same way however it was typed: no diacritics, one alef, ya and ta marbuta spellings joined. */
internal fun normalize(text: String): String = buildString(text.length) {
    for (c in text.lowercase()) {
        when {
            c in '\u064B'..'\u065F' || c == '\u0640' -> {}                 // diacritics and tatweel
            c == 'أ' || c == 'إ' || c == 'آ' -> append('ا')
            c == 'ى' -> append('ي')
            c == 'ة' -> append('ه')
            else -> append(c)
        }
    }
}.trim()
