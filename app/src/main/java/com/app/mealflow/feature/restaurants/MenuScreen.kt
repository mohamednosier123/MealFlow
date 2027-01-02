package com.app.mealflow.feature.restaurants

import com.app.mealflow.core.ui.displayDescription
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.MenuItemDietDto
import com.app.mealflow.core.network.MenuItemDto
import com.app.mealflow.core.network.OptionGroupDto
import com.app.mealflow.core.network.VendorDto
import com.app.mealflow.core.ui.DesignCard
import com.app.mealflow.core.ui.DishRow
import com.app.mealflow.core.ui.GroupLabel
import com.app.mealflow.core.ui.PillTabs
import com.app.mealflow.core.ui.PrimaryPill
import com.app.mealflow.core.ui.QuantityStepper
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SearchPill
import com.app.mealflow.core.ui.SkeletonList
import com.app.mealflow.core.ui.StatePanel
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.core.ui.displayName
import com.app.mealflow.core.ui.latin
import com.app.mealflow.core.ui.moneyShort
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t

private data class PendingAdd(val vendor: VendorDto, val item: MenuItemDto, val optionIds: List<String>, val label: String?)

/**
 * One restaurant's menu, drawn as the approved design: the place and its facts in the header, a search pill, two
 * pill tabs (the menu, or ordering together), a quiet heading per category and one row per dish with its add control.
 * A dish the kitchen has run out of stays in its place, greyed, with "خلص" on it.
 */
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
    val actions = rememberActions()
    var conflict by remember { mutableStateOf<PendingAdd?>(null) }
    var choosing by remember { mutableStateOf<Triple<VendorDto, MenuItemDto, List<OptionGroupDto>>?>(null) }
    val optionCache = remember { mutableMapOf<String, List<OptionGroupDto>>() }
    val state by vm.state.collectAsStateWithLifecycle()
    val vendor = (state as? UiState.Success)?.data?.vendor

    ScreenScaffold(
        title = vendor?.displayName() ?: stringResource(R.string.restaurants_title),
        onBack = onBack,
        actions = { CartAction(cart.count, onOpenCart) },
        bottomBar = {
            if (cart.count > 0) {
                PrimaryPill(
                    stringResource(R.string.view_cart, cart.count), onOpenCart,
                    Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        },
    ) { padding ->
        when (val s = state) {
            is UiState.Loading -> SkeletonList(4)
            is UiState.Error -> StatePanel(
                icon = androidx.compose.material.icons.Icons.Outlined.Restaurant,
                title = stringResource(R.string.state_error_body),
                actionText = stringResource(R.string.try_again),
                onAction = vm::load,
                tone = MaterialTheme.colorScheme.error,
            )
            is UiState.Success -> {
                val menu = s.data
                val v = menu.vendor
                val diet = (dietVm.state.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty().associateBy { it.menuItemId }
                val excluded = (prefsVm.state.collectAsStateWithLifecycle().value as? UiState.Success)?.data?.excludedAllergens.orEmpty()
                val offeredTags = offeredDietTags(diet.values)
                LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Text(menuFacts(v), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End, maxLines = 2) }
                    // The kitchen's own hours: it says it is closed before an order is built, not after the server
                    // refuses it. The hours are the restaurant's, so they are shown as they were set.
                    if (menu.openNow.not()) {
                        item {
                            DesignCard {
                                androidx.compose.material3.Text(
                                    com.app.mealflow.core.ui.t("Closed now", "مقفول دلوقتي"),
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                androidx.compose.material3.Text(
                                    if (menu.opensAt != null && menu.closesAt != null)
                                        com.app.mealflow.core.ui.t("Orders from ${menu.opensAt!!.take(5)} to ${menu.closesAt!!.take(5)}", "الطلبات من ${menu.opensAt!!.take(5)} لـ ${menu.closesAt!!.take(5)}")
                                    else com.app.mealflow.core.ui.t("Not taking orders right now", "مش بيستقبل طلبات دلوقتي"),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (!v.active) {
                        item {
                            DesignCard {
                                Text(stringResource(R.string.menu_closed_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.menu_closed_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                            PillTabs(
                                listOf(t("Menu", "منيو"), stringResource(R.string.order_together)),
                                selected = 0,
                                onSelect = { if (it == 1) showGroup = true },
                            )
                        }
                    }
                    item { SearchPill(menuQuery, { menuQuery = it }, stringResource(R.string.menu_search_hint)) }
                    if (offeredTags.isNotEmpty()) {
                        item {
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterPill(stringResource(R.string.diet_all), dietFilter == null) { dietFilter = null }
                                offeredTags.forEach { tag -> FilterPill(dietTagLabel(tag), dietFilter == tag) { dietFilter = if (dietFilter == tag) null else tag } }
                            }
                        }
                    }
                    if (menu.categories.all { it.items.isEmpty() }) {
                        item { StatePanel(icon = androidx.compose.material.icons.Icons.Outlined.Restaurant, title = stringResource(R.string.menu_empty)) }
                    }
                    menu.categories.forEach { category ->
                        val needle = menuQuery.trim()
                        val shown = category.items.filter { item ->
                            matchesDietFilter(diet[item.id]?.dietaryTags.orEmpty(), dietFilter) &&
                                (needle.isEmpty() || item.displayName().contains(needle, ignoreCase = true) ||
                                    item.description.orEmpty().contains(needle, ignoreCase = true))
                        }
                        if (shown.isNotEmpty()) {
                            item(key = "c-${category.id}") { GroupLabel(category.displayName()) }
                            items(shown, key = { it.id }) { item ->
                                DishItem(
                                    item = item,
                                    diet = diet[item.id],
                                    excludedAllergens = excluded,
                                    quantity = cart.quantityOf(item.id),
                                    onAdd = {
                                        actions.run {
                                            // Sizes and add-ons: ask first. If the options cannot be loaded the plain item is added and the server still validates.
                                            val groups = optionCache[item.id] ?: runCatching { container.catalog.itemOptions(item.id) }.getOrDefault(emptyList()).also { optionCache[item.id] = it }
                                            if (groups.isEmpty()) {
                                                if (!container.cart.add(v, item)) conflict = PendingAdd(v, item, emptyList(), null)
                                            } else choosing = Triple(v, item, groups)
                                        }
                                    },
                                    onRemove = { container.cart.decrementItem(v, item) },
                                )
                            }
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.app.mealflow.core.ui.FormField(title, { title = it }, stringResource(R.string.group_title_hint))
                    com.app.mealflow.core.ui.DateTimeField(closesAt, { closesAt = it }, stringResource(R.string.group_closes_at), clearable = true)
                }
            },
            confirmButton = {
                TextButton(enabled = closesAt.isBlank() || runCatching { java.time.OffsetDateTime.parse(closesAt) }.isSuccess,
                    onClick = { actions.run(onSuccess = { showGroup = false }) { onOpenGroup(container.groups.create(vendorId, title, closesAt).id) } }) {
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
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant),
        onClick = onClick,
    ) { Text(label, Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelLarge, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** "شاورما • ٢٥ دقيقة • توصيل ١٥ ج.م", built from what the place actually states. */
@Composable
private fun menuFacts(v: VendorDto): String {
    val parts = buildList {
        v.displayDescription()?.takeIf { it.isNotBlank() }?.let { add(it) }
        v.prepMinutes?.let { add(t(latin(it) + " min", latin(it) + " دقيقة")) }
        add(t("Delivery " + moneyShort(v.deliveryFee.amount) + " EGP", "توصيل " + moneyShort(v.deliveryFee.amount) + " ج.م"))
    }
    return parts.joinToString(" • ")
}

/** A dish with everything the person needs to decide: what it is, what it costs, and any warning about what is in it. */
@Composable
private fun DishItem(item: MenuItemDto, quantity: Int, onAdd: () -> Unit, onRemove: () -> Unit, diet: MenuItemDietDto? = null, excludedAllergens: List<String> = emptyList()) {
    val notes = buildList {
        item.description?.takeIf { it.isNotBlank() }?.let { add(it) }
        // One label per dish, and no label that another one already implies: a vegan dish is vegetarian, so
        // printing both tells the reader nothing twice.
        val tags = diet?.dietaryTags.orEmpty().map { it.lowercase() }.toSet()
        val shownTags = tags.filterNot { tag -> tag == "vegetarian" && "vegan" in tags }
        val tagLabels = mutableListOf<String>()
        shownTags.forEach { tag ->
            val label = dietTagLabel(tag)
            if (label !in tagLabels) tagLabels += label
        }
        tagLabels.forEach { add(it) }
        val hits = allergenHits(diet?.allergens.orEmpty(), excludedAllergens)
        if (hits.isNotEmpty()) {
            var names = ""
            for ((index, allergen) in hits.withIndex()) {
                if (index > 0) names += "، "
                names += allergenLabel(allergen)
            }
            add(stringResource(R.string.allergen_warning, names))
        }
    }
    Column {
        DishRow(
            title = item.displayName(),
            subtitle = notes.joinToString(" • ").takeIf { it.isNotBlank() },
            price = stringResource(R.string.price_egp, moneyShort(item.price.amount)),
            soldOut = !item.available,
            imageUrl = item.imageUrl,
            trailing = {
                if (quantity <= 0) {
                    Surface(
                        modifier = Modifier.size(40.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        onClick = onAdd,
                    ) { androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add), tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp)) } }
                } else QuantityStepper(quantity, onAdd = onAdd, onRemove = onRemove)
            },
        )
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
