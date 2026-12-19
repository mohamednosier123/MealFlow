package com.app.mealflow.feature.orders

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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.MenuItemDto
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf

/**
 * Pick what you want from the vendor's menu for a shared order. The list you save replaces your previous list.
 * After the vendor accepted, quantities can only go up: the minus button stops at what you already asked for.
 */
@Composable
fun GroupItemsScreen(groupId: String, container: AppContainer, onBack: () -> Unit) {
    val vm = rememberLoader("group-items-$groupId") {
        val group = container.groups.get(groupId)
        group to container.catalog.menu(group.vendorId)
    }
    val actions = rememberActions()
    val toast = toastOf()
    val savedText = stringResource(R.string.items_saved)

    ScreenScaffold(title = stringResource(R.string.add_my_items), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { (group, menu) ->
            val original = remember(group.id) {
                group.members.firstOrNull { it.employeeId == group.me }?.lines?.associate { it.itemId to it.quantity }.orEmpty()
            }
            val quantities = remember(group.id) { mutableStateMapOf<String, Int>().apply { putAll(original) } }

            Column {
                LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    menu.categories.forEach { category ->
                        if (category.items.isNotEmpty()) {
                            item(key = "c-${category.id}") {
                                Text(category.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                            }
                            items(category.items, key = { it.id }) { item ->
                                val qty = quantities[item.id] ?: 0
                                val minimum = if (group.canReduceItems) 0 else original[item.id] ?: 0
                                PickRow(
                                    item = item, quantity = qty,
                                    canAdd = group.canAddItems && item.available && qty < 50,
                                    canRemove = qty > minimum,
                                    onAdd = { quantities[item.id] = qty + 1 },
                                    onRemove = { quantities[item.id] = qty - 1 },
                                )
                            }
                        }
                    }
                }
                Button(
                    onClick = { actions.run(onSuccess = { toast(savedText); onBack() }) { container.groups.setMyItems(group.id, quantities.toMap()) } },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) { Text(stringResource(R.string.save_items)) }
            }
        }
    }
}

@Composable
private fun PickRow(item: MenuItemDto, quantity: Int, canAdd: Boolean, canRemove: Boolean, onAdd: () -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(item.price.label(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
        if (!item.available && quantity == 0) {
            StatusChip(stringResource(R.string.unavailable), MaterialTheme.colorScheme.error)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRemove, enabled = canRemove) { Icon(Icons.Default.Remove, contentDescription = null) }
                Text(quantity.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FilledTonalIconButton(onClick = onAdd, enabled = canAdd) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add)) }
            }
        }
    }
}
