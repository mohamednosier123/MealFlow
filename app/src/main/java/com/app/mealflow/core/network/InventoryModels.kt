package com.app.mealflow.core.network

import kotlinx.serialization.Serializable

/**
 * One stock movement, as the inventory endpoint returns it. The screen shows the type, the quantity and the balance it
 * left behind, plus the reason when there is one. Numbers arrive as JSON numbers from BigDecimal on the server, so they
 * are read as Double and formatted by the UI layer.
 */
@Serializable
data class StockMovementDto(
    val id: String? = null,
    val stockItemId: String? = null,
    val movementType: String = "",
    val quantity: Double = 0.0,
    val balanceAfter: Double = 0.0,
    val reason: String? = null,
    val idempotencyKey: String? = null,
    val createdAt: String? = null,
)
