package com.app.mealflow.feature.restaurants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.MenuItemDto
import com.app.mealflow.core.network.OptionGroupDto
import com.app.mealflow.core.network.VendorDto
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberLoader

private data class PendingAdd(val vendor: VendorDto, val item: MenuItemDto, val optionIds: List<String>, val label: String?)

@Composable
fun MenuScreen(vendorId: String, container: AppContainer, onBack: () -> Unit, onOpenCart: () -> Unit, onOpenGroup: (String) -> Unit) {
    val vm = rememberLoader("menu-$vendorId") { container.catalog.menu(vendorId) }
    val cart by container.cart.state.collectAsStateWithLifecycle()
    var showGroup by remember { mutableStateOf(false) }
    val actions = com.app.mealflow.core.ui.rememberActions()
    var conflict by remember { mutableStateOf<PendingAdd?>(null) }
    var choosing by remember { mutableStateOf<Triple<VendorDto, MenuItemDto, List<OptionGroupDto>>?>(null) }
    val optionCache = remember { mutableMapOf<String, List<OptionGroupDto>>() }

    ScreenScaffold(
        title = stringResource(R.string.restaurants_title),
        onBack = onBack,
        actions = { CartAction(cart.count, onOpenCart) },
        bottomBar = {
            if (cart.count > 0) {
                Button(onClick = onOpenCart, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text(stringResource(R.string.view_cart, cart.count)) }
            }
        },
    ) { padding ->
        StateContent(vm, Modifier.padding(padding)) { menu ->
            val vendor = menu.vendor
            if (menu.categories.all { it.items.isEmpty() }) {
                EmptyView(stringResource(R.string.menu_empty))
            } else LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    Text(vendor.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.delivery_fee_label, vendor.deliveryFee.label()), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.OutlinedButton(onClick = { showGroup = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Text(stringResource(R.string.order_together))
                    }
                }
                menu.categories.forEach { category ->
                    if (category.items.isNotEmpty()) {
                        item(key = "c-${category.id}") {
                            Text(category.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
                        }
                        items(category.items, key = { it.id }) { item ->
                            ItemRow(
                                item = item,
                                quantity = cart.quantityOf(item.id),
                                onAdd = {
                                    actions.run {
                                        // Sizes and add-ons: ask first. If the options cannot be loaded the plain item is added and the server still validates.
                                        val groups = optionCache[item.id] ?: runCatching { container.catalog.itemOptions(item.id) }.getOrDefault(emptyList()).also { optionCache[item.id] = it }
                                        if (groups.isEmpty()) {
                                            if (!container.cart.add(vendor, item)) conflict = PendingAdd(vendor, item, emptyList(), null)
                                        } else choosing = Triple(vendor, item, groups)
                                    }
                                },
                                onRemove = { container.cart.decrementItem(vendor, item) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGroup) {
        var title by remember { mutableStateOf("") }
        var closesAt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGroup = false },
            title = { Text(stringResource(R.string.order_together)) },
            text = {
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    com.app.mealflow.core.ui.FormField(title, { title = it }, stringResource(R.string.group_title_hint))
                    OutlinedTextField(closesAt,{closesAt=it},label={Text(stringResource(R.string.group_closes_at))},
                        placeholder={Text("2026-12-18T19:00:00+02:00")},modifier=Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled=closesAt.isBlank()||runCatching { java.time.OffsetDateTime.parse(closesAt) }.isSuccess,
                    onClick = { actions.run(onSuccess = { showGroup = false }) { onOpenGroup(container.groups.create(vendorId, title,closesAt).id) } }) {
                    Text(stringResource(R.string.create))
                }
            },
            dismissButton = { TextButton(onClick = { showGroup = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    choosing?.let { (vendor, item, groups) ->
        OptionsDialog(item, groups, onDismiss = { choosing = null }) { ids, label ->
            if (!container.cart.addWithOptions(vendor, item, ids, label)) conflict = PendingAdd(vendor, item, ids, label)
            choosing = null
        }
    }

    conflict?.let { pending ->
        AlertDialog(
            onDismissRequest = { conflict = null },
            title = { Text(stringResource(R.string.new_cart_title)) },
            text = { Text(stringResource(R.string.new_cart_message)) },
            confirmButton = { TextButton(onClick = { container.cart.replaceWith(pending.vendor, pending.item, pending.optionIds, pending.label); conflict = null }) { Text(stringResource(R.string.start_new)) } },
            dismissButton = { TextButton(onClick = { conflict = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ItemRow(item: MenuItemDto, quantity: Int, onAdd: () -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            item.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(item.price.label(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
        if (!item.available) {
            StatusChip(stringResource(R.string.unavailable), MaterialTheme.colorScheme.error)
        } else if (quantity == 0) {
            FilledTonalIconButton(onClick = onAdd) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add)) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRemove) { Icon(Icons.Default.Remove, contentDescription = null) }
                Text(quantity.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = onAdd) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add)) }
            }
        }
    }
}

