package com.app.mealflow.feature.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SecondaryPill
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.egp
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.toastOf
import com.app.mealflow.core.ui.tx
import com.app.mealflow.core.network.CreateBuffetItemRequest
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.core.ui.NumberField

/**
 * One buffet session, as the admin works on it: what is on it, how many portions, where the stock comes from, and the
 * handover. It is a page and it scrolls, because this is a list of items plus a form, and a dialog that cannot scroll
 * hides half of it behind the screen edge.
 */
@Composable
fun AdminBuffetSessionScreen(container: AppContainer, sessionId: String, onBack: () -> Unit) {
    val sessions = rememberLoader("admin-buffet-$sessionId") { container.buffets.list() }
    val itemsVm = rememberLoader("admin-buffet-items-$sessionId") { container.buffets.items(sessionId) }
    val sessionState by sessions.state.collectAsStateWithLifecycle()
    val session = (sessionState as? UiState.Success)?.data?.firstOrNull { it.id == sessionId }
    // The stock list is the kitchen's own inventory, which a buffet operator is not allowed to read: asking for it put a
    // red "no permission" card on his screen. He has no use for it, so the app does not ask.
    val me = container.sessionStore.session.collectAsStateWithLifecycle(initialValue = null).value
    val canReadStock = me != null && (me.isStaff || me.isCompanyAdmin || me.isPlatformAdmin)
    // the vendor arrives with the session, so the stock list follows it instead of loading once with nothing
    val stockVm = rememberLoader("admin-buffet-stock-${session?.vendorId}") {
        if (canReadStock) session?.vendorId?.let { container.inventory.list(it) }.orEmpty() else emptyList()
    }
    val actions = rememberActions()
    val toast = toastOf()

    var itemName by rememberSaveable(sessionId) { mutableStateOf("") }
    var itemPrice by rememberSaveable(sessionId) { mutableStateOf("") }
    var quantity by rememberSaveable(sessionId) { mutableStateOf("20") }
    var selectedStock by rememberSaveable(sessionId) { mutableStateOf("") }
    var perPerson by rememberSaveable(sessionId) { mutableStateOf("1") }
    var delivery by remember(sessionId) { mutableStateOf(false) }
    // The order whose attendance is being recorded: a number at the counter, no camera and no code to scan.
    var attending by remember(sessionId) { mutableStateOf<com.app.mealflow.core.network.BuffetReservationDto?>(null) }
    // Who booked, and how much of the capacity is taken: the two things the person at the door needs.
    val bookingsVm = rememberLoader("buffet-bookings-$sessionId") { container.buffets.reservations(sessionId) }

    ScreenScaffold(title = session?.name ?: t("Buffet", "البوفيه"), onBack = onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                SectionCard {
                    Text(t("What you do here", "بتعمل إيه هنا"), style = MaterialTheme.typography.titleSmall)
                    Text(
                        t(
                            "Add the dishes on this session and how many portions of each, link a dish to stock so the kitchen draws it down, and hand the meals over when people come.",
                            "بتضيف أصناف الجلسة وكمياتها، وتربط الصنف بالمخزون عشان يتخصم منه، وتسلم الوجبات لما الناس تيجي.",
                        ),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            session?.let { s ->
                item {
                    SectionCard {
                        Text(sessionStatusLabel(s.status), style = MaterialTheme.typography.titleSmall)
                        // Booked of capacity, the way a person counts a room: ١٨ من ٤٠.
                        val booked = (bookingsVm.state.collectAsStateWithLifecycle().value as? UiState.Success)
                            ?.data?.filter { it.status != "CANCELLED" }?.sumOf { it.headCount }
                        Text(
                            if (booked != null) t("Booked ", "محجوز ") + com.app.mealflow.core.ui.latin(booked) + t(" of ", " من ") + com.app.mealflow.core.ui.latin(s.capacity)
                            else t("Capacity ", "السعة ") + com.app.mealflow.core.ui.latin(s.capacity),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(formatInstant(s.startsAt) + " – " + formatInstant(s.endsAt), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { SectionTitle(t("Buffet orders", "طلبات البوفيه")) }
            item {
                StateContent(bookingsVm) { list ->
                    val live = list.filter { it.status != "CANCELLED" }
                    if (live.isEmpty()) Text(t("No buffet order on this session yet.", "مفيش طلبات بوفيه على الجلسة دي لسه."), style = MaterialTheme.typography.bodySmall)
                    else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        live.forEach { r ->
                            SectionCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(r.employeeName.ifBlank { t("Employee", "موظف") }, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                    Text(
                                        com.app.mealflow.core.ui.latin(r.headCount) + " " + if (r.headCount == 1) t("person", "فرد") else t("people", "أفراد"),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                // How this booking is paid, on the row itself: deferred and week cash look identical otherwise.
                                LabeledRow(t("Payment", "الدفع"), com.app.mealflow.core.ui.paymentMethodLabel(r.paymentMode))
                                // Attendance is the moment the meal changes hands; the record keeps who and when.
                                if (r.deliveredAt != null) {
                                    Text(
                                        t("Handed over ", "اتسلّمت ") + formatInstant(r.deliveredAt),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    TextButton(onClick = { actions.run(onSuccess = { bookingsVm.load() }) { container.buffets.deliver(sessionId, r.id) } }) {
                                        Text(t("Hand the meal over", "سلّم الوجبة"))
                                    }
                                }
                                // The employee's own share is cash the counter takes; collecting it is what closes the order.
                                // Cash at the counter can be taken any time the person pays - at the counter, at pickup, or
                                // after a week; week cash waits until the meal is in their hands. A deferred order is the
                                // company's, and it is settled with the operator, so the counter collects nothing from it.
                                // The buffet names its week cash CASH_IN_A_WEEK (the office calls the same idea CREDIT_WEEK).
                                val mode = r.paymentMode.orEmpty().uppercase()
                                val weekCash = mode == "CREDIT_WEEK" || mode == "CASH_IN_A_WEEK"
                                val deferred = mode == "DEFERRED" || mode == "TAB"
                                when {
                                    deferred -> Text(
                                        t("The company pays this order", "الشركة هي اللي بتدفع طلب البوفيه ده"),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    r.cashCollectedAt != null -> Text(
                                        t("Cash collected ", "الكاش اتحصّل ") + formatInstant(r.cashCollectedAt),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                                    )
                                    r.employeePays <= 0.0 -> Unit
                                    // Week cash is collected once the food is in the person's hands: before that there is
                                    // nothing to collect, and the server refuses it anyway.
                                    weekCash && r.deliveredAt == null -> Text(
                                        t("Collect the cash once the meal is handed over", "حصّل الكاش بعد ما تتسلّم الوجبة"),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    else -> TextButton(onClick = { actions.run(onSuccess = { bookingsVm.load() }) { container.buffets.collectCash(sessionId, r.id) } }) {
                                        Text(t("Collect the cash ", "حصّل الكاش ") + egp(r.employeePays.toString()))
                                    }
                                }
                                // Who came: the operator marks the person in with how many of them turned up. It is a record,
                                // not a re-price - the order keeps the price it was booked at.
                                if (r.attendedCount != null) {
                                    Text(
                                        t("Attended ", "حضر ") + com.app.mealflow.core.ui.latin(r.attendedCount) + " / " + com.app.mealflow.core.ui.latin(r.headCount) +
                                            (r.attendedAt?.let { " · " + formatInstant(it) } ?: ""),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    TextButton(onClick = { attending = r }) { Text(t("Mark attended", "حضر")) }
                                }
                            }
                        }
                    }
                }
            }
            item { SectionTitle(t("Dishes on this session", "أصناف الجلسة")) }
            item {
                StateContent(itemsVm) { list ->
                    if (list.isEmpty()) EmptyView(t("No dishes yet.", "مفيش أصناف لسه."))
                    else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        list.forEach { item ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(item.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text(egp(item.price.toString()) + " · " + t("qty ", "الكمية ") + com.app.mealflow.core.ui.latin(item.quantity), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            item { SectionTitle(t("Add a dish", "إضافة صنف")) }
            item {
                SectionCard {
                    OutlinedTextField(itemName, { itemName = it }, label = { Text(t("Dish name", "اسم الصنف")) }, modifier = Modifier.fillMaxWidth())
                    NumberField(itemPrice, { itemPrice = it }, t("Price EGP", "السعر بالجنيه"))
                    NumberField(quantity, { quantity = it }, t("Portions", "الكمية"), decimals = false)
                }
            }
            if (canReadStock) {
            item { SectionTitle(t("Stock link (optional)", "ربط بالمخزون (اختياري)")) }
            item {
                StateContent(stockVm) { stocks ->
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selectedStock.isBlank(), { selectedStock = "" })
                            Text(t("No stock tracking", "مفيش تتبع مخزون"))
                        }
                        stocks.forEach { stock ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selectedStock == stock.id, { selectedStock = stock.id })
                                Text(stock.name + " · " + t("available ", "متاح ") + com.app.mealflow.core.ui.latin(stock.available.toInt()) + " " + stock.unit, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (selectedStock.isNotBlank()) {
                            NumberField(perPerson, { perPerson = it }, t("Stock quantity per attendee", "كمية المخزون للفرد"))
                        }
                    }
                }
            }
            }
            item {
                Button(
                    onClick = {
                        actions.run(onSuccess = { itemName = ""; itemsVm.load(); toast(tx("Dish added", "تمت إضافة الصنف")) }) {
                            container.buffets.addItem(
                                sessionId,
                                CreateBuffetItemRequest(
                                    itemName, price = itemPrice.toDouble(), quantity = quantity.toInt(),
                                    stockItemId = selectedStock.takeIf { it.isNotBlank() },
                                    perPersonQuantity = if (selectedStock.isNotBlank()) perPerson.toDoubleOrNull() else null,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(t("Add the dish", "إضافة الصنف")) }
            }
            item {
                SecondaryPill(t("Hand over meals", "تسليم الوجبات"), onClick = { delivery = true }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
    if (delivery) com.app.mealflow.feature.buffet.BuffetDeliveryDialog(sessionId, session?.name.orEmpty(), container, onDismiss = { delivery = false })

    attending?.let { order ->
        var came by rememberSaveable(order.id) { mutableStateOf(order.headCount.toString()) }
        val number = came.toIntOrNull()
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { attending = null },
            title = { Text(t("Who came?", "مين اللي حضر؟")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        t("The order is for ", "الطلب محجوز لـ ") + com.app.mealflow.core.ui.latin(order.headCount) + t(" people.", " أفراد."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    com.app.mealflow.core.ui.FormField(
                        came, { came = it.filter(Char::isDigit).take(3) },
                        t("How many came", "عدد اللي حضروا"),
                        keyboard = androidx.compose.ui.text.input.KeyboardType.Number,
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = number != null && number in 0..order.headCount, onClick = {
                    actions.run(onSuccess = { attending = null; bookingsVm.load() }) {
                        container.buffets.attend(sessionId, order.id, number)
                    }
                }) { Text(t("Save", "حفظ")) }
            },
            dismissButton = { TextButton(onClick = { attending = null }) { Text(t("Cancel", "إلغاء")) } },
        )
    }
}
