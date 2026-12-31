package com.app.mealflow.feature.orders

import com.app.mealflow.core.network.OrderDto
import java.time.Instant

/**
 * When an order stops being the person's to change.
 *
 * The rule the owner settled: the cutoff is the clock, pickup time minus the restaurant's preparation time, and the
 * kitchen starting early does not close it. The server is the authority (it knows the kitchen's clock and can move the
 * cutoff for its own reasons), so its answer wins whenever it sends one; the two-field calculation below is only the
 * fallback for a server that has not sent it yet.
 */
object OrderTiming {

    fun cutoff(order: OrderDto): Instant? {
        order.cancellationCutoffAt?.let { iso -> runCatching { Instant.parse(iso) }.getOrNull()?.let { return it } }
        val pickup = order.scheduledFor?.let { iso -> runCatching { Instant.parse(iso) }.getOrNull() } ?: return null
        val prep = order.prepMinutes ?: return null
        return pickup.minusSeconds(prep * 60L)
    }

    /** Only an order that is still with the kitchen can be changed at all. */
    fun isOpen(order: OrderDto): Boolean = order.status in setOf("SUBMITTED", "ACCEPTED", "PREPARING")

    fun canCancel(order: OrderDto, now: Instant = Instant.now()): Boolean {
        order.canCancel?.let { return it }
        if (!isOpen(order)) return false
        val cutoff = cutoff(order) ?: return order.status == "SUBMITTED"
        return now.isBefore(cutoff)
    }

    fun canEdit(order: OrderDto, now: Instant = Instant.now()): Boolean {
        order.canEdit?.let { return it }
        if (!isOpen(order)) return false
        val cutoff = cutoff(order) ?: return order.status == "SUBMITTED"
        return now.isBefore(cutoff)
    }
}
