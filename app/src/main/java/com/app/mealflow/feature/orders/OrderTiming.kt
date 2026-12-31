package com.app.mealflow.feature.orders

import com.app.mealflow.core.network.OrderDto
import java.time.Instant

/**
 * When an order stops being the person's to change.
 *
 * The rule the owner settled: once the kitchen has started preparing, the app offers no cancel and no edit at all, and
 * the person settles it with the restaurant himself. Before preparation, cancelling is free. So an order is changeable
 * while it is submitted or accepted and the clock is before the cutoff, where the cutoff is pickup time minus the
 * restaurant's preparation time. The server is the authority (it knows the kitchen's clock and can close the window
 * earlier), so its canCancel/canEdit win whenever it sends them; everything here is the fallback.
 */
object OrderTiming {

    fun cutoff(order: OrderDto): Instant? {
        order.cancellationCutoffAt?.let { iso -> runCatching { Instant.parse(iso) }.getOrNull()?.let { return it } }
        val pickup = order.scheduledFor?.let { iso -> runCatching { Instant.parse(iso) }.getOrNull() } ?: return null
        val prep = order.prepMinutes ?: return null
        return pickup.minusSeconds(prep * 60L)
    }

    /** Changeable only before preparation starts: once it is PREPARING the app offers nothing to change. */
    fun isOpen(order: OrderDto): Boolean = order.status in setOf("SUBMITTED", "ACCEPTED")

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
