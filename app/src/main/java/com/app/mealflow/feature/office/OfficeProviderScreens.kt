package com.app.mealflow.feature.office

import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.extra
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.ui.text.input.KeyboardType
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.OfficeAccountRowDto
import com.app.mealflow.core.network.OfficeManagedProductDto
import com.app.mealflow.core.network.OfficeOrderDto
import com.app.mealflow.core.network.OfficeProductRequest
import com.app.mealflow.core.network.OfficeRequestDto
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.HeroCard
import com.app.mealflow.core.ui.ItemCard
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.Stat
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.numberText
import com.app.mealflow.core.ui.rememberLoader
import kotlinx.coroutines.delay
import java.util.UUID

/** The office boy's workplace: incoming orders, product requests, stock and collections, with his own numbers on top. */
@Composable
fun OfficeProviderScreen(container: AppContainer, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val me = container.sessionStore.session.collectAsStateWithLifecycle(initialValue = null).value
    // Stock, accounts and credit are the office staff's own books: the server answers "office staff only" to anyone
    // else, so those tabs are not offered where the only possible answer is a refusal.
    val ownBooks = me != null && (me.isOfficeProvider || me.isCompanyAdmin || me.isPlatformAdmin)
    // The numbers on top are those same books. A coordinator reads the queue and nothing else, so asking for them would
    // put a permission error above a screen that is working: a section that has nothing to show shows nothing.
    val perf = rememberLoader("office-performance-$ownBooks") { if (ownBooks) container.office.performance() else com.app.mealflow.core.network.OfficePerformanceDto() }
    // His own sales are his business, and they are asked for on their own so they never sit among the company's figures.
    val sales = rememberLoader("office-my-sales-$ownBooks") { if (ownBooks) container.office.mySales() else com.app.mealflow.core.network.OfficeMySalesDto() }
    val tabs = buildList {
        add(t("Orders", "الطلبات"))
        add(t("Requests", "طلبات المنتجات"))
        if (ownBooks) {
            add(t("Stock", "المخزون"))
            add(t("Accounts", "الحسابات"))
            add(t("Credit", "الآجل"))
        }
    }
    val current = tab.coerceIn(0, tabs.lastIndex)
    ScreenScaffold(title = t("Office dashboard", "لوحة المكتب"), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (ownBooks) StateContentInline(perf) { p ->
                Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    // These are the company's numbers: what it pays through him.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Stat(t("Completed", "المكتمل"), numberText(p.completed.toString()), Modifier.weight(1f), labelLines = 2)
                        Stat(t("Avg. prep", "متوسط التجهيز"), p.avgPrepMinutes?.let { numberText("%.0f".format(it)) + " " + t("min", "د") } ?: "—", Modifier.weight(1f), labelLines = 2)
                        Stat(t("Company items handed over", "حاجات الشركة اللي سلمتها"), numberText(p.companyFreeItems.toString()), Modifier.weight(1f), labelLines = 2)
                        Stat(t("On the company's tab", "آجل على الشركة"), egp(p.companyDeferred), Modifier.weight(1f), labelLines = 2)
                    }
                    // His own money, under its own heading: sales he made and what people still owe him for them.
                    StateContentInline(sales) { m ->
                        Text(t("My sales", "مبيعاتي"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            Stat(t("Sold", "اللي بعته"), egp(m.totalSales), Modifier.weight(1f), labelLines = 2)
                            Stat(t("Owed to me", "لسه عليهم"), egp(m.outstandingCollections), Modifier.weight(1f), labelLines = 2)
                        }
                    }
                }
            }
            ScrollableTabRow(selectedTabIndex = current, edgePadding = Spacing.xs) {
                tabs.forEachIndexed { i, label ->
                    Tab(selected = current == i, onClick = { tab = i }, text = { Text(label) })
                }
            }
            when (current) {
                0 -> ProviderOrdersTab(container, readOnly = !ownBooks)
                1 -> ProviderRequestsTab(container, readOnly = !ownBooks)
                2 -> ProviderStockTab(container)
                3 -> ProviderAccountsTab(container)
                else -> ProviderCreditTab(container)
            }
        }
    }
}

@Composable
private fun ProviderOrdersTab(container: AppContainer, readOnly: Boolean = false) {
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    val vm = rememberLoader("po-${status ?: "all"}") { container.office.providerOrders(status) }
    LaunchedEffect(status) { while (true) { delay(20_000); vm.load() } }
    val actions = rememberActions()
    var rejecting by remember { mutableStateOf<OfficeOrderDto?>(null) }
    var handingOver by remember { mutableStateOf<OfficeOrderDto?>(null) }
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            FilterChip(selected = status == null, onClick = { status = null }, label = { Text(t("All", "الكل")) })
            listOf("PENDING", "ACCEPTED", "PREPARING", "READY_FOR_DELIVERY", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED").forEach { s ->
                FilterChip(selected = status == s, onClick = { status = s }, label = { Text(statusLabel(s)) })
            }
        }
        StateContent(vm) { list ->
            if (list.isEmpty()) EmptyView(t("No orders.", "مفيش طلبات."))
            else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(list, key = { it.id }) { o ->
                    SectionCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(o.employeeName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            OfficeStatusChip(o.status)
                        }
                        Text(o.locationName + (o.locationNote?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        o.items.forEach { LabeledRow("${it.quantity} x ${it.name}", egp(it.lineTotal)) }
                        o.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        LabeledRow(methodLabel(o.paymentMethod), egp(o.total), emphasized = true)
                        // IMMEDIATE is the code the server retired for the same thing CASH means now
                        if (o.paymentMethod in listOf("CASH", "IMMEDIATE") && o.status in listOf("READY_FOR_DELIVERY", "OUT_FOR_DELIVERY")) Text(t("Collect ", "حصّل ") + egp(o.total) + t(" on delivery", " عند التسليم"), color = MaterialTheme.colorScheme.primary)
                        // Reading the queue is not running it: a coordinator sees the orders and their states, and the
                        // buttons that move one belong to the office boy and the administrator.
                        if (!readOnly) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            when (o.status) {
                                "PENDING" -> { ActionButton(t("Accept", "قبول")) { actions.run(onSuccess = vm::load) { container.office.orderAction(o.id, "accept") } }; ActionButton(t("Reject", "رفض"), false) { rejecting = o } }
                                "ACCEPTED" -> ActionButton(t("Start preparing", "بدء التجهيز")) { actions.run(onSuccess = vm::load) { container.office.orderAction(o.id, "prepare") } }
                                "PREPARING" -> ActionButton(t("Ready", "جاهز")) { actions.run(onSuccess = vm::load) { container.office.orderAction(o.id, "ready") } }
                                "READY_FOR_DELIVERY" -> { ActionButton(t("On the way", "في الطريق"), false) { actions.run(onSuccess = vm::load) { container.office.orderAction(o.id, "dispatch") } }; ActionButton(t("Delivered", "تم التسليم")) { handingOver = o } }
                                "OUT_FOR_DELIVERY" -> ActionButton(t("Delivered", "تم التسليم")) { handingOver = o }
                            }
                        }
                    }
                }
            }
        }
    }
    rejecting?.let { o -> ReasonDialog(t("Reject this order", "رفض الطلب"), onDismiss = { rejecting = null }) { reason -> rejecting = null; actions.run(onSuccess = vm::load) { container.office.orderAction(o.id, "reject", reason) } } }
    handingOver?.let { o ->
        HandoverDialog(o, onDismiss = { handingOver = null }) { photo, collected ->
            handingOver = null
            actions.run(onSuccess = vm::load) { container.office.deliverWithHandover(o.id, photo, collected) }
        }
    }
}

/** Delivery is the handover: a photo that it happened, and the cash he actually took. */
@Composable
private fun HandoverDialog(order: OfficeOrderDto, onDismiss: () -> Unit, onConfirm: (String?, Double?) -> Unit) {
    var photo by rememberSaveable { mutableStateOf("") }
    var cash by rememberSaveable { mutableStateOf(if (order.paymentMethod == "CASH") "%.2f".format(order.total) else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Hand over the order", "تسليم الطلب")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(t("A photo of the handover, and the cash you actually took. Leave the cash empty if you took none.", "صورة التسليم، والكاش اللي استلمته فعلاً. سيب الكاش فاضي لو ماخدتش حاجة."), style = MaterialTheme.typography.bodySmall)
                FormField(photo, { photo = it }, t("Photo link (optional)", "لينك الصورة (اختياري)"))
                FormField(cash, { cash = it.filter { c -> c.isDigit() || c == '.' } }, t("Cash collected (EGP)", "الكاش المستلم (جنيه)"), keyboard = androidx.compose.ui.text.input.KeyboardType.Number)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(photo.ifBlank { null }, cash.toDoubleOrNull()) }) { Text(t("Delivered", "تم التسليم")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "إلغاء")) } },
    )
}

/** Who owes him money, and who is late. */
@Composable
private fun ProviderCreditTab(container: AppContainer) {
    val vm = rememberLoader("provider-credit") { container.office.providerCredit() }
    val owed = rememberLoader("provider-reimbursements") { container.office.reimbursements() }
    val session by container.sessionStore.session.collectAsStateWithLifecycle(initialValue = null)
    val actions = rememberActions()
    val context = androidx.compose.ui.platform.LocalContext.current
    StateContent(vm) { rows ->
        // he is reminded on his own phone the morning after a debt goes late
        com.app.mealflow.core.reminders.CreditReminders.scheduleForProvider(context, rows)
        // The three numbers are the whole of his own money: still owed to him, already in his hand, and given back
        // because the thing it was taken for never happened. They are read off the same rows the list shows.
        val owedToHim = rows.filter { it.status == "DUE" }.sumOf { it.amount }
        val collected = rows.filter { it.status == "PAID" }.sumOf { it.amount }
        val givenBack = rows.filter { it.status == "REFUNDED" }.sumOf { it.amount }
        if (rows.isEmpty()) EmptyView(t("Nobody owes you anything.", "محدش عليه حاجة."))
        else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            item {
                HeroCard {
                    Text(t("Still owed to you", "لسه عليهم لك"), style = MaterialTheme.typography.labelLarge)
                    Text(egp(owedToHim), style = MaterialTheme.typography.displaySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Stat(t("In your hand", "اتحصّل"), egp(collected), Modifier.weight(1f), labelLines = 2)
                        Stat(t("Given back to employees", "رجّعت للموظفين"), egp(givenBack), Modifier.weight(1f), labelLines = 2)
                    }
                }
            }
            items(rows, key = { it.id }) { c ->
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(c.employeeName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        com.app.mealflow.core.ui.StatusChip(
                            when {
                                c.status == "REFUNDED" -> t("Returned", "اترجعت")
                                c.refundDue -> t("To be given back", "لازم ترجّعها")
                                c.status == "PAID" -> t("Paid", "مدفوع")
                                c.overdue -> t("Late", "متأخر")
                                else -> t("Due", "مستحق")
                            },
                            when {
                                c.status == "REFUNDED" -> MaterialTheme.colorScheme.onSurfaceVariant
                                c.refundDue -> MaterialTheme.colorScheme.error
                                c.status == "PAID" -> MaterialTheme.extra.success
                                c.overdue -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.extra.warning
                            },
                        )
                    }
                    LabeledRow(t("Amount", "المبلغ"), egp(c.amount), emphasized = true)
                    // the server sends the date as an ISO day; the screen says it the way every other screen does
                    c.dueDate?.let { LabeledRow(t("Due date", "تاريخ الاستحقاق"), com.app.mealflow.core.ui.formatDay(java.time.LocalDate.parse(it.take(10)))) }
                    // Confirming the money is a one-time act: once it is recorded the button is still there, shut, so
                    // the screen says the money came in instead of offering to record it again.
                    ActionButton(t("Payment received", "استلمت المبلغ"), enabled = c.status == "DUE") {
                        if (c.status == "DUE") actions.run(onSuccess = vm::load) { container.office.markCreditPaid(c.id) }
                    }
                    // He does not confirm this one: the money was never his, and the person who paid it is the one who
                    // says he got it back. His side only shows that it went back, and when.
                    if (c.status == "REFUNDED") {
                        c.refundedAt?.let { LabeledRow(t("Returned on", "اترجعت في"), com.app.mealflow.core.ui.formatInstant(it)) }
                        c.refundReason?.takeIf { it.isNotBlank() }?.let { LabeledRow(t("Why", "السبب"), it) }
                    }
                }
            }
            // free items the company covers: what he paid is owed back to him, not lost
            item {
                StateContent(owed) { list ->
                    if (list.isNotEmpty()) {
                        SectionTitle(t("The company owes you", "الشركة عليها لك"))
                        list.forEach { r ->
                            SectionCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(r.providerName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    com.app.mealflow.core.ui.StatusChip(
                                        if (r.status == "SETTLED") t("Settled", "اتسدد") else t("Owed to you", "مستحق لك"),
                                        if (r.status == "SETTLED") MaterialTheme.extra.success else MaterialTheme.extra.warning,
                                    )
                                }
                                LabeledRow(t("Amount", "المبلغ"), egp(r.amount), emphasized = true)
                                if (r.status == "DUE" && session?.isCompanyAdmin == true) {
                                    ActionButton(t("Mark settled", "تم السداد")) { actions.run(onSuccess = { owed.load() }) { container.office.settleReimbursement(r.id) } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionButton(label: String, primary: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    if (primary) Button(onClick = onClick, enabled = enabled) { Text(label) } else OutlinedButton(onClick = onClick, enabled = enabled) { Text(label) }
}

@Composable
private fun ProviderRequestsTab(container: AppContainer, readOnly: Boolean = false) {
    // The other side of the same number the employee reads: what he has given back, and for what.
    var onlyOpen by rememberSaveable { mutableStateOf(true) }
    val vm = rememberLoader("pr-all") { container.office.providerRequests() }
    LaunchedEffect(Unit) { while (true) { delay(20_000); vm.load() } }
    val actions = rememberActions()
    var pricing by remember { mutableStateOf<Pair<OfficeRequestDto, String>?>(null) }     // request and "quote" or "ready"
    var refusing by remember { mutableStateOf<Pair<OfficeRequestDto, String>?>(null) }    // request and "reject" or "unavailable"
    var buying by remember { mutableStateOf<OfficeRequestDto?>(null) }                     // who paid the supplier
    var returning by remember { mutableStateOf<OfficeRequestDto?>(null) }                  // the item came back after delivery
    Column {
        Row(Modifier.padding(Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            FilterChip(selected = onlyOpen, onClick = { onlyOpen = true }, label = { Text(t("Open", "المفتوحة")) })
            FilterChip(selected = !onlyOpen, onClick = { onlyOpen = false }, label = { Text(t("All", "الكل")) })
        }
        StateContent(vm) { all ->
            val list = if (onlyOpen) all.filter { it.status !in listOf("DELIVERED", "REJECTED", "UNAVAILABLE", "CANCELLED") } else all
            if (list.isEmpty()) EmptyView(t("No requests.", "مفيش طلبات."))
            else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(list, key = { it.id }) { r ->
                    SectionCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(r.name + " ×" + r.quantity, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            OfficeStatusChip(r.status)
                        }
                        Text(r.employeeName + " · " + r.locationName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        r.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        r.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        // Every live price is listed: three can stand at once, and the office boy needs to see which of
                        // his offers the person is actually choosing between.
                        val live = r.quotations.filter { it.status == "PROPOSED" }
                        if (r.approvedTotal != null) LabeledRow(t("Approved price", "السعر الموافق عليه"), egp(r.approvedTotal), emphasized = true)
                        else live.forEach { q ->
                            LabeledRow(t("Offered (waiting for the employee)", "معروض (في انتظار الموظف)") + (q.alternative?.takeIf { it.isNotBlank() }?.let { " · " + it } ?: ""), egp(q.total))
                        }
                        r.purchasePaymentMethod?.takeIf { it.isNotBlank() }?.let {
                            LabeledRow(t("Paid the supplier", "دفع للمورد"), com.app.mealflow.core.ui.paymentMethodLabel(it))
                        }
                        if (!readOnly) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            when (r.status) {
                                "REQUESTED" -> { ActionButton(t("Review", "مراجعة")) { actions.run(onSuccess = vm::load) { container.office.requestAction(r.id, "review") } }
                                    ActionButton(t("Propose price", "اقتراح سعر")) { pricing = r to "quote" } }
                                "UNDER_REVIEW" -> ActionButton(t("Propose price", "اقتراح سعر")) { pricing = r to "quote" }
                                "PRICE_PROPOSED" -> ActionButton(t("New price", "سعر جديد"), false) { pricing = r to "quote" }
                                "APPROVED" -> ActionButton(t("Start buying", "بدء الشراء")) { buying = r }
                                "PURCHASING" -> ActionButton(t("Bought - ready", "تم الشراء - جاهز")) { pricing = r to "ready" }
                                "READY" -> ActionButton(t("Delivered", "تم التسليم")) { actions.run(onSuccess = vm::load) { container.office.requestAction(r.id, "deliver") } }
                                // Wrong, damaged, not what was asked for: the money he took for it is the employee's again.
                                "DELIVERED" -> ActionButton(t("Returned", "مرتجع"), false) { returning = r }
                            }
                            if (r.status in listOf("REQUESTED", "UNDER_REVIEW", "PRICE_PROPOSED")) {
                                ActionButton(t("Not available", "غير متاح"), false) { refusing = r to "unavailable" }
                                ActionButton(t("Reject", "رفض"), false) { refusing = r to "reject" }
                                // nobody answered: close it instead of leaving it stuck for ever
                                ActionButton(t("Close it", "اقفله"), false) { actions.run(onSuccess = vm::load) { container.office.closeRequest(r.id, null) } }
                            }
                        }
                    }
                }
            }
        }
    }
    pricing?.let { (r, kind) ->
        PriceDialog(
            title = if (kind == "quote") t("Price for ", "السعر لـ ") + r.name else t("Final price of ", "السعر النهائي لـ ") + r.name,
            hint = if (kind == "ready") t("If it differs from the approved price the employee must approve again.", "لو مختلف عن السعر الموافق عليه الموظف لازم يوافق تاني.") else null,
            initial = if (kind == "ready") r.approvedTotal else null, askNote = kind == "quote", onDismiss = { pricing = null },
        ) { total, note ->
            pricing = null
            actions.run(onSuccess = vm::load) { if (kind == "quote") container.office.quote(r.id, total, note) else container.office.markReady(r.id, total) }
        }
    }
    buying?.let { r ->
        var paidBy by rememberSaveable(r.id) { mutableStateOf("CASH") }
        AlertDialog(
            onDismissRequest = { buying = null },
            title = { Text(t("Who paid the supplier?", "مين دفع للمورد؟")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    // Cash comes out of his pocket and the company pays him back; deferred sits on the company.
                    FilterChip(selected = paidBy == "CASH", onClick = { paidBy = "CASH" }, label = { Text(t("I paid the supplier", "دفعت للمورد")) })
                    if (paidBy == "CASH") Text(t("The company pays you back from the float.", "الشركة بترجّعلك المبلغ من العهدة."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilterChip(selected = paidBy == "DEFERRED", onClick = { paidBy = "DEFERRED" }, label = { Text(t("On the company's account", "على حساب الشركة")) })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val method = paidBy
                    buying = null
                    actions.run(onSuccess = { vm.load() }) { container.office.requestAction(r.id, "purchase", method) }
                }) { Text(t("Start buying", "بدء الشراء")) }
            },
            dismissButton = { TextButton(onClick = { buying = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    returning?.let { r ->
        ReasonDialog(t("Why did it go back?", "ليه رجع؟"), onDismiss = { returning = null }) { reason ->
            returning = null
            actions.run(onSuccess = vm::load) { container.office.returnRequest(r.id, reason) }
        }
    }
    refusing?.let { (r, kind) ->
        ReasonDialog(if (kind == "reject") t("Reject this request", "رفض الطلب") else t("Mark as not available", "غير متاح"), onDismiss = { refusing = null }) { reason ->
            refusing = null
            actions.run(onSuccess = vm::load) { if (kind == "reject") container.office.rejectRequest(r.id, reason) else container.office.unavailable(r.id, reason, null) }
        }
    }
}

@Composable
private fun ProviderStockTab(container: AppContainer) {
    val vm = rememberLoader("po-stock") { container.office.inventory() }
    val actions = rememberActions()
    var adding by remember { mutableStateOf(false) }
    var restock by remember { mutableStateOf<OfficeManagedProductDto?>(null) }
    var repricing by remember { mutableStateOf<OfficeManagedProductDto?>(null) }
    StateContent(vm) { list ->
        LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            item { Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text(t("Add a product", "إضافة منتج")) } }
            items(list, key = { it.id }) { p ->
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            Text(p.categoryName + " · " + egp(p.price), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (p.lowStock) StatusChip(t("Low stock", "مخزون قليل"), MaterialTheme.colorScheme.error)
                        Switch(checked = p.available, onCheckedChange = { on -> actions.run(onSuccess = vm::load) { container.office.patchProduct(p.id, null, on) } })
                    }
                    Text(if (p.madeToOrder) t("Made to order", "بيتجهز عند الطلب") else if (!p.trackStock) t("Stock not tracked", "المخزون غير متابَع") else t("In stock: ", "المتاح: ") + p.stockQty + " (" + t("minimum ", "الحد الأدنى ") + p.minStock + ")", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        FilledTonalButton(onClick = { restock = p }) { Text(t("Change stock", "تعديل المخزون")) }
                        OutlinedButton(onClick = { repricing = p }) { Text(t("Change price", "تعديل السعر")) }
                    }
                }
            }
        }
    }
    if (adding) AddProductDialog(container, onDismiss = { adding = false }) { r -> adding = false; actions.run(onSuccess = vm::load) { container.office.createProduct(r) } }
    restock?.let { p ->
        NumberDialog(t("Change stock of ", "تعديل مخزون ") + p.name, t("Add (+) or remove (−) units", "أضف (+) أو اخصم (−) وحدات"), onDismiss = { restock = null }, signed = true) { v ->
            restock = null
            actions.run(onSuccess = vm::load) { container.office.changeStock(p.id, v.toInt(), if (v > 0) "RESTOCK" else "ADJUSTMENT") }
        }
    }
    repricing?.let { p ->
        NumberDialog(t("New price of ", "السعر الجديد لـ ") + p.name, t("Price in EGP", "السعر بالجنيه"), onDismiss = { repricing = null }, initial = p.price.toString()) { v ->
            repricing = null
            actions.run(onSuccess = vm::load) { container.office.patchProduct(p.id, v, null) }
        }
    }
}

@Composable
private fun ProviderAccountsTab(container: AppContainer) {
    val vm = rememberLoader("po-accounts") { container.office.accounts() }
    val actions = rememberActions()
    var collecting by remember { mutableStateOf<OfficeAccountRowDto?>(null) }
    StateContent(vm) { list ->
        if (list.isEmpty()) EmptyView(t("No employees yet.", "مفيش موظفين لسه."))
        else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            items(list, key = { it.employeeId }) { a ->
                ItemCard {
                    Column(Modifier.weight(1f)) {
                        Text(a.fullName, style = MaterialTheme.typography.titleSmall)
                        if (a.overdue > 0) Text(t("Overdue: ", "متأخر: ") + egp(a.overdue), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Text(egp(a.balance), style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
                    if (a.balance > 0) FilledTonalButton(onClick = { collecting = a }) { Text(t("Collect", "تحصيل")) }
                }
            }
        }
    }
    collecting?.let { a ->
        val key = remember(a.employeeId) { UUID.randomUUID().toString() }
        CollectDialog(a, onDismiss = { collecting = null }) { amount, method, reference ->
            collecting = null
            actions.run(onSuccess = vm::load) { container.office.collect(a.employeeId, amount, method, reference, key) }
        }
    }
}

// ------------------------------------------------------------------ small dialogs

@Composable
internal fun ReasonDialog(title: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { FormField(reason, { reason = it }, t("Reason (optional)", "السبب (اختياري)")) },
        confirmButton = { TextButton(onClick = { onConfirm(reason) }) { Text(t("Confirm", "تأكيد")) } }, dismissButton = { TextButton(onClick = onDismiss) { Text(t("Back", "رجوع")) } })
}

@Composable
internal fun PriceDialog(title: String, hint: String?, initial: Double?, askNote: Boolean, onDismiss: () -> Unit, onConfirm: (Double, String?) -> Unit) {
    var total by remember { mutableStateOf(initial?.toString() ?: "") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                FormField(total, { total = it }, t("Total price (EGP)", "السعر الإجمالي (جنيه)"), keyboard = KeyboardType.Decimal)
                if (askNote) FormField(note, { note = it }, t("Note (optional)", "ملاحظة (اختياري)"))
            }
        },
        confirmButton = { TextButton(enabled = (total.toDoubleOrNull() ?: 0.0) > 0, onClick = { onConfirm(total.toDouble(), note.ifBlank { null }) }) { Text(t("Send", "إرسال")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Back", "رجوع")) } },
    )
}

@Composable
internal fun NumberDialog(title: String, label: String, onDismiss: () -> Unit, signed: Boolean = false, initial: String = "", onConfirm: (Double) -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = { FormField(v, { v = it }, label, keyboard = if (signed) KeyboardType.Number else KeyboardType.Decimal) },
        confirmButton = { TextButton(enabled = v.toDoubleOrNull() != null && v.toDouble() != 0.0, onClick = { onConfirm(v.toDouble()) }) { Text(t("Save", "حفظ")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Back", "رجوع")) } },
    )
}

@Composable
private fun CollectDialog(a: OfficeAccountRowDto, onDismiss: () -> Unit, onConfirm: (Double, String, String?) -> Unit) {
    var amount by remember { mutableStateOf(a.balance.toString()) }
    var method by remember { mutableStateOf("CASH") }
    var reference by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(t("Collect from ", "تحصيل من ") + a.fullName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(t("Owed: ", "المستحق: ") + egp(a.balance), style = MaterialTheme.typography.bodyMedium)
                FormField(amount, { amount = it }, t("Amount (EGP)", "المبلغ (جنيه)"), keyboard = KeyboardType.Decimal)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    FilterChip(selected = method == "CASH", onClick = { method = "CASH" }, label = { Text(t("Cash", "نقداً")) })
                    FilterChip(selected = method == "TRANSFER", onClick = { method = "TRANSFER" }, label = { Text(t("Transfer", "تحويل")) })
                }
                FormField(reference, { reference = it }, t("Reference (optional)", "مرجع (اختياري)"))
            }
        },
        confirmButton = { TextButton(enabled = (amount.toDoubleOrNull() ?: 0.0) > 0, onClick = { onConfirm(amount.toDouble(), method, reference.ifBlank { null }) }) { Text(t("Record payment", "تسجيل الدفعة")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Back", "رجوع")) } },
    )
}

@Composable
private fun AddProductDialog(container: AppContainer, onDismiss: () -> Unit, onConfirm: (OfficeProductRequest) -> Unit) {
    val categories = rememberLoader("po-categories") { container.office.categories() }
    val state by categories.state.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var stock by remember { mutableStateOf("0") }
    var minimum by remember { mutableStateOf("0") }
    var madeToOrder by remember { mutableStateOf(false) }
    var free by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf<String?>(null) }
    val list = (state as? com.app.mealflow.core.ui.UiState.Success)?.data.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(t("Add a product", "إضافة منتج")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FormField(name, { name = it }, t("Name", "الاسم"))
                FormField(price, { price = it }, t("Price (EGP)", "السعر (جنيه)"), keyboard = KeyboardType.Decimal)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    list.forEach { c -> FilterChip(selected = category == c.id, onClick = { category = c.id }, label = { Text(c.name) }) }
                }
                if (list.isEmpty()) Text(t("Ask an administrator to add a category first.", "اطلب من المسؤول يضيف قسم الأول."), style = MaterialTheme.typography.bodySmall)
                FormField(stock, { stock = it.filter(Char::isDigit) }, t("Units in stock", "الوحدات المتاحة"), keyboard = KeyboardType.Number)
                FormField(minimum, { minimum = it.filter(Char::isDigit) }, t("Low-stock alert at", "تنبيه المخزون عند"), keyboard = KeyboardType.Number)
                Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = madeToOrder, onCheckedChange = { madeToOrder = it }); Text(t("Made to order (no stock limit)", "بيتجهز عند الطلب (من غير حد مخزون)"), modifier = Modifier.padding(start = Spacing.xs)) }
                // a free product is the company's: it never reaches the employee's tab
                Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = free, onCheckedChange = { free = it }); Text(t("Free - the company covers it", "مجاني - الشركة بتتحملها"), modifier = Modifier.padding(start = Spacing.xs)) }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && category != null && (price.toDoubleOrNull() ?: -1.0) >= 0, onClick = {
                onConfirm(OfficeProductRequest(category!!, name.trim(), price.toDouble(), stock.toIntOrNull() ?: 0, minimum.toIntOrNull() ?: 0, madeToOrder, free))
            }) { Text(t("Add", "إضافة")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Back", "رجوع")) } },
    )
}
