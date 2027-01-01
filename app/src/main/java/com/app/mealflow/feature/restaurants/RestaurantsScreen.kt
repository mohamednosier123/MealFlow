package com.app.mealflow.feature.restaurants

import com.app.mealflow.core.ui.displayDescription
import com.app.mealflow.core.ui.displayName
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.VendorDto
import com.app.mealflow.core.ui.DesignCard
import com.app.mealflow.core.ui.LetterAvatar
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SearchPill
import com.app.mealflow.core.ui.SkeletonList
import com.app.mealflow.core.ui.SoftPill
import com.app.mealflow.core.ui.StatePanel
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.core.ui.latin
import com.app.mealflow.core.ui.moneyShort
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t

@Composable
fun CartAction(count: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        BadgedBox(badge = { if (count > 0) Badge { Text(latin(count)) } }) {
            Icon(Icons.Default.ShoppingCart, contentDescription = stringResource(R.string.cart_title))
        }
    }
}

/**
 * The restaurants and cafés this office can order from, drawn as the approved design: a search pill, then one card
 * per place with its initial, its name, what it serves and how long it takes. A place that is switched off stays in
 * the list, greyed, with "مقفول" on it: hiding it would leave the person wondering where it went.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun RestaurantsScreen(container: AppContainer, onOpenVendor: (String) -> Unit, onOpenCart: () -> Unit) {
    val vm = rememberLoader("vendors") { container.catalog.vendors() }
    val cart by container.cart.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf<String?>(null) }

    ScreenScaffold(title = stringResource(R.string.restaurants_title), actions = { CartAction(cart.count, onOpenCart) }) { padding ->
        // A cached list shows up instantly, then one quiet refresh makes its numbers current. No warning line: the
        // rule is that a fee is either right or not shown, never a number the person has to doubt.
        LaunchedEffect(Unit) {
            if (container.catalog.vendorsFromCache) { kotlinx.coroutines.delay(800); vm.load() }
        }
        val state by vm.state.collectAsStateWithLifecycle()
        Column(Modifier.padding(padding)) {
            SearchPill(
                query, { query = it }, stringResource(R.string.search_restaurant_hint),
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            when (val s = state) {
                is UiState.Loading -> SkeletonList(4)
                is UiState.Error -> StatePanel(
                    icon = androidx.compose.material.icons.Icons.Outlined.Restaurant,
                    title = stringResource(R.string.restaurants_error_title),
                    body = stringResource(R.string.state_error_body),
                    actionText = stringResource(R.string.try_again),
                    onAction = vm::load,
                    tone = MaterialTheme.colorScheme.error,
                )
                is UiState.Success -> {
                    // This screen is the food list: a maintenance workshop or a gift shop has its own door, and a place
                    // that arrives twice from the server is drawn once.
                    // The server can hold the same place twice under two ids (two seeded coffee corners with one
                    // Arabic name), so the de-duplication key is the Arabic name, the one the list actually shows.
                    val seenNames = mutableSetOf<String>()
                    val vendors = s.data
                        .filter { it.type == "RESTAURANT" || it.type == "COFFEE_SHOP" }
                        .filter { seenNames.add((it.nameAr?.takeIf { n -> n.isNotBlank() } ?: it.name).trim()) }
                    val shown = vendors.filter { v ->
                        (type == null || v.type == type) && (query.isBlank() || v.name.contains(query.trim(), ignoreCase = true) ||
                            v.nameAr.orEmpty().contains(query.trim(), ignoreCase = true) ||
                            v.description.orEmpty().contains(query.trim(), ignoreCase = true))
                    }
                    if (vendors.isEmpty()) {
                        StatePanel(
                            icon = androidx.compose.material.icons.Icons.Outlined.Restaurant,
                            title = stringResource(R.string.restaurants_empty_title),
                            body = stringResource(R.string.restaurants_empty_body),
                            actionText = stringResource(R.string.try_again),
                            onAction = vm::load,
                        )
                    } else LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val kinds = vendors.map { it.type }.distinct()
                        if (kinds.size > 1) {
                            item {
                                // The filters wrap onto a second line instead of running off the edge: a filter a person
                                // cannot see is a filter they do not have.
                                androidx.compose.foundation.layout.FlowRow(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TypePill(stringResource(R.string.filter_all), type == null) { type = null }
                                    kinds.forEach { kind ->
                                        TypePill(kindLabel(kind), type == kind) { type = if (type == kind) null else kind }
                                    }
                                }
                            }
                        }
                        if (shown.isEmpty()) {
                            item { StatePanel(icon = androidx.compose.material.icons.Icons.Outlined.Restaurant, title = stringResource(R.string.no_results)) }
                        }
                        items(shown, key = { it.id }) { v -> VendorCard(v, onClick = { onOpenVendor(v.id) }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant),
        onClick = onClick,
    ) {
        Text(
            label, Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun kindLabel(type: String): String = when (type) {
    "COFFEE_SHOP" -> stringResource(R.string.type_coffee)
    "MAINTENANCE" -> t("Service", "خدمة")
    "GIFT_SHOP" -> t("Gifts", "هدايا")
    "BUFFET" -> t("Buffet", "بوفيه")
    else -> stringResource(R.string.type_restaurant)
}

/**
 * One place: its initial, its name, one quiet line of facts and an open/closed pill. A closed place is drawn on the
 * recessed background and cannot be opened, because tapping into a menu that cannot be ordered from is a dead end.
 */
@Composable
private fun VendorCard(v: VendorDto, onClick: () -> Unit) {
    val open = v.active
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        color = if (open) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = onClick,
        enabled = open,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            LetterAvatar(v.displayName().take(1), size = 46)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(
                    v.displayName(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (open) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
                )
                Text(
                    vendorFacts(v),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
                )
            }
            Spacer(Modifier.width(12.dp))
            SoftPill(
                stringResource(if (open) R.string.open_now else R.string.closed_now),
                if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                filled = open,
            )
        }
    }
}

/** "شاورما • ٢٥ دقيقة • توصيل ١٥ ج.م": only the facts this place actually states. */
@Composable
private fun vendorFacts(v: VendorDto): String {
    val parts = buildList {
        v.displayDescription()?.takeIf { it.isNotBlank() }?.let { add(it) }
        v.prepMinutes?.let { add(t(latin(it) + " min", latin(it) + " دقيقة")) }
        add(t("Delivery " + moneyShort(v.deliveryFee.amount) + " EGP", "توصيل " + moneyShort(v.deliveryFee.amount) + " ج.م"))
    }
    return parts.joinToString(" • ")
}
