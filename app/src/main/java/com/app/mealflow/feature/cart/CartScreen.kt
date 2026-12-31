package com.app.mealflow.feature.cart

import com.app.mealflow.core.ui.moneyShort
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Surface
import com.app.mealflow.core.ui.tx
import androidx.compose.material3.FilterChip
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.subsidyNoteText
import com.app.mealflow.core.ui.localizedName
import com.app.mealflow.core.ui.QuantityStepper
import com.app.mealflow.core.ui.ItemCard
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
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.money
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.app.mealflow.core.ui.latin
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
    // Where it goes: a note for the driver, a pin the person chose, and when they want it.
    var deliveryNote by rememberSaveable { mutableStateOf("") }
    var deliveryBuilding by rememberSaveable { mutableStateOf("") }
    var deliveryFloor by rememberSaveable { mutableStateOf("") }
    var deliveryLandmark by rememberSaveable { mutableStateOf("") }
    var deliveryAskFor by rememberSaveable { mutableStateOf("") }
    var pinLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var pinLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var scheduledFor by rememberSaveable { mutableStateOf<String?>(null) }
    var placing by remember { mutableStateOf(false) }
    // How the person settles the whole order: cash, or on account until the customer's cycle closes. The wallet is
    // the employee's account screen, not a way to pay, and nothing is ever part cash and part something else.
    var payMethod by rememberSaveable { mutableStateOf("CASH") }
    val payFailedText = t("Order placed. The payment request did not go through; you can pay from the order.", "الطلب اتسجل. طلب الدفع مامشيش، تقدر تدفع من صفحة الطلب.")

    // A new quote loader per cart content: every change of items or quantities asks the server for the exact price again.
    val signature = cart.vendor?.id.orEmpty() + cart.lines.joinToString("|") { "${it.key}:${it.quantity}" }
    // The same key for the same cart makes a retry safe: the server returns the first order instead of charging twice.
    val idempotencyKey = remember(signature) { UUID.randomUUID().toString() }

    // Everything the driver needs, in one line on the order: the building, the floor, something to look for, who to ask
    // for, and any free note. The server keeps it with the delivery and the driver reads it.
    val deliveryDetails = listOfNotNull(
        deliveryBuilding.takeIf { it.isNotBlank() }?.let { t("Building", "المبنى") + ": " + it },
        deliveryFloor.takeIf { it.isNotBlank() }?.let { t("Floor", "الدور") + ": " + it },
        deliveryLandmark.takeIf { it.isNotBlank() }?.let { t("Landmark", "علامة مميزة") + ": " + it },
        deliveryAskFor.takeIf { it.isNotBlank() }?.let { t("Ask for", "يسأل على") + ": " + it },
        deliveryNote.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    ScreenScaffold(title = stringResource(R.string.cart_title), onBack = onBack) { padding ->
        if (cart.lines.isEmpty() || cart.vendor == null) {
            Column(Modifier.padding(padding)) {
                com.app.mealflow.core.ui.StatePanel(
                    icon = androidx.compose.material.icons.Icons.Outlined.ShoppingCart,
                    title = stringResource(R.string.cart_empty),
                    body = t("Pick a restaurant and add what you want.", "اختار مطعم وضيف اللي تحبه."),
                    actionText = stringResource(R.string.restaurants_title),
                    onAction = onBrowse,
                )
            }
        } else {
            val vm = rememberLoader("quote-$signature") { container.orders.quote(cart) }
            // What is left of the allowance, next to the price: the person should not discover it is gone after paying.
            val walletVm = rememberLoader("cart-wallet") { container.wallet.wallet() }
            LazyColumn(Modifier.padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Text(cart.vendor!!.name.localizedName(), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.End) }
                items(cart.lines, key = { it.key }) { line -> CartLineRow(line, onChange = { q -> container.cart.setLine(cart.vendor!!, line, q) }) }
                item { FormField(note, { note = it }, stringResource(R.string.note_hint), singleLine = false) }
                item { DeliveryBlock(
                    note = deliveryNote, onNote = { deliveryNote = it },
                    building = deliveryBuilding, onBuilding = { deliveryBuilding = it },
                    floor = deliveryFloor, onFloor = { deliveryFloor = it },
                    landmark = deliveryLandmark, onLandmark = { deliveryLandmark = it },
                    askFor = deliveryAskFor, onAskFor = { deliveryAskFor = it },
                    lat = pinLat, lon = pinLon, onPin = { la, lo -> pinLat = la; pinLon = lo },
                    scheduledFor = scheduledFor, onScheduled = { scheduledFor = it },
                ) }
                item {
                    StateContent(vm, Modifier.height(160.dp)) { quote -> QuoteCard(quote) }
                }
                item {
                    com.app.mealflow.core.ui.DesignCard {
                        Text(t("How you pay your share", "هتدفع حصتك إزاي"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PayPill(t("Cash", "كاش"), payMethod == "CASH") { payMethod = "CASH" }
                            PayPill(t("On account", "آجل"), payMethod == "DEFERRED") { payMethod = "DEFERRED" }
                        }
                        if (payMethod == "DEFERRED") {
                            Surface(
                                Modifier.fillMaxWidth().padding(top = 10.dp),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    com.app.mealflow.core.ui.BillRow(t("Charged to", "يتحسب على"), t("Office account", "حساب المكتب"))
                                    com.app.mealflow.core.ui.BillRow(t("Closes with", "يتقفل مع"), t("End of the month", "آخر الشهر"))
                                }
                            }
                            Text(
                                t("The closing cycle is agreed with each customer, not one rule for everyone.",
                                  "القفل بيتظبط مع كل عميل على حدة، مش قاعدة واحدة للكل."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                            )
                        } else {
                            Text(t("You hand the money to whoever collects it when the order arrives.", "بتسلم الفلوس للي يستلم الطلب لما يوصل."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
                item {
                    StateContent(walletVm, Modifier.height(80.dp)) { wallet ->
                        com.app.mealflow.core.ui.DesignCard {
                            wallet.remainingDailyAllowance?.let { LabeledRow(t("Allowance left today", "فاضل من بدل النهاردة"), it.label()) }
                            wallet.remainingMonthlyAllowance?.let { LabeledRow(t("Allowance left this month", "فاضل من بدل الشهر"), it.label()) }
                        }
                    }
                }
                item {
                    com.app.mealflow.core.ui.PrimaryPill(
                        stringResource(R.string.place_order), loading = placing,
                        onClick = {
                            placing = true
                            actions.run(onSuccess = { placing = false }) {
                                try {
                                    val order = container.orders.place(cart, note, idempotencyKey, deliveryDetails.ifBlank { null }, pinLat, pinLon, scheduledFor)
                                    // The order exists first; the payment request is attached to it straight away so the
                                    // person never has to go back to the order to say how they will pay. If this fails the
                                    // order still stands and the order screen can still take the payment. On account nothing
                                    // is charged now: the amount sits on the customer's cycle until it closes.
                                    val share = order.employeePays.amount.toDoubleOrNull() ?: 0.0
                                    if (share > 0.0 && payMethod != "DEFERRED") {
                                        try {
                                            container.payments.create(payMethod, share, order.id)
                                        } catch (e: Exception) {
                                            toast(payFailedText)
                                        }
                                    }
                                    container.cart.clear()
                                    toast(placedText)
                                    onPlaced(order.id)
                                } catch (e: java.io.IOException) {
                                    container.offlineOrders.enqueue(container.orders.offlineRequest(cart, note, deliveryDetails.ifBlank { null }, pinLat, pinLon, scheduledFor), idempotencyKey)
                                    container.cart.clear()
                                    com.app.mealflow.core.data.OfflineOrderQueue.schedule(context = context)
                                    toast(tx("Order saved and will sync when internet is available", "الأوردر اتحفظ وهيتزامن أول ما النت يرجع"))
                                } catch (e: retrofit2.HttpException) {
                                    if (e.code() == 408 || e.code() == 429 || e.code() >= 500) {
                                        container.offlineOrders.enqueue(container.orders.offlineRequest(cart, note, deliveryDetails.ifBlank { null }, pinLat, pinLon, scheduledFor), idempotencyKey)
                                        container.cart.clear()
                                        com.app.mealflow.core.data.OfflineOrderQueue.schedule(context = context)
                                        toast(tx("Order saved and will sync when the service is available", "الأوردر اتحفظ وهيتزامن أول ما الخدمة ترجع"))
                                    } else throw e
                                } catch (e: Exception) {
                                    placing = false
                                    throw e
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

/** One of the four ways to settle the whole share: a pill that fills with the brand green when chosen. */
@Composable
private fun PayPill(label: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        onClick = onClick,
    ) {
        Text(
            label, Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CartLineRow(line: CartLine, onChange: (Int) -> Unit) {
    ItemCard {
        Column(Modifier.weight(1f)) {
            Text(line.item.name.localizedName(), style = MaterialTheme.typography.titleSmall)
            line.optionsLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            Text(line.item.price.label(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        QuantityStepper(line.quantity, onAdd = { onChange(line.quantity + 1) }, onRemove = { onChange(line.quantity - 1) })
    }
}

/** The exact calculation, straight from the server: items + delivery - company contribution = what you pay. */
@Composable
private fun QuoteCard(q: OrderQuoteDto) {
    com.app.mealflow.core.ui.DesignCard {
        com.app.mealflow.core.ui.BillRow(stringResource(R.string.items_total), stringResource(R.string.price_egp, com.app.mealflow.core.ui.moneyShort(q.itemsTotal.amount)))
        com.app.mealflow.core.ui.BillRow(stringResource(R.string.delivery_fee), stringResource(R.string.price_egp, com.app.mealflow.core.ui.moneyShort(q.deliveryFee.amount)))
        com.app.mealflow.core.ui.BillRow(stringResource(R.string.company_subsidy), "- " + stringResource(R.string.price_egp, com.app.mealflow.core.ui.moneyShort(q.companySubsidy.amount)))
        Divider()
        com.app.mealflow.core.ui.BillRow(stringResource(R.string.you_pay), stringResource(R.string.price_egp, com.app.mealflow.core.ui.moneyShort(q.employeePays.amount)), emphasized = true)
        // One sentence in plain words: what the policies came to, and why the company ends up paying less.
        val limitNote = q.notes.firstOrNull { it.kind == "LIMIT_CAP" }
        val policiesTotal = q.notes.filter { it !== limitNote && it.amount != null }
            .sumOf { it.amount!!.amount.toDoubleOrNull() ?: 0.0 }
        val full = (q.itemsTotal.amount.toDoubleOrNull() ?: 0.0) + (q.deliveryFee.amount.toDoubleOrNull() ?: 0.0)
        if (policiesTotal > 0.0) {
            Text(t("The company pays ${moneyShort(policiesTotal.toString())} of ${moneyShort(full.toString())} EGP",
                   "الشركة بتدفع ${moneyShort(policiesTotal.toString())} من ${moneyShort(full.toString())} ج.م"),
                style = MaterialTheme.typography.bodyMedium)
            if (limitNote != null) {
                Text(t("but the allowance is used up, so you pay ${q.employeePays.label()} in full",
                       "بس البدل خلص، فبتدفع أنت ${q.employeePays.label()} كاملة"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }
        if (q.notes.isNotEmpty()) {
            q.notes.forEach { note -> Text(subsidyNoteText(note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/**
 * Where the order goes and when it should land.
 *
 * The pin is a snapshot: "use my location" writes the phone's last fix onto the order, and a map picker will write the
 * same two numbers. The time choice is either "as soon as possible", which shows the rough estimate we can honestly
 * make today, or a time the person picks.
 */
@Composable
private fun DeliveryBlock(
    note: String,
    onNote: (String) -> Unit,
    building: String,
    onBuilding: (String) -> Unit,
    floor: String,
    onFloor: (String) -> Unit,
    landmark: String,
    onLandmark: (String) -> Unit,
    askFor: String,
    onAskFor: (String) -> Unit,
    lat: Double?,
    lon: Double?,
    onPin: (Double, Double) -> Unit,
    scheduledFor: String?,
    onScheduled: (String?) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var denied by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    SectionCard {
        Text(stringResource(R.string.delivery_where), style = MaterialTheme.typography.titleSmall)
        // The driver has to find one door in a city: the building, the floor and something to look for, plus the name
        // to ask for at the gate. All of it rides on the order, so it arrives with the delivery.
        FormField(building, onBuilding, stringResource(R.string.delivery_building))
        FormField(floor, onFloor, stringResource(R.string.delivery_floor))
        FormField(landmark, onLandmark, stringResource(R.string.delivery_landmark))
        FormField(askFor, onAskFor, stringResource(R.string.delivery_ask_for))
        FormField(note, onNote, stringResource(R.string.delivery_note_hint))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.OutlinedButton(onClick = {
                val lm = context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
                val fix = runCatching { lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER) }
                    .getOrNull() ?: runCatching { lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER) }.getOrNull()
                if (fix != null) onPin(fix.latitude, fix.longitude) else denied = true
            }) { Text(stringResource(R.string.use_my_location)) }
            androidx.compose.material3.OutlinedButton(onClick = { picking = true }) { Text(stringResource(R.string.delivery_pick_map)) }
            if (lat != null && lon != null) Text(stringResource(R.string.pin_set), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        if (picking) LocationPickerDialog(lat, lon, onPick = { la, lo -> onPin(la, lo); picking = false }, onDismiss = { picking = false })
        if (denied) Text(stringResource(R.string.no_location_fix), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.delivery_when), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        // Booking is for today only: the chips are the next few clock times that still fall on today's date. When the
        // day has run out, the only honest choice left is "as soon as possible", so nothing else is offered.
        val now = java.time.ZonedDateTime.now()
        val slots = (1..4).mapNotNull { step ->
            val at = now.plusMinutes(30L * step)
            if (at.toLocalDate() == now.toLocalDate() && at.hour < 23) at.toInstant() else null
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = scheduledFor == null, onClick = { onScheduled(null) }, label = { Text(stringResource(R.string.delivery_now)) })
            slots.forEach { at ->
                val iso = at.toString()
                FilterChip(selected = scheduledFor == iso, onClick = { onScheduled(iso) }, label = { Text(com.app.mealflow.core.ui.clockOf(at)) })
            }
        }
        Text(
            when {
                scheduledFor != null -> stringResource(R.string.delivery_scheduled_note)
                slots.isEmpty() -> t("No time left today. The order goes as soon as the kitchen takes it.", "مفيش مواعيد فاضلة النهاردة. الطلب هيتعمل في أقرب وقت.")
                else -> stringResource(R.string.delivery_estimate)
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
