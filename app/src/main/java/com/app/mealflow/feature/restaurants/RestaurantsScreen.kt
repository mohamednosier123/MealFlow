package com.app.mealflow.feature.restaurants

import com.app.mealflow.core.ui.displayDescription
import com.app.mealflow.core.ui.displayName
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.VendorDto
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.latin
import com.app.mealflow.core.ui.rememberLoader

@Composable
fun CartAction(count: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        BadgedBox(badge = { if (count > 0) Badge { Text(count.toString()) } }) {
            Icon(Icons.Default.ShoppingCart, contentDescription = stringResource(R.string.cart_title))
        }
    }
}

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
        StateContent(vm, Modifier.padding(padding)) { vendors ->
            val shown = vendors.filter { v ->
                (type == null || v.type == type) && (query.isBlank() || v.name.contains(query.trim(), ignoreCase = true) ||
                    v.description.orEmpty().contains(query.trim(), ignoreCase = true))
            }
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { FormField(query, { it -> query = it }, stringResource(R.string.search_hint)) }
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = type == null, onClick = { type = null }, label = { Text(stringResource(R.string.filter_all)) })
                        FilterChip(selected = type == "RESTAURANT", onClick = { type = "RESTAURANT" }, label = { Text(stringResource(R.string.type_restaurant)) })
                        FilterChip(selected = type == "COFFEE_SHOP", onClick = { type = "COFFEE_SHOP" }, label = { Text(stringResource(R.string.type_coffee)) })
                    }
                }
                if (shown.isEmpty()) item { EmptyView(stringResource(R.string.no_results)) }
                items(shown, key = { it.id }) { VendorCard(it, fromCache = container.catalog.vendorsFromCache, onClick = { onOpenVendor(it.id) }) }
            }
        }
    }
}

@Composable
private fun VendorCard(v: VendorDto, fromCache: Boolean = false, onClick: () -> Unit) {
    SectionCard(Modifier.clickable(enabled = v.active, onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(v.displayName(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            StatusChip(
                when (v.type) {
                    "COFFEE_SHOP" -> stringResource(R.string.type_coffee)
                    "MAINTENANCE" -> t("Service", "خدمة")
                    "GIFT_SHOP" -> t("Gifts", "هدايا")
                    "BUFFET" -> t("Buffet", "بوفيه")
                    else -> stringResource(R.string.type_restaurant)
                },
                if (v.type == "COFFEE_SHOP") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            )
        }
        v.displayDescription()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            v.prepMinutes?.let {
                Text(stringResource(R.string.prep_minutes_label, latin(it)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!fromCache) Text(stringResource(R.string.delivery_fee_label, v.deliveryFee.label()), style = MaterialTheme.typography.bodySmall)
        }
        if (!v.active) Text(stringResource(R.string.unavailable), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
    }
}
