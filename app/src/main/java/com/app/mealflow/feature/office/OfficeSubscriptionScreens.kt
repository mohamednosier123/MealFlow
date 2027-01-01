package com.app.mealflow.feature.office

import com.app.mealflow.core.ui.tx
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.OfficeSubscriptionRequest
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf

/**
 * Coffee and water as a monthly contract: the company buys the pantry's coffee and water, the office boy confirms what arrived,
 * and the invoice lands on the company account. Nothing here is ordered by an employee.
 */
@Composable
fun OfficeSubscriptionsScreen(container: AppContainer, onBack: () -> Unit) {
    val contracts = rememberLoader("office-subscriptions") { container.office.subscriptions() }
    val deliveries = rememberLoader("office-subscription-deliveries") { container.office.subscriptionDeliveries() }
    val invoices = rememberLoader("office-subscription-invoices") { container.office.subscriptionInvoices() }
    val account = rememberLoader("office-company-account") { container.office.companyAccount() }
    val catalogue = rememberLoader("office-subscription-products") { container.office.products() }
    val places = rememberLoader("office-subscription-locations") { container.office.locations() }
    // The contract being ended, so the decision is made with a reason and not by one stray tap.
    var ending by remember { mutableStateOf<com.app.mealflow.core.network.OfficeSubscriptionDto?>(null) }

    ScreenScaffold(title = t("Coffee and water contracts", "اشتراكات القهوة والمياه"), onBack = onBack) { padding ->
        val actions = rememberActions()
        val toast = toastOf()
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(t("A monthly supply contract: the company pays, the office boy receives, the employees order nothing.", "عقد توريد شهري: الشركة بتدفع، المسؤول بيستلم، والموظف مش بيطلب حاجة."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            // ---- what the company owes
            SectionTitle(t("Company account", "حساب الشركة"))
            SectionCard {
                StateContent(account) { a ->
                    LabeledRow(t("Outstanding", "المستحق"), egp(a.balance), emphasized = true)
                    LabeledRow(t("Invoiced", "المفوتر"), egp(a.invoiced))
                    LabeledRow(t("Paid", "المدفوع"), egp(a.paid))
                    a.entries.take(5).forEach { e ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(e.memo ?: e.kind, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(egp(e.amount), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // ---- the contracts
            SectionTitle(t("Contracts", "العقود"))
            SectionCard {
                StateContent(contracts) { rows ->
                    if (rows.isEmpty()) Text(t("No contract yet. Add one below: coffee, water, capsules or a cooler.", "مفيش عقد لسه. أضف واحد تحت: قهوة، مياه، كبسولات أو كولر."), style = MaterialTheme.typography.bodySmall)
                    rows.forEach { c ->
                        Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(c.product + " · " + c.vendorName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                OfficeStatusChip(c.status)
                            }
                            Text(t("${c.quantity} per month at ", "${c.quantity} شهرياً بسعر ") + egp(c.unitPrice) + t(" · day ", " · يوم ") + c.deliveryDay, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(t("Next delivery: ", "التسليم القادم: ") + (c.nextDeliveryOn ?: "—") + " · " + c.locationName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                TextButton(onClick = { actions.run(onSuccess = { deliveries.load(); contracts.load() }) { container.office.raiseSubscription(c.id) } }) { Text(t("Raise this month now", "أنشئ طلب الشهر الآن")) }
                                TextButton(onClick = { actions.run(onSuccess = { contracts.load() }) { container.office.patchSubscription(c.id, com.app.mealflow.core.network.OfficeSubscriptionPatch(status = if (c.status == "ACTIVE") "PAUSED" else "ACTIVE")) } }) {
                                    Text(if (c.status == "ACTIVE") t("Pause", "إيقاف مؤقت") else t("Resume", "تشغيل"))
                                }
                                TextButton(onClick = { ending = c }) { Text(t("End the contract", "إنهاء العقد")) }
                            }
                        }
                    }
                }
            }

            // ---- a new contract
            SectionTitle(t("New contract", "عقد جديد"))
            SectionCard {
                var productId by rememberSaveable { mutableStateOf("") }
                var vendor by rememberSaveable { mutableStateOf("") }
                var quantity by rememberSaveable { mutableStateOf("") }
                var price by rememberSaveable { mutableStateOf("") }
                var day by rememberSaveable { mutableStateOf("1") }
                var location by rememberSaveable { mutableStateOf<String?>(null) }
                StateContent(catalogue) { list ->
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        list.forEach { p -> FilterChip(selected = productId == p.id, onClick = { productId = p.id }, label = { Text(p.name) }) }
                    }
                    if (list.isEmpty()) Text(t("Add the product to the catalogue first (Stock tab).", "أضف المنتج للكتالوج الأول (تبويب المخزون)."), style = MaterialTheme.typography.bodySmall)
                }
                FormField(vendor, { vendor = it }, t("Supplier (Al Arosa, Nestlé water...)", "المورد (الأروسة، مياه نستله...)"))
                FormField(quantity, { quantity = it.filter(Char::isDigit).take(5) }, t("Quantity per month", "الكمية شهرياً"), keyboard = KeyboardType.Number)
                FormField(price, { price = it.filter { c -> c.isDigit() || c == '.' } }, t("Agreed unit price (EGP)", "سعر الوحدة المتفق عليه (جنيه)"), keyboard = KeyboardType.Decimal)
                FormField(day, { day = it.filter(Char::isDigit).take(2) }, t("Delivery day of the month (1-28)", "يوم التسليم في الشهر (١-٢٨)"), keyboard = KeyboardType.Number)
                StateContent(places) { locations -> LocationPicker(locations, location) { location = it } }
                Button(
                    enabled = productId.isNotBlank() && vendor.isNotBlank() && (quantity.toIntOrNull() ?: 0) > 0 && price.toDoubleOrNull() != null && location != null,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        actions.run(onSuccess = { contracts.load(); vendor = ""; quantity = ""; price = "" }) {
                            container.office.createSubscription(
                                OfficeSubscriptionRequest(productId, vendor.trim(), quantity.toIntOrNull() ?: 0, price.toDoubleOrNull() ?: 0.0, (day.toIntOrNull() ?: 1).coerceIn(1, 28), location.orEmpty()),
                            )
                        }
                    },
                ) { Text(t("Create the contract", "إنشاء العقد")) }
            }

            // ---- what the office boy has and has not confirmed
            SectionTitle(t("This month's deliveries", "تسليمات الشهر"))
            SectionCard {
                StateContent(deliveries) { rows ->
                    if (rows.isEmpty()) Text(t("Nothing raised yet. It happens by itself on the contract's day.", "مفيش طلبات لسه. بتتنشئ لوحدها في يوم العقد."), style = MaterialTheme.typography.bodySmall)
                    rows.take(12).forEach { d ->
                        Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(d.product + " · " + d.month, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                OfficeStatusChip(d.status)
                            }
                            Text(
                                t("Due ", "مستحق ") + d.dueOn + t(" · ordered ", " · مطلوب ") + d.orderedQuantity +
                                    (d.deliveredQuantity?.let { t(" · delivered ", " · وصل ") + it } ?: "") +
                                    (d.invoicedAmount?.let { t(" · invoiced ", " · فاتورة ") + egp(it) } ?: ""),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // ---- the invoices on the company account
            SectionTitle(t("Invoices", "الفواتير"))
            SectionCard {
                StateContent(invoices) { rows ->
                    if (rows.isEmpty()) Text(t("No invoice yet: one is issued when the office boy confirms what arrived.", "مفيش فواتير لسه: بتصدر لما المسؤول يأكد اللي وصل."), style = MaterialTheme.typography.bodySmall)
                    rows.take(12).forEach { i ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(i.number + " · " + i.product, style = MaterialTheme.typography.titleSmall)
                                Text(i.issuedOn + " · " + i.vendorName + " · " + egp(i.amount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (i.status == "PAID") Text(t("Paid", "مدفوعة"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            else TextButton(onClick = { actions.run(onSuccess = { invoices.load(); account.load() }) { container.office.paySubscriptionInvoice(i.id, "TRANSFER", null) } }) { Text(t("Mark paid", "تم الدفع")) }
                        }
                    }
                }
            }
        }

        ending?.let { contract ->
            var reason by rememberSaveable(contract.id) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { ending = null },
                title = { Text(t("End the contract", "إنهاء العقد")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(t("It stops from today. Deliveries that have not arrived are cancelled with your reason; anything already received keeps its invoice.",
                            "العقد بيقف من النهارده. التسليمات اللي لسه ما وصلتش بتتلغي بسببك، وأي حاجة استلمتها بيفضل فاتورتها."),
                            style = MaterialTheme.typography.bodySmall)
                        FormField(reason, { reason = it }, t("Reason (optional)", "السبب (اختياري)"))
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        actions.run(onSuccess = { ending = null; contracts.load(); deliveries.load() }) { container.office.cancelSubscription(contract.id, reason) }
                    }) { Text(t("End it", "أنهِ العقد")) }
                },
                dismissButton = { TextButton(onClick = { ending = null }) { Text(t("Cancel", "إلغاء")) } },
            )
        }
    }
}

/** The office boy's side: the deliveries waiting for him, and the quantity that actually arrived. */
@Composable
fun OfficeSubscriptionDeliveriesScreen(container: AppContainer, onBack: () -> Unit) {
    val data = rememberLoader("office-provider-subscriptions") { container.office.mySubscriptionDeliveries("OPEN") }
    ScreenScaffold(title = t("Coffee and water deliveries", "تسليمات القهوة والمياه"), onBack = onBack) { padding ->
        val actions = rememberActions()
        val toast = toastOf()
        StateContent(data, Modifier.padding(padding)) { rows ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (rows.isEmpty()) {
                    Text(t("Nothing waiting. The month's order arrives here on the contract's day.", "مفيش حاجة مستنية. طلب الشهر بيوصل هنا في يوم العقد."), style = MaterialTheme.typography.bodySmall)
                }
                rows.forEach { d ->
                    SectionCard {
                        Text(d.product + " · " + d.vendorName, style = MaterialTheme.typography.titleMedium)
                        Text(t("Ordered ", "مطلوب ") + d.orderedQuantity + t(" · due ", " · مستحق ") + d.dueOn + " · " + d.locationName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        var qty by rememberSaveable(d.id) { mutableStateOf(d.orderedQuantity.toString()) }
                        var photo by rememberSaveable(d.id) { mutableStateOf("") }
                        var note by rememberSaveable(d.id) { mutableStateOf("") }
                        FormField(qty, { qty = it.filter(Char::isDigit).take(5) }, t("What actually arrived", "اللي وصل فعلاً"), keyboard = KeyboardType.Number)
                        FormField(photo, { photo = it }, t("Photo of the delivery (link, optional)", "صورة التسليم (لينك، اختياري)"))
                        FormField(note, { note = it }, t("Note (optional)", "ملاحظة (اختياري)"))
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                actions.run(onSuccess = { data.load(); toast(tx("Confirmed", "تم التأكيد")) }) {
                                    container.office.confirmSubscriptionDelivery(d.id, qty.toIntOrNull() ?: 0, photo, note)
                                }
                            },
                        ) { Text(t("Confirm what arrived", "تأكيد اللي وصل")) }
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { actions.run(onSuccess = { data.load() }) { container.office.skipSubscriptionDelivery(d.id, note.ifBlank { null }) } },
                        ) { Text(t("Nothing arrived", "لم يصل شيء")) }
                    }
                }
            }
        }
    }
}
