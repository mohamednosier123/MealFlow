package com.app.mealflow.feature.cart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.data.CartLine
import com.app.mealflow.core.network.OrderQuoteDto
import com.app.mealflow.core.ui.Divider
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf
import java.util.UUID

@Composable
fun CartScreen(container: AppContainer, onBack: () -> Unit, onBrowse: () -> Unit, onPlaced: (String) -> Unit) {
    val cart by container.cart.state.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val actions = rememberActions()
    val toast = toastOf()
    val placedText = stringResource(R.string.order_placed)
    var note by rememberSaveable { mutableStateOf("") }
    var placing by remember { mutableStateOf(false) }

    // A new quote loader per cart content: every change of items or quantities asks the server for the exact price again.
    val signature = cart.vendor?.id.orEmpty() + cart.lines.joinToString("|") { "${it.key}:${it.quantity}" }
    // The same key for the same cart makes a retry safe: the server returns the first order instead of charging twice.
    val idempotencyKey = remember(signature) { UUID.randomUUID().toString() }

    ScreenScaffold(title = stringResource(R.string.cart_title), onBack = onBack) { padding ->
        if (cart.lines.isEmpty() || cart.vendor == null) {
            Column(Modifier.padding(padding)) {
                EmptyView(stringResource(R.string.cart_empty), Modifier.height(240.dp))
                OutlinedButton(onClick = onBrowse, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text(stringResource(R.string.restaurants_title)) }
            }
        } else {
            val vm = rememberLoader("quote-$signature") { container.orders.quote(cart) }
            LazyColumn(Modifier.padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Text(cart.vendor!!.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
                items(cart.lines, key = { it.key }) { line -> CartLineRow(line, onChange = { q -> container.cart.setLine(cart.vendor!!, line, q) }) }
                item { FormField(note, { note = it }, stringResource(R.string.note_hint), singleLine = false) }
                item {
                    StateContent(vm, Modifier.height(160.dp)) { quote ->
                        QuoteCard(quote)
                    }
                }
                item {
                    Button(
                        onClick = {
                            placing = true
                            actions.run(onSuccess = { placing = false }) {
                                try {
                                    val order = container.orders.place(cart, note, idempotencyKey)
                                    container.cart.clear()
                                    toast(placedText)
                                    onPlaced(order.id)
                                } catch (e: java.io.IOException) {
                                    container.offlineOrders.enqueue(container.orders.offlineRequest(cart,note),idempotencyKey)
                                    container.cart.clear()
                                    com.app.mealflow.core.data.OfflineOrderQueue.schedule(context = context)
                                    toast("Order saved and will sync when internet is available")
                                } catch (e: retrofit2.HttpException) {
                                    if (e.code() == 408 || e.code() == 429 || e.code() >= 500) {
                                        container.offlineOrders.enqueue(container.orders.offlineRequest(cart,note),idempotencyKey)
                                        container.cart.clear()
                                        com.app.mealflow.core.data.OfflineOrderQueue.schedule(context = context)
                                        toast("Order saved and will sync when the service is available")
                                    } else throw e
                                } catch (e: Exception) {
                                    placing = false
                                    throw e
                                }
                            }
                        },
                        enabled = !placing,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        if (placing) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) else Text(stringResource(R.string.place_order))
                    }
                }
            }
        }
    }
}

@Composable
private fun CartLineRow(line: CartLine, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(line.item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            line.optionsLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            Text(line.item.price.label(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { onChange(line.quantity - 1) }) { Icon(Icons.Default.Remove, contentDescription = null) }
        Text(line.quantity.toString(), fontWeight = FontWeight.Bold)
        IconButton(onClick = { onChange(line.quantity + 1) }) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add)) }
    }
}

/** The exact calculation, straight from the server: items + delivery - company contribution = what you pay. */
@Composable
private fun QuoteCard(q: OrderQuoteDto) {
    SectionCard {
        LabeledRow(stringResource(R.string.items_total), q.itemsTotal.label())
        LabeledRow(stringResource(R.string.delivery_fee), q.deliveryFee.label())
        LabeledRow(stringResource(R.string.company_subsidy), "- " + q.companySubsidy.label())
        Divider()
        LabeledRow(stringResource(R.string.you_pay), q.employeePays.label(), emphasized = true)
        if (q.notes.isNotEmpty()) {
            SectionTitle(stringResource(R.string.how_calculated))
            q.notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.height(0.dp))
    }
}
