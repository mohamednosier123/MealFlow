package com.app.mealflow.feature.restaurants

import com.app.mealflow.core.ui.FormField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import com.app.mealflow.core.ui.displayName
import com.app.mealflow.core.ui.QuantityStepper
import com.app.mealflow.core.ui.ItemCard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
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
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.MenuItemDietDto
import com.app.mealflow.core.network.MenuItemDto
import com.app.mealflow.core.network.OptionGroupDto
import com.app.mealflow.core.network.VendorDto
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.latin
import com.app.mealflow.core.ui.rememberLoader

private data class PendingAdd(val vendor: VendorDto, val item: MenuItemDto, val optionIds: List<String>, val label: String?)

@Composable
fun MenuScreen(vendorId: String, container: AppContainer, onBack: () -> Unit, onOpenCart: () -> Unit, onOpenGroup: (String) -> Unit) {
    val vm = rememberLoader("menu-$vendorId") { container.catalog.menu(vendorId) }
    val ratingVm = rememberLoader("vendor-rating-$vendorId") { container.ratings.forVendor(vendorId) }
    // What each item is (vegetarian, vegan, ...) and what it contains, for the chips and the allergen warning.
    val dietVm = rememberLoader("menu-diet-$vendorId") { container.nutrition.menuDiet(vendorId) }
    // What this person cannot eat, set once on the profile screen. Empty means no warnings are shown.
    val prefsVm = rememberLoader("food-prefs") { container.nutrition.preferences() }
    var dietFilter by remember { mutableStateOf<String?>(null) }
    var menuQuery by rememberSaveable { mutableStateOf("") }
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
            val diet = (dietVm.state.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty().associateBy { it.menuItemId }
            val excluded = (prefsVm.state.collectAsStateWithLifecycle().value as? UiState.Success)?.data?.excludedAllergens.orEmpty()
            // Only offer a filter the menu can actually answer: no chip for a tag no item carries.
            val offeredTags = offeredDietTags(diet.values)
            if (menu.categories.all { it.items.isEmpty() }) {
                EmptyView(stringResource(R.string.menu_empty))
            } else LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(vendor.displayName(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    vendor.prepMinutes?.let {
                        Text(stringResource(R.string.prep_minutes_label, latin(it)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(stringResource(R.string.delivery_fee_label, vendor.deliveryFee.label()), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // People rate an order after delivery; the average is the only honest signal of whether the food is good.
                    (ratingVm.state.collectAsStateWithLifecycle().value as? UiState.Success)?.data?.let { rating ->
                        if (rating.count > 0) {
                            Text("\u2605 %.1f (%d)".format(rating.foodAverage, rating.count),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    androidx.compose.material3.OutlinedButton(onClick = { showGroup = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Text(stringResource(R.string.order_together))
                    }
                }
                // A long menu needs a way to find one dish without scrolling every category.
                item(key = "menu-search") {
                    FormField(menuQuery, { menuQuery = it }, stringResource(R.string.menu_search_hint))
                }
                if (offeredTags.isNotEmpty()) {
                    item(key = "diet-filter") {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = dietFilter == null, onClick = { dietFilter = null }, label = { Text(stringResource(R.string.diet_all)) })
                            offeredTags.forEach { tag ->
                                FilterChip(selected = dietFilter == tag, onClick = { dietFilter = if (dietFilter == tag) null else tag }, label = { Text(dietTagLabel(tag)) })
                            }
                        }
                    }
                }
                menu.categories.forEach { category ->
                    val needle = menuQuery.trim()
                    val shown = category.items.filter { item ->
                        matchesDietFilter(diet[item.id]?.dietaryTags.orEmpty(), dietFilter) &&
                            (needle.isEmpty() || item.displayName().contains(needle, ignoreCase = true) ||
                                item.description.orEmpty().contains(needle, ignoreCase = true))
                    }
                    if (shown.isNotEmpty()) {
                        item(key = "c-${category.id}") {
                            Text(category.displayName(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
                        }
                        items(shown, key = { it.id }) { item ->
                            ItemRow(
                                item = item,
                                diet = diet[item.id],
                                excludedAllergens = excluded,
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
                    com.app.mealflow.core.ui.DateTimeField(closesAt, { closesAt = it }, stringResource(R.string.group_closes_at), clearable = true)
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
private fun ItemRow(item: MenuItemDto, quantity: Int, onAdd: () -> Unit, onRemove: () -> Unit, diet: MenuItemDietDto? = null, excludedAllergens: List<String> = emptyList()) {
    ItemCard {
        item.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            coil.compose.AsyncImage(
                model = url, contentDescription = null,
                modifier = Modifier.size(56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(item.displayName(), style = MaterialTheme.typography.titleSmall)
            item.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(item.price.label(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (diet != null) {
                val hits = allergenHits(diet.allergens, excludedAllergens)
                if (diet.dietaryTags.isNotEmpty() || diet.caloriesKcal != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                        diet.dietaryTags.forEach { tag -> StatusChip(dietTagLabel(tag), MaterialTheme.colorScheme.secondaryContainer) }
                        diet.caloriesKcal?.let { StatusChip(stringResource(R.string.kcal, latin(it)), MaterialTheme.colorScheme.surfaceVariant) }
                    }
                }
                // The point of knowing the preference: say it on the item, before it is in the cart.
                if (hits.isNotEmpty()) {
                    var names = ""
                    for ((i, allergen) in hits.withIndex()) {
                        if (i > 0) names += "، "
                        names += allergenLabel(allergen)
                    }
                    Text(
                        stringResource(R.string.allergen_warning, names),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        if (!item.available) StatusChip(stringResource(R.string.unavailable), MaterialTheme.colorScheme.error)
        else QuantityStepper(quantity, onAdd = onAdd, onRemove = onRemove)
    }
}

/** A dietary tag in the person's language; an unknown tag is shown as it is stored rather than hidden. */
@Composable
fun dietTagLabel(tag: String): String = when (tag.lowercase()) {
    "vegetarian" -> stringResource(R.string.diet_vegetarian)
    "vegan" -> stringResource(R.string.diet_vegan)
    "high-fiber" -> stringResource(R.string.diet_high_fiber)
    "gluten-free" -> stringResource(R.string.diet_gluten_free)
    else -> tag
}

@Composable
private fun allergenLabel(allergen: String): String = when (allergen.lowercase()) {
    "gluten" -> stringResource(R.string.allergen_gluten)
    "egg" -> stringResource(R.string.allergen_egg)
    "dairy" -> stringResource(R.string.allergen_dairy)
    "nuts" -> stringResource(R.string.allergen_nuts)
    else -> allergen
}
