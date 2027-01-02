package com.app.mealflow.feature.office

import kotlinx.coroutines.launch
import com.app.mealflow.core.network.userMessage
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.OfficeProductDto
import com.app.mealflow.core.network.Session
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.ItemCard
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.QuantityStepper
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import java.util.UUID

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
