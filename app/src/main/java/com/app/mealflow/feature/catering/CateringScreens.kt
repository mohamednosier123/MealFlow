package com.app.mealflow.feature.catering

import com.app.mealflow.core.ui.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import com.app.mealflow.core.network.CateringEventDto
import com.app.mealflow.core.network.CateringOfferDto
import com.app.mealflow.core.ui.BillRow
import com.app.mealflow.core.ui.DesignCard
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.PrimaryPill
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SecondaryPill
import com.app.mealflow.core.ui.SoftPill
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatePanel
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.core.ui.egp
import com.app.mealflow.core.ui.formatDay
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.latin
import com.app.mealflow.core.ui.moneyShort
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.tx
import com.app.mealflow.core.ui.toastOf

/**
 * Company catering, in the order the owner settled: the service coordinator opens the event with a date, a headcount
 * and a budget per person, collects offers from restaurants, the company owner approves and pays, the office receives
 * the food, and the invoice is on the company. It is never the employee's order and never out of an allowance.
 */
@Composable
fun CateringEventsScreen(container: AppContainer, onBack: () -> Unit, onOpenEvent: (String) -> Unit) {
    val vm = rememberLoader("catering-events") { container.catering.events() }
    val actions = rememberActions()
    val toast = toastOf()
    var create by remember { mutableStateOf(false) }
    val session by container.sessionStore.session.collectAsStateWithLifecycle(initialValue = null)
    // The service coordinator opens the event; the company owner approves and pays it.
    val current = session
    val canOpen = current != null && ("SERVICE_COORDINATOR" in current.roles || current.isCompanyAdmin)
    ScreenScaffold(title = t("Catering", "الكاترينج"), onBack = onBack, actions = {
        if (canOpen) TextButton(onClick = { create = true }) { Text(t("New event", "مناسبة جديدة")) }
    }) { padding ->
        StateContent(vm, Modifier.padding(padding)) { events ->
            if (events.isEmpty()) {
                StatePanel(
                    icon = Icons.Outlined.Restaurant,
                    title = t("No catering events yet", "مفيش مناسبات كاترينج لسه"),
                    body = t("Open an event with its date, headcount and budget per person, then collect offers from restaurants.", "افتح مناسبة بالتاريخ والعدد والميزانية للفرد، وبعدها اجمع عروض المطاعم."),
                    actionText = if (canOpen) t("New event", "مناسبة جديدة") else null,
                    onAction = { if (canOpen) create = true },
                )
            } else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(events, key = { it.id }) { event -> EventCard(event) { onOpenEvent(event.id) } }
            }
        }
    }
    if (create) {
        var title by rememberSaveable { mutableStateOf("") }
        var date by rememberSaveable { mutableStateOf(com.app.mealflow.core.ui.defaultDateTime(48)) }
        var headcount by rememberSaveable { mutableStateOf("") }
        var budget by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { create = false },
            title = { Text(t("New catering event", "مناسبة كاترينج جديدة")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormField(title, { title = it }, t("Event name", "اسم المناسبة"))
                    com.app.mealflow.core.ui.DateTimeField(date, { date = it }, t("Date and time", "التاريخ والوقت"))
                    FormField(headcount, { headcount = it.filter(Char::isDigit).take(4) }, t("Headcount", "عدد الأفراد"))
                    FormField(budget, { budget = it.filter { c -> c.isDigit() || c == '.' } }, t("Budget per person EGP", "الميزانية للفرد بالجنيه"))
                }
            },
            confirmButton = {
                TextButton(
                    enabled = title.isNotBlank() && (headcount.toIntOrNull() ?: 0) > 0 && (budget.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        actions.run(onSuccess = { create = false; vm.load(); toast(tx("Event created", "المناسبة اتفتحت")) }) {
                            container.catering.create(title.trim(), date, headcount.toInt(), budget.trim())
                        }
                    },
                ) { Text(t("Create", "إنشاء")) }
            },
            dismissButton = { TextButton(onClick = { create = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun EventCard(event: CateringEventDto, onClick: () -> Unit) {
    DesignCard {
        Text(event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
        SoftPill(cateringStatus(event.status), statusTone(event.status))
        Text(
            t("Event date ", "تاريخ المناسبة ") + runCatching { formatDay(java.time.LocalDate.parse(event.date.take(10))) }.getOrDefault(event.date),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            t("Headcount ", "العدد ") + latin(event.headcount) + t(" · budget ", " · ميزانية الفرد ") +
                stringResource(R.string.price_egp, moneyShort(event.perPersonBudget.amount)),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
        event.vendorName?.takeIf { it.isNotBlank() }?.let {
            Text(t("Restaurant: ", "المطعم: ") + it, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        }
        SecondaryPill(t("Open", "افتح"), onClick = onClick, modifier = Modifier.padding(top = 8.dp))
    }
}

/** What the company set aside for the whole event: the per-person budget times the headcount. */
private fun budgetTotal(event: CateringEventDto): String? {
    val per = event.perPersonBudget.amount.toBigDecimalOrNull() ?: return null
    return per.multiply(java.math.BigDecimal(event.headcount)).toPlainString()
}

@Composable
private fun statusTone(status: String) = when (status) {
    "APPROVED", "RECEIVED" -> MaterialTheme.colorScheme.primary
    "REJECTED", "CANCELLED" -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun cateringStatus(status: String): String = when (status) {
    "DRAFT" -> t("Collecting offers", "بيتجمع عروض")
    "OFFER_SELECTED" -> t("Offer chosen, waiting for the company", "اتختار عرض، مستني الشركة")
    "APPROVED" -> t("Approved by the company", "اتوافق عليها من الشركة")
    "RECEIVED" -> t("Received by the office", "اتستلمت في المكتب")
    "REJECTED" -> t("Rejected", "مرفوضة")
    "CANCELLED" -> t("Cancelled", "ملغية")
    else -> com.app.mealflow.core.ui.unknownCodeLabel(status)
}

/** One event: its offers, the company's approval, and the office's receipt with the invoice. */
@Composable
fun CateringEventScreen(eventId: String, container: AppContainer, onBack: () -> Unit) {
    val vm = rememberLoader("catering-$eventId") { container.catering.event(eventId) }
    val vendorsVm = rememberLoader("catering-vendors") { container.catalog.vendors() }
    val actions = rememberActions()
    val toast = toastOf()
    var addOffer by remember { mutableStateOf(false) }
    val session by container.sessionStore.session.collectAsStateWithLifecycle(initialValue = null)
    // Offers are the coordinator's job; the money is the company owner's; the receipt is the office's.
    val current = session
    val canCollectOffers = current != null && ("SERVICE_COORDINATOR" in current.roles || current.isCompanyAdmin)
    val canApprove = current?.isCompanyAdmin == true
    // the server refuses a receipt from OFFICE_PROVIDER (403), so the button follows the roles it does accept
    val canReceive = current != null && ("SERVICE_COORDINATOR" in current.roles || current.isCompanyAdmin)
    ScreenScaffold(title = t("Catering event", "مناسبة كاترينج"), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { event ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    DesignCard {
                        Text(event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                        SoftPill(cateringStatus(event.status), statusTone(event.status))
                        Text(
                            t("Event date ", "تاريخ المناسبة ") + runCatching { formatDay(java.time.LocalDate.parse(event.date.take(10))) }.getOrDefault(event.date),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
                        )
                        BillRow(t("Headcount", "العدد"), latin(event.headcount))
                        BillRow(t("Budget per person", "ميزانية الفرد"), stringResource(R.string.price_egp, moneyShort(event.perPersonBudget.amount)))
                        // The budget the company set for the whole event, so the chosen offer can be read against it.
                        budgetTotal(event)?.let { BillRow(t("Budget for the event", "ميزانية المناسبة"), stringResource(R.string.price_egp, moneyShort(it))) }
                        event.offerTotal?.let { total ->
                            BillRow(t("Cost of the chosen offer", "تكلفة العرض المختار"), stringResource(R.string.price_egp, moneyShort(total.amount)), emphasized = true)
                            budgetTotal(event)?.let { budget ->
                                val left = budget.toBigDecimalOrNull()?.subtract(total.amount.toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO)
                                BillRow(
                                    if ((left?.signum() ?: 0) < 0) t("Over the budget", "زيادة عن الميزانية") else t("Left from the budget", "الباقي من الميزانية"),
                                    stringResource(R.string.price_egp, moneyShort(left?.abs()?.toPlainString() ?: budget)),
                                )
                            }
                        }
                        if (event.approvedAt != null) {
                            BillRow(t("Approved by", "وافق عليها"), event.approvedBy.orEmpty())
                            Text(formatInstant(event.approvedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            event.offerTotal?.let {
                                Text(
                                    t("The company paid ", "الشركة دفعت ") + stringResource(R.string.price_egp, moneyShort(it.amount)),
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Text(
                            t("The company approves and pays this bill; it is not on the employee and not from an allowance.", "الشركة هي اللي بتوافق وبتدفع الفاتورة دي؛ مش على الموظف ومش من البدل."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item { Text(t("Offers", "العروض"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                items(event.offers, key = { it.id }) { offer ->
                    OfferCard(offer, canSelect = event.status == "DRAFT" && canCollectOffers) {
                        actions.run(onSuccess = { vm.load() }) { container.catering.selectOffer(event.id, offer.id) }
                    }
                }
                if (canCollectOffers) item { SecondaryPill(t("Add an offer from a restaurant", "ضيف عرض من مطعم"), onClick = { addOffer = true }) }
                item {
                    when (event.status) {
                        "OFFER_SELECTED" -> if (canApprove) PrimaryPill(t("Approve and pay", "موافقة ودفع"), onClick = {
                            actions.run(onSuccess = { vm.load(); toast(tx("Approved", "اتوافق عليها")) }) { container.catering.approve(event.id) }
                        })
                        "APPROVED" -> if (canReceive) PrimaryPill(t("The office received it", "المكتب استلم"), onClick = {
                            actions.run(onSuccess = { vm.load(); toast(tx("Recorded as received", "اتسجلت كاستلام")) }) { container.catering.receive(event.id) }
                        })
                        else -> Unit
                    }
                }
                if (event.status == "RECEIVED") {
                    item {
                        DesignCard {
                            Text(t("Received by the office", "اتستلمت في المكتب"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            event.receivedAt?.let { Text(formatInstant(it), style = MaterialTheme.typography.bodySmall) }
                            event.invoiceNumber?.let { BillRow(t("Invoice", "الفاتورة"), it) }
                            Text(t("The invoice is on the company.", "الفاتورة على الشركة."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (addOffer) {
        val vendors = ((vendorsVm.state.collectAsStateWithLifecycle().value) as? UiState.Success)?.data.orEmpty()
        var vendorId by remember { mutableStateOf(vendors.firstOrNull()?.id.orEmpty()) }
        var perPerson by rememberSaveable { mutableStateOf("") }
        var summary by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addOffer = false },
            title = { Text(t("Add an offer", "ضيف عرض")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vendors.isEmpty()) Text(t("No restaurants available.", "مفيش مطاعم متاحة."))
                    vendors.forEach { vendor ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.RadioButton(selected = vendorId == vendor.id, onClick = { vendorId = vendor.id })
                            Text(vendor.displayName(), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    FormField(perPerson, { perPerson = it.filter { c -> c.isDigit() || c == '.' } }, t("Price per person EGP", "السعر للفرد بالجنيه"))
                    FormField(summary, { summary = it }, t("What is in it", "المحتوى"))
                }
            },
            confirmButton = {
                TextButton(
                    enabled = vendorId.isNotBlank() && (perPerson.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        actions.run(onSuccess = { addOffer = false; vm.load() }) {
                            container.catering.addOffer(eventId, vendorId, perPerson.trim(), summary.trim().takeIf { it.isNotBlank() })
                        }
                    },
                ) { Text(t("Add", "إضافة")) }
            },
            dismissButton = { TextButton(onClick = { addOffer = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun OfferCard(offer: CateringOfferDto, canSelect: Boolean, onSelect: () -> Unit) {
    DesignCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(offer.vendorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            if (offer.selected) SoftPill(t("Chosen", "مختار"), MaterialTheme.colorScheme.primary)
        }
        BillRow(t("Per person", "للفرد"), stringResource(R.string.price_egp, moneyShort(offer.perPerson.amount)))
        BillRow(t("Total", "الإجمالي"), stringResource(R.string.price_egp, moneyShort(offer.total.amount)), emphasized = true)
        offer.menuSummary?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        }
        if (canSelect && !offer.selected) SecondaryPill(t("Choose this offer", "اختار العرض ده"), onClick = onSelect, modifier = Modifier.padding(top = 6.dp))
    }
}
