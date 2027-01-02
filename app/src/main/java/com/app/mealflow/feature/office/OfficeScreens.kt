package com.app.mealflow.feature.office

import kotlinx.coroutines.launch
import com.app.mealflow.core.network.userMessage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.OfficeCreateRequest
import com.app.mealflow.core.network.OfficeLocationDto
import com.app.mealflow.core.network.OfficeOrderDto
import com.app.mealflow.core.network.OfficeProductDto
import com.app.mealflow.core.network.OfficeRequestDto
import com.app.mealflow.core.network.Session
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.HeroCard
import com.app.mealflow.core.ui.ItemCard
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.QuantityStepper
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.SoftPill
import com.app.mealflow.core.ui.SoftProgress
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.Stat
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.extra
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf
import kotlinx.coroutines.delay
import java.util.UUID

/** The front door of Office Services: what an employee can do, and (for office staff and administrators) their own work areas. */
@Composable
fun OfficeHomeScreen(container: AppContainer, session: Session, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val vm = rememberLoader("office-settings") { container.office.settings() }
    val creditVm = rememberLoader("office-my-credit") { container.office.myCredit() }
    ScreenScaffold(title = t("Office Services", "خدمات المكتب"), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { settings ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                val staff = "OFFICE_PROVIDER" in session.roles || session.isCompanyAdmin
                if (!settings.enabled && !session.isCompanyAdmin) {
                    SectionCard { Text(t("Office Services are not switched on for your company yet.", "خدمات المكتب لسه مش متفعّلة في شركتك."), style = MaterialTheme.typography.bodyLarge) }
                } else {
                    OfficeTile(Icons.Default.Storefront, t("Browse products", "تصفّح المنتجات"), t("Tea, coffee, snacks and supplies available in the office", "شاي وقهوة وسناكس ومستلزمات متاحة في المكتب")) { onNavigate("office/catalog") }
                    OfficeTile(Icons.Default.AddShoppingCart, t("Request a product", "اطلب منتج مش موجود"), t("Ask the office to buy something that is not in the list", "اطلب من المكتب يشتري حاجة مش في القايمة")) { onNavigate("office/request/new") }
                    OfficeTile(Icons.Default.History, t("My office orders", "طلباتي من المكتب"), t("Follow orders and product requests", "تابع الطلبات وطلبات المنتجات")) { onNavigate("office/orders") }
                    // everyone receives gifts; only the people who run a campaign get the campaign screen
                    OfficeTile(Icons.Default.CardGiftcard, t("My gifts", "هداياي"), t("What the company prepared for you, and whether it arrived", "اللي الشركة جهّزته لك، ووصل ولا لسه")) { onNavigate("gifts/mine") }
                    if (staff || session.isOfficeProvider || "SERVICE_COORDINATOR" in session.roles) {
                        OfficeTile(Icons.Default.CardGiftcard, t("Gifts and occasions", "الهدايا والمناسبات"), t("Ramadan, Eid, Sham El-Nessim: one campaign, one supplier, and who received theirs", "رمضان والعيد وشم النسيم: حملة واحدة ومورد واحد ومين استلم")) { onNavigate("gifts") }
                    }
                    OfficeTile(Icons.Default.AccountBalanceWallet, t("My account", "حسابي"), t("What I owe, my statements and payments", "اللي عليا وكشوف الحساب والمدفوعات")) { onNavigate("office/account") }
                    // the office boy's money is a different debt from the company tab, so it gets its own way in
                    OfficeTile(Icons.Default.AccountBalanceWallet, t("Your account with the office boy", "حسابك مع الأوفيس بوي"), t("What you took from the pantry list and what you asked him to buy", "اللي خدته من القايمة واللي طلبته منه")) { onNavigate("office/credit") }
                    // the numbers an owner asks for first: what the pantry cost and where it went
                    OfficeTile(Icons.Default.Settings, t("Maintenance", "الصيانة"), t("Report a fault with a photo, follow the vendor, the price and the visit", "بلّغ عن عطل بصورة وتابع المورد والسعر والزيارة")) { onNavigate("office/maintenance") }
                    if (session.isCompanyAdmin || "FINANCE_ADMIN" in session.roles) {
                        OfficeTile(Icons.Default.AddShoppingCart, t("Import from Excel", "استيراد من Excel"), t("Products and employees from a spreadsheet, with a preview before anything is saved", "منتجات وموظفين من شيت، بمعاينة قبل الحفظ")) { onNavigate("office/admin/import") }
                        OfficeTile(Icons.Default.AccountBalanceWallet, t("Employee accounts", "حسابات الموظفين"), t("What each employee owes the pantry, what they paid, and record a payment", "اللي على كل موظف للمكتب ودفعاته وتسجيل دفعة")) { onNavigate("office/admin/accounts") }
                        OfficeTile(Icons.Default.History, t("Pantry report", "تقرير المكتب"), t("Spend by category and product, collections, low stock, what each office boy sold", "المصروف حسب القسم والمنتج والتحصيل والمخزون ومبيعات كل مسؤول")) { onNavigate("office/admin/report") }
                        OfficeTile(Icons.Default.LocalCafe, t("Coffee and water contracts", "اشتراكات القهوة والمياه"), t("The month's coffee and water for the pantry, the office boy confirms what arrived, the invoice is on the company account", "قهوة ومياه الشهر للمكتب، المسؤول يأكد اللي وصل، والفاتورة على حساب الشركة")) { onNavigate("office/admin/subscriptions") }
                    }
                    // what he owes the office boy is a different debt from the company tab, so it gets its own line
                    StateContent(creditVm) { credit ->
                        // the reminder lives on this phone, so it fires even with the app closed
                        com.app.mealflow.core.reminders.CreditReminders.scheduleForEmployee(context, credit.rows)
                        if (credit.outstanding > 0.0) {
                            SectionCard {
                                Text(t("You owe the office boy", "عليك للأوفيس بوي"), style = MaterialTheme.typography.titleSmall)
                                Text(priceLabel(credit.outstanding), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                credit.nextDueDate?.let { Text(t("Due ", "مستحق ") + it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                    }
                }
                if (staff) {
                    SectionTitle(t("For office staff", "لفريق المكتب"))
                    OfficeTile(Icons.Default.Dashboard, t("Office dashboard", "لوحة المكتب"), t("Orders, requests, stock and collections", "الطلبات والمنتجات والمخزون والتحصيل")) { onNavigate("office/provider") }
                    OfficeTile(Icons.Default.LocalCafe, t("Coffee and water deliveries", "تسليمات القهوة والمياه"), t("Confirm what arrived from the monthly contract", "أكد اللي وصل من عقد الشهر")) { onNavigate("office/subscriptions/deliveries") }
                }
                if (session.isCompanyAdmin) OfficeTile(Icons.Default.Settings, t("Office settings", "إعدادات خدمات المكتب"), t("Switch on, payment options, credit limit, locations, office boys", "التفعيل وطرق الدفع وحد الائتمان والأماكن والمسؤولين")) { onNavigate("office/admin") }
            }
        }
    }
}

// ------------------------------------------------------------------ catalogue and cart

@Composable
fun OfficeCatalogScreen(container: AppContainer, onBack: () -> Unit, onCart: () -> Unit) {
    val vm = rememberLoader("office-catalog") { container.office.categories() to container.office.products() }
    val cart by container.office.cart.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    ScreenScaffold(
        title = t("Office products", "منتجات المكتب"), onBack = onBack,
        bottomBar = {
            if (cart.isNotEmpty()) {
                Button(onClick = onCart, modifier = Modifier.fillMaxWidth().padding(Spacing.md)) {
                    Text(t("View cart", "عرض السلة") + " · " + cart.values.sumOf { it.quantity } + " · " + priceLabel(cart.values.sumOf { it.product.price * it.quantity }))
                }
            }
        },
    ) { padding ->
        StateContent(vm, Modifier.padding(padding)) { (categories, products) ->
            val shown = products.filter { (category == null || it.categoryId == category) && (query.isBlank() || it.name.contains(query.trim(), ignoreCase = true)) }
            LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                item {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(t("Search products", "ابحث عن منتج")) }, leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    )
                }
                item {
                    Row(Modifier.horizontalScrollCompat(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        FilterChip(selected = category == null, onClick = { category = null }, label = { Text(t("All", "الكل")) })
                        categories.forEach { c -> FilterChip(selected = category == c.id, onClick = { category = c.id }, label = { Text(c.name) }) }
                    }
                }
                if (shown.isEmpty()) item { Text(t("No products match.", "مفيش منتجات مطابقة."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(shown, key = { it.id }) { p -> ProductRow(p, cart[p.id]?.quantity ?: 0, onChange = { container.office.setQuantity(p, it) }) }
            }
        }
    }
}

@Composable
private fun Modifier.horizontalScrollCompat(): Modifier = this.then(Modifier.horizontalScroll(rememberScrollState()))

@Composable
private fun ProductRow(p: OfficeProductDto, quantity: Int, onChange: (Int) -> Unit) {
    val soldOut = !p.available || (!p.inStock && !p.madeToOrder)
    ItemCard {
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.titleSmall)
            p.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(if (p.free) t("Free - the company covers it", "مجاني - الشركة بتتحملها") else priceLabel(p.price), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
        if (soldOut) com.app.mealflow.core.ui.StatusChip(t("Out of stock", "غير متاح"), MaterialTheme.colorScheme.error)
        else QuantityStepper(quantity, onAdd = { onChange(quantity + 1) }, onRemove = { onChange(quantity - 1) })
    }
}

@Composable
fun OfficeCheckoutScreen(container: AppContainer, onBack: () -> Unit, onPlaced: (String) -> Unit) {
    val vm = rememberLoader("office-checkout") { container.office.settings() to container.office.locations() }
    val cart by container.office.cart.collectAsStateWithLifecycle()
    val actions = rememberActions()
    var location by rememberSaveable { mutableStateOf<String?>(null) }
    var locationNote by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf("") }
    var creditTerm by rememberSaveable { mutableStateOf("WEEK") }
    // A refusal such as an unsettled week has to stay readable while the person fixes it, so it sits under the button.
    var refusal by rememberSaveable { mutableStateOf("") }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val key = rememberSaveable { UUID.randomUUID().toString() }       // one key per checkout, so pressing twice cannot order twice
    ScreenScaffold(title = t("Checkout", "إتمام الطلب"), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { (settings, locations) ->
            val chosen = method.ifBlank { if (settings.allowCashToProvider || settings.payImmediatelyEnabled) "CASH" else "TAB" }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (cart.isEmpty()) {
                    EmptyViewInline(t("Your cart is empty.", "السلة فاضية."))
                } else {
                    cart.values.forEach { line -> ProductRow(line.product, line.quantity, onChange = { container.office.setQuantity(line.product, it) }) }
                    SectionCard {
                        LabeledRow(t("Total", "الإجمالي"), priceLabel(cart.values.sumOf { it.product.price * it.quantity }), emphasized = true)
                        Text(t("The final amount is confirmed by the server.", "المبلغ النهائي بيتأكد من السيرفر."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    SectionTitle(t("Deliver to", "مكان التسليم"))
                    SectionCard {
                        LocationPicker(locations, location) { location = it }
                        FormField(locationNote, { locationNote = it }, t("Desk, room or notes (optional)", "المكتب أو الغرفة أو ملاحظات (اختياري)"))
                    }
                    val everythingFree = cart.values.isNotEmpty() && cart.values.all { it.product.free }
                    if (everythingFree) {
                        SectionCard {
                            Text(t("The company covers everything in this order.", "الشركة بتتحمل كل حاجة في الطلب ده."), style = MaterialTheme.typography.titleSmall)
                            Text(t("No payment is needed from you.", "مش مطلوب منك تدفع حاجة."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        SectionTitle(t("Payment", "طريقة الدفع"))
                        PaymentChooser(settings, chosen, { method = it }, creditTerm) { creditTerm = it }
                    }
                    FormField(note, { note = it }, t("Note for the office (optional)", "ملاحظة للمكتب (اختياري)"))
                    Button(
                        enabled = location != null, modifier = Modifier.fillMaxWidth().height(52.dp),
                        onClick = {
                            refusal = ""
                            scope.launch {
                                runCatching { container.office.placeOrder(location!!, locationNote, chosen, note, key, creditTerm) }
                                    .onSuccess { onPlaced(it.id) }
                                    .onFailure { refusal = it.userMessage(context) }
                            }
                        },
                    ) { Text(t("Place order", "تأكيد الطلب"), style = MaterialTheme.typography.titleMedium) }
                    if (refusal.isNotBlank()) {
                        Text(refusal, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyViewInline(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Spacing.lg))

// ------------------------------------------------------------------ my orders and requests

@Composable
fun OfficeOrdersScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenOrder: (String) -> Unit,
    onOpenRequest: (String) -> Unit,
    session: com.app.mealflow.core.network.Session? = null,
) {
    val orders = rememberLoader("office-my-orders") { container.office.myOrders() }
    val requests = rememberLoader("office-my-requests") { container.office.myRequests() }
    var tab by rememberSaveable { mutableStateOf(0) }
    // The coordinator answers for what everybody asked the office for, so his copy of this screen starts with that
    // list instead of his own empty one. Nobody else sees the tab at all.
    val coordinator = session != null && ("SERVICE_COORDINATOR" in session.roles || session.isCompanyAdmin)
    // One loader for the two lists: the coordinator's tab is the company's whole office work, orders and product
    // requests together, and a half-loaded tab reads as "there is nothing" when there is.
    val team = rememberLoader("office-team-$coordinator") {
        if (coordinator) container.office.allOrders() to container.office.allRequests()
        else emptyList<OfficeOrderDto>() to emptyList<OfficeRequestDto>()
    }
    ScreenScaffold(title = t("My office orders", "طلباتي من المكتب"), onBack = onBack, actions = {
        TextButton(onClick = { orders.load(); requests.load() }) { Text(t("Refresh", "تحديث")) }
    }) { padding ->
        Column(Modifier.padding(padding)) {
            val tabs = buildList {
                if (coordinator) add(t("Employees' requests", "طلبات الموظفين"))
                add(t("Orders", "الطلبات"))
                add(t("Requests", "طلبات المنتجات"))
            }
            val teamTab = coordinator && tab == 0
            val ordersTab = if (coordinator) 1 else 0
            val requestsTab = if (coordinator) 2 else 1
            TabRow(selectedTabIndex = tab) {
                tabs.forEachIndexed { index, label -> Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) }) }
            }
            if (teamTab) {
                // Both lists in one place: an order to hand over and a product request to price are the same job.
                // Reading only: the buttons that move an order or price a request belong to the office boy.
                StateContent(team) { (orders, requests) ->
                    if (orders.isEmpty() && requests.isEmpty()) EmptyView(t("No employee orders or requests yet.", "مفيش طلبات من الموظفين لسه."))
                    else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        item { SectionTitle(t("Orders", "الطلبات")) }
                        if (orders.isEmpty()) item { Text(t("No office orders yet.", "مفيش طلبات مكتب لسه."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(orders, key = { "o-" + it.id }) { o -> OfficeOrderCard(o, showEmployee = true) { onOpenOrder(o.id) } }
                        item { SectionTitle(t("Product requests", "طلبات المنتجات")) }
                        if (requests.isEmpty()) item { Text(t("No product requests yet.", "مفيش طلبات منتجات لسه."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(requests, key = { "r-" + it.id }) { r -> OfficeRequestCard(r, showEmployee = true) { onOpenRequest(r.id) } }
                    }
                }
            }
            if (tab == ordersTab) StateContent(orders) { list ->
                if (list.isEmpty()) EmptyView(t("No orders yet.", "مفيش طلبات لسه."))
                else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    items(list, key = { it.id }) { o -> OfficeOrderCard(o) { onOpenOrder(o.id) } }
                }
            } else if (tab == requestsTab) StateContent(requests) { list ->
                if (list.isEmpty()) EmptyView(t("No product requests yet.", "مفيش طلبات منتجات لسه."))
                else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    items(list, key = { it.id }) { r -> OfficeRequestCard(r) { onOpenRequest(r.id) } }
                }
            }
        }
    }
}

@Composable
fun OfficeOrderCard(o: OfficeOrderDto, showEmployee: Boolean = false, onClick: () -> Unit) {
    SectionCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (showEmployee) o.employeeName else o.locationName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            OfficeStatusChip(o.status)
        }
        if (showEmployee) Text(o.locationName + (o.locationNote?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(o.items.joinToString { "${it.quantity}x ${it.name}" }, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatInstant(o.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(priceLabel(o.total), style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun OfficeRequestCard(r: OfficeRequestDto, showEmployee: Boolean = false, onClick: () -> Unit) {
    SectionCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(r.name + " ×" + r.quantity, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            OfficeStatusChip(r.status)
        }
        if (showEmployee) Text(r.employeeName + " · " + r.locationName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val price = r.approvedTotal ?: r.quotations.lastOrNull { it.status == "PROPOSED" }?.total
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatInstant(r.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (price != null) Text(priceLabel(price), style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun OfficeOrderDetailScreen(container: AppContainer, orderId: String, onBack: () -> Unit) {
    val vm = rememberLoader("office-order-$orderId") { container.office.order(orderId) }
    LaunchedEffect(orderId) { while (true) { delay(15_000); vm.load() } }
    val actions = rememberActions()
    ScreenScaffold(title = t("Order details", "تفاصيل الطلب"), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { o ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(o.locationName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        OfficeStatusChip(o.status)
                    }
                    o.locationNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    o.rejectReason?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Text(methodLabel(o.paymentMethod), style = MaterialTheme.typography.bodyMedium)
                    // Cash after a week is due on a date the server sets; show it instead of leaving the promise open.
                    o.dueDate?.let { d ->
                        runCatching { java.time.LocalDate.parse(d.take(10)) }.getOrNull()?.let { due ->
                            // Red is a warning, so only a date that has actually passed gets it; a future date reads as a fact.
                            val late = due.isBefore(java.time.LocalDate.now())
                            Text(
                                t("Due ", "المستحق: ") + com.app.mealflow.core.ui.formatDay(due),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                SectionCard {
                    o.items.forEach { LabeledRow("${it.quantity} x ${it.name}", priceLabel(it.lineTotal)) }
                    LabeledRow(t("Total", "الإجمالي"), priceLabel(o.total), emphasized = true)
                }
                OfficeTimeline(o.events.map { it.to to it.at })
                if (o.status in listOf("READY_FOR_DELIVERY", "OUT_FOR_DELIVERY")) {
                    Button(onClick = { actions.run(onSuccess = vm::load) { container.office.receiveOrder(o.id) } }, modifier = Modifier.fillMaxWidth()) { Text(t("I received it", "استلمت الطلب")) }
                }
                if (o.status in listOf("PENDING", "ACCEPTED")) {
                    OutlinedButton(onClick = { actions.run(onSuccess = vm::load) { container.office.cancelOrder(o.id) } }, modifier = Modifier.fillMaxWidth()) { Text(t("Cancel order", "إلغاء الطلب")) }
                }
            }
        }
    }
}

@Composable
fun OfficeTimeline(steps: List<Pair<String, String>>) {
    SectionCard {
        steps.forEach { (status, at) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(statusLabel(status), style = MaterialTheme.typography.bodyMedium, color = statusColor(status))
                Text(formatInstant(at), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ------------------------------------------------------------------ products that are not in the list

@Composable
fun OfficeRequestNewScreen(container: AppContainer, onBack: () -> Unit, onCreated: (String) -> Unit) {
    val vm = rememberLoader("office-request-form") { container.office.settings() to container.office.locations() }
    val actions = rememberActions()
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var quantity by rememberSaveable { mutableStateOf("1") }
    var location by rememberSaveable { mutableStateOf<String?>(null) }
    var locationNote by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf("") }
    var creditTerm by rememberSaveable { mutableStateOf("WEEK") }
    val key = rememberSaveable { UUID.randomUUID().toString() }
    ScreenScaffold(title = t("Request a product", "طلب منتج"), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { (settings, locations) ->
            val chosen = method.ifBlank { if (settings.allowCashToProvider || settings.payImmediatelyEnabled) "CASH" else "TAB" }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(t("The office will tell you the price first. You are only charged after you approve it.", "المكتب هيقولك السعر الأول. مش هتتحاسب إلا بعد ما توافق عليه."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FormField(name, { name = it }, t("Product name", "اسم المنتج"))
                FormField(description, { description = it }, t("Description (brand, size, ...)", "وصف (الماركة، الحجم...)"), singleLine = false)
                FormField(quantity, { quantity = it.filter(Char::isDigit).take(3) }, t("Quantity", "الكمية"), keyboard = KeyboardType.Number)
                SectionTitle(t("Deliver to", "مكان التسليم"))
                SectionCard { LocationPicker(locations, location) { location = it }; FormField(locationNote, { locationNote = it }, t("Desk, room or notes (optional)", "المكتب أو الغرفة أو ملاحظات (اختياري)")) }
                SectionTitle(t("Payment", "طريقة الدفع"))
                PaymentChooser(settings, chosen, { method = it }, creditTerm) { creditTerm = it }
                FormField(note, { note = it }, t("Special instructions (optional)", "تعليمات خاصة (اختياري)"))
                Button(
                    enabled = name.isNotBlank() && location != null && (quantity.toIntOrNull() ?: 0) >= 1, modifier = Modifier.fillMaxWidth().height(52.dp),
                    onClick = {
                        actions.run {
                            val r = container.office.createRequest(OfficeCreateRequest(name.trim(), description.ifBlank { null }, quantity.toInt(), note.ifBlank { null }, location!!, locationNote.ifBlank { null }, chosen, key))
                            onCreated(r.id)
                        }
                    },
                ) { Text(t("Send request", "إرسال الطلب"), style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

@Composable
fun OfficeRequestDetailScreen(container: AppContainer, requestId: String, onBack: () -> Unit) {
    val vm = rememberLoader("office-request-$requestId") { container.office.request(requestId) }
    LaunchedEffect(requestId) { while (true) { delay(15_000); vm.load() } }
    val actions = rememberActions()
    var declining by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    // The money side of the request: cash handed to the office boy for it, and never given back because it was cancelled.
    val credit = rememberLoader("office-request-credit-$requestId") { container.office.myCredit() }
    var refunding by remember { mutableStateOf<com.app.mealflow.core.network.OfficeCreditDto?>(null) }
    ScreenScaffold(title = t("Request details", "تفاصيل الطلب"), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { r ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(r.name + " ×" + r.quantity, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        OfficeStatusChip(r.status)
                    }
                    r.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text(r.locationName + (r.locationNote?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(methodLabel(r.paymentMethod), style = MaterialTheme.typography.bodyMedium)
                    // the office boy promised a time when he reviewed it: say what it is, and say when it has passed
                    r.expectedAt?.let { due ->
                        val late = r.status !in listOf("DELIVERED", "CANCELLED", "REJECTED", "UNAVAILABLE") &&
                            runCatching { java.time.Instant.parse(due).isBefore(java.time.Instant.now()) }.getOrDefault(false)
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                            Text(t("Expected by ", "المتوقع ") + com.app.mealflow.core.ui.formatInstant(due), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (late) com.app.mealflow.core.ui.StatusChip(t("Late", "متأخر"), MaterialTheme.colorScheme.error)
                        }
                    }
                    r.rejectReason?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    r.alternative?.let { Text(t("Suggested alternative: ", "بديل مقترح: ") + it, style = MaterialTheme.typography.bodyMedium) }
                }
                // Every live price stands in front of the person at once, each with its own substitute item, so they
                // compare and pick instead of only ever seeing the newest one.
                val live = r.quotations.filter { it.status == "PROPOSED" }
                if (r.status == "PRICE_PROPOSED" && live.isNotEmpty()) {
                    HeroCard {
                        Text(if (live.size > 1) t("${live.size} prices to choose from", "${live.size} عروض تختار منهم") else t("Price proposed", "السعر المقترح"),
                            style = MaterialTheme.typography.labelLarge)
                        Text(t("You are not charged until you approve one exact price.", "مش هتتحاسب إلا بعد ما توافق على سعر واحد بالظبط."), style = MaterialTheme.typography.bodySmall)
                        live.forEach { q ->
                            SectionCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(priceLabel(q.total), style = MaterialTheme.typography.headlineSmall)
                                    q.alternative?.takeIf { it.isNotBlank() }?.let { SoftPill(t("Instead of the item", "بدل الصنف"), MaterialTheme.colorScheme.primary) }
                                }
                                q.alternative?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                                q.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                Button(onClick = { actions.run(onSuccess = vm::load) { container.office.approvePrice(r.id, q.id) } }, modifier = Modifier.fillMaxWidth()) {
                                    Text(t("Approve this price", "وافق على السعر ده"))
                                }
                            }
                        }
                        OutlinedButton(onClick = { declining = true }, modifier = Modifier.fillMaxWidth()) { Text(t("Decline the prices", "رفض العروض")) }
                    }
                } else if (r.approvedTotal != null) {
                    SectionCard { LabeledRow(t("Approved price", "السعر الموافق عليه"), egp(r.approvedTotal), emphasized = true) }
                }
                if (r.quotations.isNotEmpty()) {
                    SectionTitle(t("Price history", "تاريخ الأسعار"))
                    SectionCard { r.quotations.forEach { q -> LabeledRow("#${q.version} · " + quotationStatusLabel(q.status) + (q.alternative?.takeIf { it.isNotBlank() }?.let { " · " + it } ?: ""), egp(q.total)) } }
                }
                OfficeTimeline(r.events.map { it.to to it.at })
                if (r.status == "READY") Button(onClick = { actions.run(onSuccess = vm::load) { container.office.receiveRequest(r.id) } }, modifier = Modifier.fillMaxWidth()) { Text(t("I received it", "استلمت المنتج")) }
                if (r.status in listOf("REQUESTED", "UNDER_REVIEW", "PRICE_PROPOSED", "APPROVED")) {
                    OutlinedButton(onClick = { actions.run(onSuccess = vm::load) { container.office.cancelRequest(r.id) } }, modifier = Modifier.fillMaxWidth()) { Text(t("Cancel the request", "إلغاء طلب المنتج")) }
                }
                // He paid the office boy in cash for this, and it was then cancelled: the money is still with him, and the
                // one who handed it over is the one who says he got it back.
                StateContent(credit) { c ->
                    val line = c.rows.firstOrNull { it.requestId == r.id && it.refundDue }
                    if (line != null) {
                        HeroCard {
                            Text(t("Your money is still with the office boy", "فلوسك لسه مع الأوفيس بوي"), style = MaterialTheme.typography.labelLarge)
                            Text(egp(line.amount), style = MaterialTheme.typography.headlineSmall)
                            Text(
                                t("You paid it for this request and the request was cancelled. When he gives it back to you, confirm here.", "إنت دفعتها للطلب ده والطلب اتلغى. لما يرجّعها لك، أكد هنا."),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(onClick = { refunding = line }, modifier = Modifier.fillMaxWidth()) { Text(t("I got my money back from the office boy", "استلمت فلوسي من الأوفيس بوي")) }
                        }
                    }
                }
            }
            refunding?.let { line ->
                RefundDialog(
                    row = line,
                    onDismiss = { refunding = null },
                    onConfirm = { note ->
                        refunding = null
                        actions.run(onSuccess = { credit.load(); vm.load() }) { container.office.refundCredit(line.id, note) }
                    },
                )
            }
            if (declining) androidx.compose.material3.AlertDialog(
                onDismissRequest = { declining = false },
                title = { Text(t("Decline this price?", "رفض السعر؟")) },
                text = { FormField(reason, { reason = it }, t("Reason (optional)", "السبب (اختياري)")) },
                confirmButton = { TextButton(onClick = { declining = false; actions.run(onSuccess = vm::load) { container.office.declinePrice(r.id, reason) } }) { Text(t("Decline", "رفض")) } },
                dismissButton = { TextButton(onClick = { declining = false }) { Text(t("Back", "رجوع")) } },
            )
        }
    }
}

// ------------------------------------------------------------------ the employee's tab

@Composable
fun OfficeAccountScreen(container: AppContainer, onBack: () -> Unit) {
    var period by rememberSaveable { mutableStateOf("WEEKLY") }
    val account = rememberLoader("office-account") { container.office.account() }
    val statement = rememberLoader("office-statement-$period") { container.office.statement(period) }
    ScreenScaffold(title = t("My account", "حسابي"), onBack = onBack) { padding ->
        StateContent(account, Modifier.padding(padding)) { a ->
            LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                item {
                    HeroCard {
                        Text(t("I owe", "المطلوب مني"), style = MaterialTheme.typography.labelLarge)
                        Text(egp(a.remaining), style = MaterialTheme.typography.displaySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            Stat(t("Purchases", "المشتريات"), egp(a.totalPurchases), Modifier.weight(1f), labelLines = 2)
                            Stat(t("Paid", "المدفوع"), egp(a.totalPaid), Modifier.weight(1f), labelLines = 2)
                            Stat(t("Overdue", "متأخر"), egp(a.overdue), Modifier.weight(1f), labelLines = 2, valueColor = if (a.overdue > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        a.creditLimit?.let { limit ->
                            LabeledRow(t("Credit limit", "حد الائتمان"), egp(limit))
                            SoftProgress((a.exposure / limit).toFloat().coerceIn(0f, 1f), color = if (a.exposure >= limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                            Text(t("Available: ", "المتاح: ") + egp(a.availableCredit), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        FilterChip(selected = period == "WEEKLY", onClick = { period = "WEEKLY" }, label = { Text(t("Weekly statement", "كشف أسبوعي")) })
                        FilterChip(selected = period == "MONTHLY", onClick = { period = "MONTHLY" }, label = { Text(t("Monthly statement", "كشف شهري")) })
                    }
                }
                item {
                    StateContentInline(statement) { s ->
                        SectionCard {
                            Text(officeDay(s.start) + " → " + officeDay(s.end), style = MaterialTheme.typography.titleSmall)
                            LabeledRow(t("Opening balance", "الرصيد الافتتاحي"), egp(s.openingBalance))
                            LabeledRow(t("Purchases", "المشتريات"), egp(s.charges))
                            LabeledRow(t("Payments", "المدفوعات"), egp(s.payments))
                            if (s.refunds > 0) LabeledRow(t("Refunds", "المرتجعات"), egp(s.refunds))
                            LabeledRow(t("Closing balance", "الرصيد الختامي"), egp(s.closingBalance), emphasized = true)
                        }
                        SectionTitle(t("Transactions", "الحركات"))
                        if (s.entries.isEmpty()) Text(t("No transactions in this period.", "مفيش حركات في الفترة دي."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        s.entries.forEach { e ->
                            ItemCard {
                                Column(Modifier.weight(1f)) {
                                    Text(entryLabel(e.kind), style = MaterialTheme.typography.titleSmall)
                                    Text(formatInstant(e.at) + (e.memo?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text((if (e.amount > 0) "+" else "") + egp(e.amount), style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false,
                                    color = if (e.amount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.extra.success)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun entryLabel(kind: String): String = when (kind) {
    "CHARGE" -> t("Purchase", "مشتريات"); "PAYMENT" -> t("Payment", "دفعة"); "REFUND" -> t("Refund", "استرداد"); else -> t("Adjustment", "تسوية")
}

/** Like StateContent but sized to its content so it can sit inside a list. */
@Composable
fun <T> StateContentInline(vm: com.app.mealflow.core.ui.LoadViewModel<T>, content: @Composable (T) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    when (val st = state) {
        com.app.mealflow.core.ui.UiState.Loading -> androidx.compose.material3.CircularProgressIndicator()
        is com.app.mealflow.core.ui.UiState.Error -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(st.error.userMessage(androidx.compose.ui.platform.LocalContext.current), color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
            TextButton(onClick = vm::load) { Text(t("Retry", "إعادة المحاولة")) }
        }
        is com.app.mealflow.core.ui.UiState.Success -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { content(st.data) }
    }
}

/** A period the server sends as yyyy-mm-dd, said the way a person reads it. */
private fun officeDay(iso: String): String = try {
    com.app.mealflow.core.ui.formatDay(java.time.LocalDate.parse(iso.take(10)))
} catch (e: Exception) {
    iso.take(10)
}
