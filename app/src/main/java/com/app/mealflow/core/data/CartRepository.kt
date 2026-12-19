package com.app.mealflow.core.data

import com.app.mealflow.core.network.MenuItemDto
import com.app.mealflow.core.network.VendorDto
import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** optionIds are the chosen sizes/add-ons; optionsLabel is only for display. The server prices them. Defaults keep carts saved by older versions readable. */
@Serializable data class CartLine(val item: MenuItemDto, val quantity: Int, val optionIds: List<String> = emptyList(), val optionsLabel: String? = null) {
    val key: String get() = if (optionIds.isEmpty()) item.id else item.id + "|" + optionIds.sorted().joinToString(",")
}

@Serializable data class CartState(val vendor: VendorDto? = null, val lines: List<CartLine> = emptyList()) {
    val count: Int get() = lines.sumOf { it.quantity }
    /** All lines of this item, whatever options they carry. */
    fun quantityOf(itemId: String): Int = lines.filter { it.item.id == itemId }.sumOf { it.quantity }
}

/** The cart holds only ids and quantities. Prices always come from the server quote, never from this class. */
class CartRepository(context: Context) {
    private val preferences=context.getSharedPreferences("mealflow_cart",Context.MODE_PRIVATE)
    private val json=Json { ignoreUnknownKeys=true }
    private val _state = MutableStateFlow(
        preferences.getString("cart_json",null)?.let { runCatching { json.decodeFromString(CartState.serializer(),it) }.getOrNull() } ?: CartState()
    )
    val state: StateFlow<CartState> = _state.asStateFlow()

    /** Returns false when the cart belongs to another vendor; the caller decides whether to replace it. */
    fun add(vendor: VendorDto, item: MenuItemDto): Boolean {
        val current = _state.value
        if (current.vendor != null && current.vendor.id != vendor.id && current.lines.isNotEmpty()) return false
        setQuantity(vendor, item, current.quantityOf(item.id) + 1)
        return true
    }

    fun replaceWith(vendor: VendorDto, item: MenuItemDto, optionIds: List<String> = emptyList(), optionsLabel: String? = null) {
        _state.value = CartState(vendor, listOf(CartLine(item, 1, optionIds, optionsLabel)))
        persist()
    }

    /** Adds one of this item with these options (the same options merge into one line). Returns false when the cart belongs to another vendor. */
    fun addWithOptions(vendor: VendorDto, item: MenuItemDto, optionIds: List<String>, optionsLabel: String?): Boolean {
        val current = _state.value
        if (current.vendor != null && current.vendor.id != vendor.id && current.lines.isNotEmpty()) return false
        val probe = CartLine(item, 1, optionIds, optionsLabel)
        val existing = current.lines.firstOrNull { it.key == probe.key }
        setLine(vendor, probe, (existing?.quantity ?: 0) + 1)
        return true
    }

    /** Sets the quantity of exactly this line (0 removes it). */
    fun setLine(vendor: VendorDto, line: CartLine, quantity: Int) {
        _state.update { cart ->
            val others = cart.lines.filter { it.key != line.key }
            val lines = if (quantity <= 0) others else others + line.copy(quantity = quantity.coerceAtMost(50))
            if (lines.isEmpty()) CartState() else CartState(vendor, lines.sortedBy { it.item.name })
        }
        persist()
    }

    /** The menu's minus button: takes one off the most recently added line of this item. */
    fun decrementItem(vendor: VendorDto, item: MenuItemDto) {
        val line = _state.value.lines.lastOrNull { it.item.id == item.id } ?: return
        setLine(vendor, line, line.quantity - 1)
    }

    fun setQuantity(vendor: VendorDto, item: MenuItemDto, quantity: Int) {
        _state.update { cart ->
            val others = cart.lines.filter { it.key != item.id }       // only the plain (no options) line of this item
            val lines = if (quantity <= 0) others else others + CartLine(item, quantity.coerceAtMost(50))
            if (lines.isEmpty()) CartState() else CartState(vendor, lines.sortedBy { it.item.name })
        }
        persist()
    }

    fun clear() { _state.value = CartState(); persist() }

    private fun persist() {
        preferences.edit().putString("cart_json",json.encodeToString(CartState.serializer(),_state.value)).apply()
    }
}
