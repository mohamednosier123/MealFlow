package com.app.mealflow.feature.quick

import com.app.mealflow.core.ui.tx
import androidx.compose.ui.res.stringResource
import com.app.mealflow.R
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.core.ui.*
import com.app.mealflow.core.ui.Dimens
import com.app.mealflow.core.ui.Spacing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.app.mealflow.core.ui.t

/**
 * Favourite vendors live on the device: a personal shortcut, not company data, so no migration and no endpoint.
 * Quick reorder looks the same items up in the vendor's current menu and fills the cart; the price still comes from the
 * server quote when the cart opens, so this screen never computes money.
 */
class FavouritesStore(context: Context) {
    private val prefs = context.getSharedPreferences("mealflow_favourites", Context.MODE_PRIVATE)
    private val _vendors = MutableStateFlow(prefs.getStringSet("vendor_ids", emptySet())?.toSet() ?: emptySet())
    val vendors: StateFlow<Set<String>> = _vendors.asStateFlow()

    fun toggle(vendorId: String) {
        _vendors.update { current ->
            val next = if (current.contains(vendorId)) current - vendorId else current + vendorId
            prefs.edit().putStringSet("vendor_ids", next).apply()
            next
        }
    }
}

@Composable
fun QuickOrderScreen(container: AppContainer, onBack: () -> Unit, onOpenCart: () -> Unit) {
    val context = LocalContext.current
    val favourites = remember(context) { FavouritesStore(context) }
    val savedIds by favourites.vendors.collectAsStateWithLifecycle()

    val ordersVm = rememberLoader("quick-orders") { container.orders.mine(0, 30) }
    val vendorsVm = rememberLoader("quick-vendors") { container.catalog.vendors() }
    val actions = rememberActions()
    val toast = toastOf()
    var busy by remember { mutableStateOf(false) }

    ScreenScaffold(title = t("Order again", "اطلب تاني"), onBack = onBack, actions = {
        TextButton(onClick = { ordersVm.load(); vendorsVm.load() }) { Text(t("Refresh", "تحديث")) }
    }) { padding ->
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.padding(padding)) {
            item { SectionTitle(stringResource(R.string.quick_favourite_vendors)) }
            item {
                StateContent(vendorsVm) { vendors ->
                    val saved = vendors.filter { savedIds.contains(it.id) }
                    if (saved.isEmpty()) Text(t("Tap the star on a vendor to keep it here.", "دوس على النجمة عند المطعم علشان يفضل هنا."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        saved.forEach { v ->
                            SectionCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(v.displayName(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(tx("delivery ", "التوصيل ") + com.app.mealflow.core.ui.money(v.deliveryFee.amount) + " " + stringResource(com.app.mealflow.R.string.currency_egp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { favourites.toggle(v.id) }) { Icon(Icons.Filled.Star, contentDescription = "Remove from favourites") }
                                }
                            }
                        }
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.quick_all_vendors)) }
            item {
                StateContent(vendorsVm) { vendors ->
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        vendors.forEach { v ->
                            SectionCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(v.displayName(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { favourites.toggle(v.id) }) {
                                        Icon(if (savedIds.contains(v.id)) Icons.Filled.Star else Icons.Outlined.StarBorder, contentDescription = "Toggle favourite")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.quick_past_orders)) }
            item {
                StateContent(ordersVm) { orders ->
                    if (orders.isEmpty()) Text(t("No past orders yet.", "مفيش طلبات سابقة لسه."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        orders.forEach { order ->
                            SectionCard {
                                Text(order.vendorName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(order.lines.joinToString(", ") { "${it.quantity}x ${it.name.localizedName()}" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(tx("you paid ", "دفعت ") + com.app.mealflow.core.ui.money(order.employeePays.amount) + " " + stringResource(com.app.mealflow.R.string.currency_egp), style = MaterialTheme.typography.bodySmall)
                                Button(
                                    onClick = {
                                        busy = true
                                        actions.run(onSuccess = { busy = false; toast(tx("Added to cart", "تمت الإضافة للسلة")); onOpenCart() }) {
                                            val vendor = container.catalog.vendors().firstOrNull { it.id == order.vendorId }
                                                ?: throw IllegalStateException("This vendor is not available any more.")
                                            val menu = container.catalog.menu(order.vendorId)
                                            val itemsById = menu.categories.flatMap { it.items }.associateBy { it.id }
                                            var missing = 0
                                            order.lines.forEach { line ->
                                                val item = itemsById[line.itemId]
                                                if (item == null || !item.available) missing++ else repeat(line.quantity) { container.cart.add(vendor, item) }
                                            }
                                            if (missing > 0) throw IllegalStateException("$missing item(s) are no longer on the menu")
                                        }
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth().height(Dimens.minTouch),
                                ) { Text(if (busy) "Adding..." else "Order this again") }
                            }
                        }
                    }
                }
            }
        }
    }
}
