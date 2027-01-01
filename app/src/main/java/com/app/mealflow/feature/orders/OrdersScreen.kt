package com.app.mealflow.feature.orders

import androidx.compose.foundation.clickable
import com.app.mealflow.core.ui.DateField
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.GroupSummaryDto
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import kotlinx.coroutines.delay

@Composable
fun OrdersScreen(container: AppContainer, onOpenOrder: (String) -> Unit, onOpenGroup: (String) -> Unit, onBrowse: () -> Unit) {
    val vm = rememberLoader("my-orders") { container.groups.ordersOverview() }
    LaunchedEffect(Unit) { while (true) { delay(15_000); vm.load() } }   // keeps statuses fresh while the screen is open
    var showJoin by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(OrderKind.ALL) }
    var period by rememberSaveable { mutableStateOf(OrderPeriod.ANY) }
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    val actions = rememberActions()

    ScreenScaffold(
        title = stringResource(R.string.orders_title),
        actions = { IconButton(onClick = vm::load) { Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.refresh)) } },
    ) { padding ->
        StateContent(vm, Modifier.padding(padding)) { data ->
            val filter = OrderFilter(query, kind, period, from, to)
            val orders = data.orders.filter { filter.matchesOrder(it) }
            val groups = data.groups.filter { filter.matchesGroup(it) }
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onBrowse, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.order_now)) }
                        OutlinedButton(onClick = { showJoin = true }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.join_with_code)) }
                    }
                }
                item {
                    OrderFilterBar(
                        query = query, onQuery = { query = it },
                        kind = kind, onKind = { kind = it },
                        period = period, onPeriod = { period = it },
                        from = from, onFrom = { from = it }, to = to, onTo = { to = it },
                        resultCount = orders.size + groups.size, active = filter.isActive,
                        onClear = { query = ""; kind = OrderKind.ALL; period = OrderPeriod.ANY; from = ""; to = "" },
                    )
                }
                if (groups.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.group_orders_title)) }
                    items(groups, key = { "g-" + it.id }) { GroupRow(it, onClick = { onOpenGroup(it.id) }) }
                }
                item { SectionTitle(stringResource(R.string.orders_title)) }
                if (orders.isEmpty()) {
                    item {
                        if (filter.isActive) {
                            Text(stringResource(R.string.filter_no_match), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            com.app.mealflow.core.ui.StatePanel(
                                icon = androidx.compose.material.icons.Icons.Outlined.ReceiptLong,
                                title = stringResource(R.string.orders_empty_active),
                                body = stringResource(R.string.orders_empty_active_body),
                                actionText = stringResource(R.string.restaurants_title),
                                onAction = onBrowse,
                            )
                        }
                    }
                }
                items(orders, key = { it.id }) { OrderRow(it, onClick = { onOpenOrder(it.id) }) }
            }
        }
    }

    if (showJoin) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoin = false },
            title = { Text(stringResource(R.string.join_with_code)) },
            text = { FormField(code, { code = it.uppercase().take(12) }, stringResource(R.string.code_hint)) },
            confirmButton = {
                TextButton(
                    enabled = code.length >= 4,
                    onClick = { actions.run(onSuccess = { showJoin = false }) { onOpenGroup(container.groups.join(code).id) } },
                ) { Text(stringResource(R.string.join)) }
            },
            dismissButton = { TextButton(onClick = { showJoin = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun GroupRow(g: GroupSummaryDto, onClick: () -> Unit) {
    SectionCard(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            StatusChip(statusLabel(g.status), statusColor(g.status))
        }
        Text(
            stringResource(R.string.people_count, g.memberCount) + "  -  " + stringResource(R.string.items_count, g.itemCount),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        g.closesAt?.let { Text(stringResource(R.string.group_deadline_label,it),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error) }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatInstant(g.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // on a group row this number is what this person owes for it, not the whole order
            Text(
                com.app.mealflow.core.ui.t("Your share ", "نصيبك ") + g.myPays.label(),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Search box, shared/alone chips and the period chips (with a date range when "choose dates" is picked). Clear shows only while a filter is on. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun OrderFilterBar(
    query: String, onQuery: (String) -> Unit, kind: OrderKind, onKind: (OrderKind) -> Unit, period: OrderPeriod, onPeriod: (OrderPeriod) -> Unit,
    from: String, onFrom: (String) -> Unit, to: String, onTo: (String) -> Unit, resultCount: Int, active: Boolean, onClear: () -> Unit,
) {
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.OutlinedTextField(
            value = query, onValueChange = onQuery, singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.orders_search_hint)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.filter_clear)) } },
        )
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OrderKind.values().forEach { k ->
                FilterChip(selected = kind == k, onClick = { onKind(k) }, label = { Text(stringResource(when (k) { OrderKind.ALL -> R.string.filter_all; OrderKind.ALONE -> R.string.filter_alone; OrderKind.SHARED -> R.string.filter_shared })) })
            }
        }
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OrderPeriod.values().forEach { p ->
                FilterChip(selected = period == p, onClick = { onPeriod(p) }, label = {
                    Text(stringResource(when (p) {
                        OrderPeriod.ANY -> R.string.period_any; OrderPeriod.TODAY -> R.string.period_today; OrderPeriod.WEEK -> R.string.period_week
                        OrderPeriod.MONTH -> R.string.period_month; OrderPeriod.CUSTOM -> R.string.period_custom
                    }))
                })
            }
        }
        if (period == OrderPeriod.CUSTOM) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { DateField(from, onFrom, stringResource(R.string.filter_from), clearable = true) }
                Box(Modifier.weight(1f)) { DateField(to, onTo, stringResource(R.string.filter_to), clearable = true) }
            }
        }
        if (active) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.filter_results, resultCount), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onClear) { Text(stringResource(R.string.filter_clear)) }
            }
        }
    }
}
