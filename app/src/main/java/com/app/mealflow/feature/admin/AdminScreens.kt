package com.app.mealflow.feature.admin

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.foundation.layout.fillMaxSize
import com.app.mealflow.core.ui.tx
import com.app.mealflow.core.ui.displayName

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.*
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.FormColumn
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.numberText
import com.app.mealflow.core.ui.parseNumber
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.latin
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf
import com.app.mealflow.feature.orders.statusColor
import com.app.mealflow.feature.orders.statusLabel
import com.app.mealflow.navigation.Routes
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import com.app.mealflow.core.ui.t

private val ListPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)

@Composable
private fun FormDialog(
    title: String,
    confirmLabel: String,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() } },
        confirmButton = { TextButton(onClick = onConfirm, enabled = enabled) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun AddAction(onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add)) }
}

// ------------------------------------------------------------------ hub

@Composable
fun AdminHubScreen(session: Session, onNavigate: (String) -> Unit) {
    val tiles = buildList {
        if (session.isCompanyAdmin) {
            add(R.string.admin_employees to Routes.AdminEmployees)
            add(R.string.admin_departments to Routes.AdminDepartments)
            add(R.string.admin_allowance to Routes.AdminAllowance)
            add(R.string.admin_reports to Routes.AdminReports)
            add(R.string.admin_unified_reports to Routes.AdminUnifiedReports)
            add(R.string.admin_audit to Routes.AdminAudit)
        }
        if (session.isStaff) {
            add(R.string.admin_catalog to Routes.AdminCatalog)
            add(R.string.admin_inventory to Routes.AdminInventory)
            add(R.string.admin_deliveries to Routes.AdminDeliveries)
            add(R.string.admin_buffets to Routes.AdminBuffets)
            add(R.string.admin_orders to Routes.AdminOrders)
        }
        // A service coordinator is not staff, not finance and not an admin, but the app gives him the management tab
        // because he answers for office services. Without these tiles his tab was an empty white screen: the work he
        // actually does is the office requests and the maintenance queue.
        // Catering is a company bill the coordinator runs and the owner approves, so it sits with the management work.
        if (session.isServiceCoordinator || session.isCompanyAdmin || session.isPlatformAdmin) add(R.string.admin_catering to Routes.Catering)
        if (session.isServiceCoordinator) {
            add(R.string.office_services to Routes.OfficeOrders)
            add(R.string.admin_maintenance to Routes.Maintenance)
            add(R.string.admin_gifts to Routes.Gifts)
        }
        // Finance answers for the money, so it reads the reports too; the server allows it (ReportingController).
        // A buffet operator runs their own buffet and sees nothing else here; the server refuses anything else.
        if (session.isBuffetOperator && !session.isStaff) add(R.string.admin_buffets to Routes.AdminBuffets)
        if (session.isFinanceAdmin && !session.isCompanyAdmin) {
            add(R.string.admin_reports to Routes.AdminReports)
            add(R.string.admin_unified_reports to Routes.AdminUnifiedReports)
        }
        if (session.isFinanceAdmin) add(R.string.admin_payments to Routes.AdminPayments)
        // The office boy's own account: what employees owe the pantry, and the cash collected against it.
        if (session.isFinanceAdmin || session.isCompanyAdmin) add(R.string.admin_office_accounts to Routes.OfficeAccounts)
        if (session.isFinanceAdmin || session.isCompanyAdmin) add(R.string.admin_vendor_settlements to Routes.AdminVendorSettlements)
        if (session.isPlatformAdmin) add(R.string.admin_companies to Routes.AdminCompany)
    }.distinctBy { it.second }
    // Two report screens answer two different questions, and the names alone did not say which was which. Each one
    // carries the question it answers.
    val tileNotes = mapOf(
        Routes.AdminReports to t(
            "Each part on its own: the pantry, the allowance, the tab, the purchases paid",
            "كل جزء لوحده: الأوفيس بوي، البدل، الآجل، المشتريات المدفوعة",
        ),
        Routes.AdminUnifiedReports to t(
            "Everything together, per employee, for the period you pick",
            "كل حاجة مع بعض، لكل موظف، عن الفترة اللي تختارها",
        ),
    )
    ScreenScaffold(title = stringResource(R.string.admin_title)) { padding ->
        if (tiles.isEmpty()) {
            // Never a blank tab: if this account has nothing to manage, say so and offer the way back.
            Column(Modifier.padding(padding).fillMaxSize(), verticalArrangement = Arrangement.Center) {
                com.app.mealflow.core.ui.StatePanel(
                    icon = androidx.compose.material.icons.Icons.Outlined.AdminPanelSettings,
                    title = stringResource(R.string.admin_empty_title),
                    body = stringResource(R.string.admin_empty_body),
                    actionText = stringResource(R.string.admin_empty_action),
                    onAction = { onNavigate(Routes.Home) },
                )
            }
        } else LazyColumn(Modifier.padding(padding), contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tiles) { (label, route) ->
                val note = tileNotes[route]
                com.app.mealflow.core.ui.DesignCard(Modifier.clickable { onNavigate(route) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(label), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            note?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                        Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ employees and departments

@Composable
fun AdminEmployeesScreen(container: AppContainer, onBack: () -> Unit, onOpenEmployee: (String) -> Unit = {}) {
    val vm = rememberLoader("admin-employees") { container.admin.employees() }
    val departments = rememberLoader("admin-employee-departments") { container.admin.departments() }
    val departmentState by departments.state.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    val actions = rememberActions()
    val toast = toastOf()
    val savedText = stringResource(R.string.saved)

    var tab by rememberSaveable { mutableStateOf(0) }
    ScreenScaffold(title = stringResource(R.string.admin_employees), onBack = onBack, actions = { AddAction { showAdd = true } }) { padding ->
        StateContent(vm, Modifier.padding(padding)) { employees ->
            // serviceRole decides, not the role list: a driver also carries EMPLOYEE, so the list alone cannot tell who
            // is a person ordering lunch and who works for the company.
            val shown = employees.filter { if (tab == 0) !it.serviceRole else it.serviceRole }
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    com.app.mealflow.core.ui.PillTabs(
                        listOf(stringResource(R.string.admin_employees), t("Service roles", "الأدوار الخدمية")),
                        tab, { tab = it },
                    )
                }
                if (shown.isEmpty()) item { EmptyView(stringResource(R.string.admin_empty_departments), Modifier.padding(24.dp)) }
                items(shown, key = { it.id }) { e ->
                    SectionCard(Modifier.clickable { onOpenEmployee(e.id) }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(numberText(e.fullName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                if (e.serviceRole) {
                                    com.app.mealflow.core.ui.primaryRoleCode(e.roles)?.let {
                                        Text(com.app.mealflow.core.ui.roleLabel(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Text(e.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!e.active) StatusChip(stringResource(R.string.inactive), MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by rememberSaveable { mutableStateOf("") }
        var email by rememberSaveable { mutableStateOf("") }
        var password by rememberSaveable { mutableStateOf("") }
        var departmentId by rememberSaveable { mutableStateOf<String?>(null) }
        var vendorManager by rememberSaveable { mutableStateOf(false) }
        var driver by rememberSaveable { mutableStateOf(false) }
        var financeAdmin by rememberSaveable { mutableStateOf(false) }
        var officeProvider by rememberSaveable { mutableStateOf(false) }
        var buffetOperator by rememberSaveable { mutableStateOf(false) }
        val deps = (departmentState as? UiState.Success)?.data.orEmpty()
        FormDialog(
            title = stringResource(R.string.add_employee), confirmLabel = stringResource(R.string.create),
            enabled = name.isNotBlank() && email.isNotBlank() && password.length >= 10,
            onDismiss = { showAdd = false },
            onConfirm = {
                actions.run(onSuccess = { showAdd = false; toast(savedText); vm.load() }) {
                    container.admin.addEmployee(AddEmployeeRequest(name.trim(), email.trim(), password, departmentId,
                        buildList { if (vendorManager) add("VENDOR_MANAGER"); if (driver) add("DRIVER"); if (financeAdmin) add("FINANCE_ADMIN"); if (officeProvider) add("OFFICE_PROVIDER"); if (buffetOperator) add("BUFFET_OPERATOR") }.ifEmpty { null }))
                }
            },
        ) {
            FormField(name, { name = it }, stringResource(R.string.full_name))
            FormField(email, { email = it }, stringResource(R.string.email), keyboard = KeyboardType.Email)
            FormField(password, { password = it }, stringResource(R.string.initial_password))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = vendorManager, onCheckedChange = { vendorManager = it })
                Text(stringResource(R.string.vendor_manager_role))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = driver, onCheckedChange = { driver = it })
                Text(stringResource(R.string.driver_role))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = financeAdmin, onCheckedChange = { financeAdmin = it })
                Text(stringResource(R.string.finance_admin_role))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = officeProvider, onCheckedChange = { officeProvider = it })
                Text(t("Office provider", "مسؤول المكتب"))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = buffetOperator, onCheckedChange = { buffetOperator = it })
                Text(t("Buffet operator", "مسؤول بوفيه"))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = departmentId == null, onClick = { departmentId = null }, label = { Text(stringResource(R.string.department_none)) })
                deps.forEach { d -> FilterChip(selected = departmentId == d.id, onClick = { departmentId = d.id }, label = { Text(d.name) }) }
            }
        }
    }
}

@Composable
fun AdminDepartmentsScreen(container: AppContainer, onBack: () -> Unit, onOpenDepartment: (String) -> Unit = {}) {
    val vm = rememberLoader("admin-departments") { container.admin.departments() }
    val people = rememberLoader("admin-departments-people") { container.admin.employees() }
    val peopleState by people.state.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    val actions = rememberActions()
    val toast = toastOf()
    val savedText = stringResource(R.string.saved)

    ScreenScaffold(title = stringResource(R.string.admin_departments), onBack = onBack, actions = { AddAction { showAdd = true } }) { padding ->
        StateContent(vm, Modifier.padding(padding)) { list ->
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val all = (peopleState as? UiState.Success)?.data.orEmpty()
                items(list, key = { it.id }) { department ->
                    val count = all.count { it.departmentId == department.id && !it.serviceRole }
                    SectionCard(Modifier.clickable { onOpenDepartment(department.id) }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(department.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.admin_department_people, com.app.mealflow.core.ui.latin(count)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
    if (showAdd) {
        var name by rememberSaveable { mutableStateOf("") }
        FormDialog(stringResource(R.string.admin_departments), stringResource(R.string.create), name.isNotBlank(), { showAdd = false }, {
            actions.run(onSuccess = { showAdd = false; toast(savedText); vm.load() }) { container.admin.addDepartment(name.trim()) }
        }) { FormField(name, { name = it }, stringResource(R.string.department_name)) }
    }
}

/**
 * One person, as the admin needs them: where they sit, what they owe, what is left of the allowance, and the orders they
 * actually placed. Every number here comes from the server for that employee; nothing is guessed from the list.
 */
@Composable
fun AdminEmployeeDetailScreen(container: AppContainer, employeeId: String, onBack: () -> Unit) {
    val people = rememberLoader("admin-employee-$employeeId") { container.admin.employees() }
    val wallet = rememberLoader("admin-employee-wallet-$employeeId") { container.admin.employeeWallet(employeeId) }
    val orders = rememberLoader("admin-employee-orders-$employeeId") { container.admin.employeeOrders(employeeId) }
    val departments = rememberLoader("admin-employee-departments") { container.admin.departments() }
    val departmentState by departments.state.collectAsStateWithLifecycle()
    val employee = ((people.state.collectAsStateWithLifecycle().value) as? UiState.Success)?.data?.firstOrNull { it.id == employeeId }
    val departmentName = employee?.departmentId?.let { id -> ((departmentState as? UiState.Success)?.data)?.firstOrNull { it.id == id }?.name }

    ScreenScaffold(title = employee?.fullName ?: stringResource(R.string.admin_employees), onBack = onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                SectionCard {
                    Text(numberText(employee?.fullName.orEmpty()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(employee?.email.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!departmentName.isNullOrBlank()) Text(stringResource(R.string.admin_department) + ": " + departmentName, style = MaterialTheme.typography.bodyMedium)
                    if (employee?.active == false) StatusChip(stringResource(R.string.inactive), MaterialTheme.colorScheme.error)
                    // There is no delete: a person's account is switched off, and the history stays where it is.
                    employee?.let { e ->
                        val actions = rememberActions()
                        val toast = toastOf()
                        val doneText = t("The account was updated.", "الحساب اتحدّث.")
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            onClick = {
                                actions.run(onSuccess = { toast(doneText); people.load() }) {
                                    container.admin.setEmployeeActive(e.id, !e.active)
                                }
                            },
                        ) {
                            Text(
                                if (e.active) t("Deactivate the account", "عطّل الحساب") else t("Activate the account", "فعّل الحساب"),
                                color = if (e.active) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            item {
                StateContent(wallet) { w ->
                    SectionCard {
                        // The balance is the whole account, so the card shows the sum it comes from: spending minus what
                        // was paid. Without that, the number looks like it should equal the orders listed further down.
                        com.app.mealflow.core.ui.LabeledRow(stringResource(R.string.outstanding), w.outstanding.label(), emphasized = true)
                        com.app.mealflow.core.ui.LabeledRow(t("Total spent", "إجمالي المصروف"), w.totalSpending.label())
                        com.app.mealflow.core.ui.LabeledRow(t("Paid", "مدفوع"), w.amountPaid.label())
                        com.app.mealflow.core.ui.LabeledRow(stringResource(R.string.company_subsidy), w.companyContributions.label())
                        w.remainingMonthlyAllowance?.let { com.app.mealflow.core.ui.LabeledRow(stringResource(R.string.allowance_month_left), it.label()) }
                        w.remainingDailyAllowance?.let { com.app.mealflow.core.ui.LabeledRow(stringResource(R.string.allowance_day_left), it.label()) }
                        Text(
                            t("The balance covers everything on the account, not only the orders below.", "المستحق بيشمل كل حركات الحساب، مش الطلبات اللي تحت بس."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(stringResource(R.string.admin_employee_orders))
                    val orderState by orders.state.collectAsStateWithLifecycle()
                    val list = (orderState as? UiState.Success)?.data.orEmpty()
                    if (list.isNotEmpty()) {
                        Text(
                            t("Total ", "مجموع ") + com.app.mealflow.core.ui.egp(list.sumOf { it.employeePays.amount.toDoubleOrNull() ?: 0.0 }.toString()),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                StateContent(orders) { list ->
                    if (list.isEmpty()) EmptyView(stringResource(R.string.no_orders), Modifier.padding(24.dp))
                    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        list.forEach { order ->
                            SectionCard {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(order.vendorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(com.app.mealflow.core.ui.formatInstant(order.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusChip(com.app.mealflow.feature.orders.statusLabel(order.status), com.app.mealflow.feature.orders.statusColor(order.status))
                                }
                                Text(order.employeePays.label(), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One department and the people in it; a person opens their own page. */
@Composable
fun AdminDepartmentDetailScreen(container: AppContainer, departmentId: String, onBack: () -> Unit, onOpenEmployee: (String) -> Unit) {
    val departments = rememberLoader("admin-department-$departmentId") { container.admin.departments() }
    val people = rememberLoader("admin-department-people-$departmentId") { container.admin.employees() }
    val department = ((departments.state.collectAsStateWithLifecycle().value) as? UiState.Success)?.data?.firstOrNull { it.id == departmentId }

    ScreenScaffold(title = department?.name ?: stringResource(R.string.admin_departments), onBack = onBack) { padding ->
        StateContent(people, Modifier.padding(padding)) { all ->
            val mine = all.filter { it.departmentId == departmentId && !it.serviceRole }
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text(stringResource(R.string.admin_department_people, com.app.mealflow.core.ui.latin(mine.size)), style = MaterialTheme.typography.titleSmall) }
                if (mine.isEmpty()) item { EmptyView(stringResource(R.string.admin_empty_departments), Modifier.padding(24.dp)) }
                items(mine, key = { it.id }) { e ->
                    SectionCard(Modifier.clickable { onOpenEmployee(e.id) }) {
                        Text(numberText(e.fullName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(e.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ company allowance

/**
 * One screen for what the company contributes: the share of the food, the share of the delivery, and the caps. The
 * server hands all of it over in one object and takes it back the same way, so what the admin sees here is exactly what
 * the orders are priced with, and saving is one call.
 */
@Composable
fun AdminAllowanceScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = rememberLoader("admin-allowance") { container.admin.allowanceSettings() }
    val actions = rememberActions()
    val toast = toastOf()
    val savedText = stringResource(R.string.saved)

    ScreenScaffold(title = stringResource(R.string.admin_allowance), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { settings ->
            var foodPct by rememberSaveable(settings.mealPercent) { mutableStateOf(numberOrEmpty(settings.mealPercent)) }
            // Delivery is not subsidised any more: the company supports the items, the person pays the delivery. The
            // setting is gone from this screen, and the server's own value is sent back untouched so a save cannot fail.
            var daily by rememberSaveable(settings.dailyCap) { mutableStateOf(numberOrEmpty(settings.dailyCap)) }
            var monthly by rememberSaveable(settings.monthlyCap) { mutableStateOf(numberOrEmpty(settings.monthlyCap)) }
            var perOrder by rememberSaveable(settings.perOrderCap) { mutableStateOf(numberOrEmpty(settings.perOrderCap)) }
            Column(Modifier.padding(padding)) {
                FormColumn {
                    Text(stringResource(R.string.allowance_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Every number here is printed the way the rest of the app prints numbers, and read back whatever
                    // digits the keyboard gives.
                    FormField(numberText(foodPct), { foodPct = numberText(it) }, t("Food %", "نسبة الأكل ٪"), keyboard = KeyboardType.Decimal)
                    FormField(numberText(daily), { daily = numberText(it) }, t("Daily cap", "السقف اليومي"), keyboard = KeyboardType.Decimal)
                    Text(t("Most the company pays in one day. Leave it empty for no cap.", "أقصى حاجة الشركة بتدفعها في اليوم. سيبه فارغ لو مفيش حد."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FormField(numberText(monthly), { monthly = numberText(it) }, t("Monthly cap", "السقف الشهري"), keyboard = KeyboardType.Decimal)
                    Text(t("Most the company pays in one month. Leave it empty for no cap.", "أقصى حاجة الشركة بتدفعها في الشهر. سيبه فارغ لو مفيش حد."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FormField(numberText(perOrder), { perOrder = numberText(it) }, stringResource(R.string.allowance_per_order), keyboard = KeyboardType.Decimal)
                    Text(t("Most the company pays on one order. Leave it empty for no cap.", "أقصى حاجة الشركة بتدفعها في الطلب الواحد. سيبه فارغ لو مفيش حد."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = {
                            actions.run(onSuccess = { toast(savedText); vm.load() }) {
                                // The server refuses a blank value, so what it sent back goes in again unchanged unless
                                // the admin actually changed it.
                                container.admin.setAllowanceSettings(
                                    com.app.mealflow.core.network.AllowanceSettingsDto(
                                        mealPercent = parseNumber(foodPct) ?: settings.mealPercent,
                                        deliveryPercent = settings.deliveryPercent,
                                        dailyCap = parseNumber(daily),
                                        monthlyCap = parseNumber(monthly),
                                        perOrderCap = parseNumber(perOrder),
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.save)) }
                }
            }
        }
    }
}

/** A value as the field shows it: the app's digits, and nothing at all when the server has no cap. */
private fun numberOrEmpty(value: Double?): String = value?.let { com.app.mealflow.core.ui.numberText(plainPercent(it)) }.orEmpty()

// ------------------------------------------------------------------ vendors and menus

@Composable
fun AdminCatalogScreen(container: AppContainer, onBack: () -> Unit, onOpenVendor: (String) -> Unit) {
    val vm = rememberLoader("admin-vendors") { container.catalog.vendors() }
    var editingPhone by remember { mutableStateOf<VendorDto?>(null) }
    var managingVendor by remember { mutableStateOf<VendorDto?>(null) }
    var editingPrep by remember { mutableStateOf<VendorDto?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    val actions = rememberActions()
    val toast = toastOf()
    val savedText = stringResource(R.string.saved)

    ScreenScaffold(title = stringResource(R.string.admin_catalog), onBack = onBack, actions = { AddAction { showAdd = true } }) { padding ->
        StateContent(vm, Modifier.padding(padding)) { vendors ->
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(vendors, key = { it.id }) { v ->
                    SectionCard(Modifier.clickable { onOpenVendor(v.id) }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(v.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.delivery_fee_label, v.deliveryFee.label()), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { editingPhone = v }) { Text(stringResource(R.string.edit_phone) + ": " + com.app.mealflow.core.ui.bidi(v.phone ?: "-")) }
                                TextButton(onClick = { editingPrep = v }) {
                                    Text(t("Preparation time", "وقت التحضير") + ": " + (v.prepMinutes?.let { latin(it) + " " + t("min", "دقيقة") } ?: "-"))
                                }
                                TextButton(onClick = { managingVendor = v }) { Text(t("Managers", "المسؤولون")) }
                            }
                            Switch(checked = v.active, onCheckedChange = { on -> actions.run(onSuccess = vm::load) { container.admin.setVendorActive(v.id, on) } })
                        }
                    }
                }
            }
        }
    }
    editingPhone?.let { v ->
        var phone by rememberSaveable(v.id) { mutableStateOf(v.phone.orEmpty()) }
        FormDialog(v.name, stringResource(R.string.save), true, { editingPhone = null }, {
            actions.run(onSuccess = { editingPhone = null; toast(savedText); vm.load() }) { container.admin.setVendorPhone(v.id, phone.trim().ifBlank { null }) }
        }) { FormField(phone, { phone = it }, stringResource(R.string.vendor_phone), keyboard = KeyboardType.Phone) }
    }
    editingPrep?.let { v ->
        var minutes by rememberSaveable(v.id) { mutableStateOf(v.prepMinutes?.toString().orEmpty()) }
        FormDialog(t("Preparation time", "وقت التحضير"), stringResource(R.string.save), true, { editingPrep = null }, {
            actions.run(onSuccess = { editingPrep = null; toast(savedText); vm.load() }) {
                container.admin.setVendorPrepMinutes(v.id, minutes.trim().toIntOrNull())
            }
        }) {
            FormField(minutes, { minutes = it }, t("Minutes from order to ready (5 to 240)", "دقائق من الطلب لحد الجاهزية (٥ إلى ٢٤٠)"), keyboard = KeyboardType.Number)
            Text(t("Leave it empty to hide the line on the card.", "سيبه فاضي لو مش عايز تظهر على الكارت."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    managingVendor?.let { v ->
        // Who runs this restaurant. The server scopes a manager's order list to the restaurants listed here.
        val managersVm = rememberLoader("vendor-managers-${v.id}") { container.admin.vendorManagers(v.id) }
        val peopleVm = rememberLoader("vendor-manager-candidates") { container.admin.employees() }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { managingVendor = null },
            title = { Text(t("Who runs ", "مين المسؤول عن ") + v.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StateContent(managersVm) { list ->
                        if (list.isEmpty()) Text(t("Nobody yet. This restaurant sees no orders until someone is assigned.", "مفيش حد لسه. المطعم مش هيشوف أوردرات لحد ما تحدد مسؤول."), style = MaterialTheme.typography.bodySmall)
                        list.forEach { m ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(m.fullName)
                                TextButton(onClick = { actions.run(onSuccess = { managersVm.load() }) { container.admin.removeVendorManager(v.id, m.employeeId) } }) { Text(t("Remove", "إزالة")) }
                            }
                        }
                    }
                    val people by peopleVm.state.collectAsStateWithLifecycle()
                    (people as? UiState.Success)?.data?.let { staff ->
                        // Every employee is offered; the server refuses anyone who does not hold the restaurant manager role.
                        val candidates = staff
                        if (candidates.isNotEmpty()) {
                            Text(t("Add a manager", "أضف مسؤول"), style = MaterialTheme.typography.labelLarge)
                            candidates.forEach { person ->
                                TextButton(onClick = { actions.run(onSuccess = { managersVm.load() }) { container.admin.addVendorManager(v.id, person.id) } }) {
                                    Text(person.fullName)
                                }
                            }
                        } else {
                            Text(t("No employee has the restaurant manager role yet. Add one from Employees.", "مفيش موظف عليه دور مسؤول مطعم. ضيفه من شاشة الموظفين."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { managingVendor = null }) { Text(stringResource(R.string.close)) } },
        )
    }
    if (showAdd) {
        var name by rememberSaveable { mutableStateOf("") }
        var type by rememberSaveable { mutableStateOf("RESTAURANT") }
        var fee by rememberSaveable { mutableStateOf("") }
        var phone by rememberSaveable { mutableStateOf("") }
        FormDialog(stringResource(R.string.add_vendor), stringResource(R.string.create), name.isNotBlank(), { showAdd = false }, {
            actions.run(onSuccess = { showAdd = false; toast(savedText); vm.load() }) { container.admin.createVendor(CreateVendorRequest(name.trim(), type, null, fee.toDoubleOrNull(), phone.trim().ifBlank { null })) }
        }) {
            FormField(name, { name = it }, stringResource(R.string.vendor_name))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = type == "RESTAURANT", onClick = { type = "RESTAURANT" }, label = { Text(stringResource(R.string.type_restaurant)) })
                FilterChip(selected = type == "COFFEE_SHOP", onClick = { type = "COFFEE_SHOP" }, label = { Text(stringResource(R.string.type_coffee)) })
            }
            FormField(fee, { fee = it }, stringResource(R.string.delivery_fee_input), keyboard = KeyboardType.Decimal)
            FormField(phone, { phone = it }, stringResource(R.string.vendor_phone), keyboard = KeyboardType.Phone)
        }
    }
}

@Composable
fun AdminMenuScreen(vendorId: String, container: AppContainer, onBack: () -> Unit) {
    val vm = rememberLoader("admin-menu-$vendorId") { container.catalog.menu(vendorId) }
    val state by vm.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<MenuItemDto?>(null) }
    var nutritionEditing by remember { mutableStateOf<MenuItemDto?>(null) }
    var optionsEditing by remember { mutableStateOf<MenuItemDto?>(null) }
    val actions = rememberActions()
    val toast = toastOf()
    val savedText = stringResource(R.string.saved)
    val categories = (state as? UiState.Success)?.data?.categories.orEmpty()

    ScreenScaffold(
        title = (state as? UiState.Success)?.data?.vendor?.name ?: stringResource(R.string.admin_catalog),
        onBack = onBack,
        bottomBar = {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { dialog = "category" }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.add_category)) }
                Button(onClick = { dialog = "item" }, enabled = categories.isNotEmpty(), modifier = Modifier.weight(1f)) { Text(stringResource(R.string.add_item)) }
            }
        },
    ) { padding ->
        StateContent(vm, Modifier.padding(padding)) { menu ->
            if (menu.categories.isEmpty()) EmptyView(stringResource(R.string.menu_empty))
            else LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                menu.categories.forEach { c ->
                    item(key = "c-${c.id}") { Text(c.displayName(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp)) }
                    items(c.items, key = { it.id }) { item ->
                        Row(Modifier.fillMaxWidth().clickable { editing = item }.padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.displayName(), fontWeight = FontWeight.Medium)
                                Text(item.price.label(), color = MaterialTheme.colorScheme.primary)
                            }
                            TextButton(onClick={optionsEditing=item}) { Text(stringResource(R.string.item_options)) }
                            TextButton(onClick={nutritionEditing=item}) { Text(t("Nutrition", "التغذية")) }
                            Text(stringResource(R.string.available), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(end = 8.dp))
                            Switch(checked = item.available, onCheckedChange = { on -> actions.run(onSuccess = vm::load) { container.admin.updateItem(item.id, UpdateItemRequest(available = on)) } })
                        }
                    }
                }
            }
        }
    }

    optionsEditing?.let { ItemOptionsAdminDialog(it, container) { optionsEditing = null } }

    if (dialog == "category") {
        var name by rememberSaveable { mutableStateOf("") }
        FormDialog(stringResource(R.string.add_category), stringResource(R.string.create), name.isNotBlank(), { dialog = null }, {
            actions.run(onSuccess = { dialog = null; toast(savedText); vm.load() }) { container.admin.addCategory(vendorId, name.trim()) }
        }) { FormField(name, { name = it }, stringResource(R.string.category)) }
    }
    if (dialog == "item") {
        var categoryId by rememberSaveable { mutableStateOf(categories.firstOrNull()?.id.orEmpty()) }
        var name by rememberSaveable { mutableStateOf("") }
        var nameAr by rememberSaveable { mutableStateOf("") }
        var nameEn by rememberSaveable { mutableStateOf("") }
        var imageUrl by rememberSaveable { mutableStateOf("") }
        var price by rememberSaveable { mutableStateOf("") }
        FormDialog(stringResource(R.string.add_item), stringResource(R.string.create), name.isNotBlank() && price.toDoubleOrNull() != null && categoryId.isNotBlank(), { dialog = null }, {
            actions.run(onSuccess = { dialog = null; toast(savedText); vm.load() }) {
                container.admin.addItem(vendorId, CreateItemRequest(categoryId, name.trim(), nameAr.trim().ifBlank { null }, nameEn.trim().ifBlank { null }, null, price.toDouble(), imageUrl.trim().ifBlank { null }))
            }
        }) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { c -> FilterChip(selected = categoryId == c.id, onClick = { categoryId = c.id }, label = { Text(c.displayName()) }) }
            }
            FormField(name, { name = it }, stringResource(R.string.item_name))
            FormField(nameAr, { nameAr = it }, "\u0627\u0644\u0627\u0633\u0645 \u0628\u0627\u0644\u0639\u0631\u0628\u064a")
            FormField(nameEn, { nameEn = it }, "Name in English")
            val pickerContext = androidx.compose.ui.platform.LocalContext.current
            val pickImage = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.GetContent(),
            ) { uri ->
                if (uri != null) {
                    actions.run {
                        val bytes = pickerContext.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                        imageUrl = container.admin.uploadImage(bytes, pickerContext.contentResolver.getType(uri) ?: "image/jpeg")
                    }
                }
            }
            FormField(imageUrl, { imageUrl = it }, "Image URL")
            androidx.compose.material3.TextButton(onClick = { pickImage.launch("image/*") }) {
                Text(t("Choose a picture from the phone", "اختار صورة من الموبايل"))
            }
            FormField(price, { price = it }, stringResource(R.string.price), keyboard = KeyboardType.Decimal)
        }
    }
    nutritionEditing?.let { item ->
        var calories by rememberSaveable(item.id) { mutableStateOf("") }
        var protein by rememberSaveable(item.id) { mutableStateOf("") }
        var carbs by rememberSaveable(item.id) { mutableStateOf("") }
        var fat by rememberSaveable(item.id) { mutableStateOf("") }
        var fiber by rememberSaveable(item.id) { mutableStateOf("") }
        var serving by rememberSaveable(item.id) { mutableStateOf("") }
        var tags by rememberSaveable(item.id) { mutableStateOf("") }
        var allergens by rememberSaveable(item.id) { mutableStateOf("") }
        FormDialog("Nutrition · ${item.name}", "Save", calories.toIntOrNull()!=null&&protein.toDoubleOrNull()!=null&&carbs.toDoubleOrNull()!=null&&fat.toDoubleOrNull()!=null&&fiber.toDoubleOrNull()!=null,
            {nutritionEditing=null}, {
                actions.run(onSuccess={nutritionEditing=null;toast(tx("Nutrition saved", "تم حفظ القيم الغذائية"))}) {
                    container.nutrition.updateNutrition(item.id,NutritionRequest(
                        calories.toInt(),protein.toDouble(),carbs.toDouble(),fat.toDouble(),fiber.toDouble(),serving,
                        tags.split(",").map{it.trim().lowercase()}.filter{it.isNotBlank()},
                        allergens.split(",").map{it.trim().lowercase()}.filter{it.isNotBlank()},false
                    ))
                }
            }) {
            FormField(calories,{calories=it},"Calories (kcal)",keyboard=KeyboardType.Number,placeholder="500")
            FormField(protein,{protein=it},"Protein (g)",keyboard=KeyboardType.Decimal,placeholder="20")
            FormField(carbs,{carbs=it},"Carbohydrates (g)",keyboard=KeyboardType.Decimal,placeholder="50")
            FormField(fat,{fat=it},"Fat (g)",keyboard=KeyboardType.Decimal,placeholder="15")
            FormField(fiber,{fiber=it},"Fiber (g)",keyboard=KeyboardType.Decimal,placeholder="5")
            FormField(serving,{serving=it},"Serving size",placeholder="1 serving")
            FormField(tags,{tags=it},"Dietary tags (comma separated)")
            FormField(allergens,{allergens=it},"Allergens (comma separated)")
        }
    }
    editing?.let { item ->
        var price by rememberSaveable(item.id) { mutableStateOf(item.price.amount) }
        var imageUrl by rememberSaveable(item.id) { mutableStateOf(item.imageUrl.orEmpty()) }
        // who pays for this item: the company, the employee, or a share. Null keeps the company's policies in charge.
        var subsidyOwner by rememberSaveable(item.id) { mutableStateOf<String?>(null) }
        var subsidyPercent by rememberSaveable(item.id) { mutableStateOf("") }
        androidx.compose.runtime.LaunchedEffect(item.id) {
            runCatching { container.admin.itemSubsidy(item.id) }.onSuccess { dto ->
                subsidyOwner = dto.owner
                subsidyPercent = dto.percent?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
            }
        }
        FormDialog(item.displayName(), stringResource(R.string.save), price.toDoubleOrNull() != null, { editing = null }, {
            actions.run(onSuccess = { editing = null; toast(savedText); vm.load() }) {
                container.admin.updateItem(item.id, UpdateItemRequest(price = price.toDouble(), imageUrl = imageUrl.trim()))
                container.admin.setItemSubsidy(item.id, ItemSubsidyRequest(
                    subsidyOwner = subsidyOwner,
                    subsidyPercent = if (subsidyOwner == "PARTIAL") subsidyPercent.toDoubleOrNull() else null,
                ))
            }
        }) {
            FormField(price, { price = it }, stringResource(R.string.price), keyboard = KeyboardType.Decimal)
            val pickerContext = androidx.compose.ui.platform.LocalContext.current
            val pickImage = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.GetContent(),
            ) { uri ->
                if (uri != null) {
                    actions.run {
                        val bytes = pickerContext.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                        imageUrl = container.admin.uploadImage(bytes, pickerContext.contentResolver.getType(uri) ?: "image/jpeg")
                    }
                }
            }
            FormField(imageUrl, { imageUrl = it }, "Image URL")
            androidx.compose.material3.TextButton(onClick = { pickImage.launch("image/*") }) {
                Text(t("Choose a picture from the phone", "اختار صورة من الموبايل"))
            }
            ItemSubsidySection(subsidyOwner, subsidyPercent, { subsidyOwner = it }, { subsidyPercent = it })
        }
    }
}

// ------------------------------------------------------------------ incoming orders (vendor manager / admin)

private val FILTERS = listOf("SUBMITTED", "ACCEPTED", "PREPARING", "READY", null)

@Composable
fun AdminOrdersScreen(container: AppContainer, onBack: () -> Unit) {
    // Everything by default: an order the kitchen already accepted must not disappear from the list that showed it.
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val vm = rememberLoader("admin-orders-${filter ?: "all"}") {
        coroutineScope {
            val single = async { container.orders.all(filter) }
            val shared = async { container.groups.all(filter) }
            single.await() to shared.await()
        }
    }
    LaunchedEffect(filter) { while (true) { delay(15_000); vm.load() } }
    val actions = rememberActions()
    var cancelTarget by remember { mutableStateOf<com.app.mealflow.core.network.OrderDto?>(null) }
    var rejectTarget by remember { mutableStateOf<OrderDto?>(null) }

    ScreenScaffold(title = stringResource(R.string.admin_orders), onBack = onBack) { padding ->
        Column(Modifier.padding(padding)) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FILTERS.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(if (f == null) stringResource(R.string.filter_all) else statusLabel(f)) })
                }
            }
            StateContent(vm) { (orders, groups) ->
                if (orders.isEmpty() && groups.isEmpty()) EmptyView(stringResource(R.string.no_orders))
                else LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Shared orders: the vendor prepares the merged list; the per-person detail shows who pays what.
                    items(groups, key = { "g-" + it.id }) { g ->
                        SectionCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                StatusChip(statusLabel(g.status), statusColor(g.status))
                            }
                            Text(g.vendorName + "  -  " + stringResource(R.string.group_badge) + "  -  " + stringResource(R.string.people_count, g.members.size),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.all_items_for_vendor), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                            g.consolidated.forEach { LabeledRow("${it.quantity} x ${it.name}" + (it.options?.let { o -> " ($o)" } ?: ""), it.total.label()) }
                            Text(stringResource(R.string.by_person), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                            g.members.filter { it.lines.isNotEmpty() }.forEach { m ->
                                LabeledRow(m.employeeName + ": " + m.lines.joinToString { "${it.quantity} x ${it.name}" }, m.employeePays.label())
                            }
                            LabeledRow(stringResource(R.string.total_to_pay), g.employeesPay.label(), emphasized = true)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                nextActions(g.status).forEach { (action, label) ->
                                    Button(onClick = { actions.run(onSuccess = vm::load) { container.groups.action(g.id, action) } }) { Text(stringResource(label)) }
                                }
                            }
                        }
                    }
                    // Live work first: a kitchen should not scroll past finished orders to find the one to cook.
                    items(orders.sortedBy { it.status in setOf("DELIVERED", "REJECTED", "CANCELLED") }, key = { it.id }) { o ->
                        SectionCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(o.employeeName.ifBlank { o.vendorName }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                StatusChip(statusLabel(o.status), statusColor(o.status))
                            }
                            Text(o.vendorName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            o.lines.forEach { LabeledRow("${it.quantity} x ${it.name}", it.total.label()) }
                            o.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
                            LabeledRow(stringResource(R.string.you_pay), o.employeePays.label(), emphasized = true)
                            // The employee asked to cancel after the kitchen started: the restaurant alone answers, and
                            // the order keeps cooking until it does.
                            if (o.cancelRequestStatus == "PENDING") {
                                Text(
                                    t("The employee asked to cancel this order. Accepting cancels it and returns the money; refusing lets it go on.",
                                      "الموظف طلب إلغاء الطلب. لو قبلت يتلغي والفلوس ترجع، ولو رفضت الطلب يكمل."),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { actions.run(onSuccess = vm::load) { container.orders.decideCancelRequest(o.id, true) } }) {
                                        Text(t("Accept the cancellation", "موافق على الإلغاء"))
                                    }
                                    OutlinedButton(onClick = { actions.run(onSuccess = vm::load) { container.orders.decideCancelRequest(o.id, false) } }) {
                                        Text(t("Keep the order", "رفض الإلغاء"))
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                nextActions(o.status).forEach { (action, label) ->
                                    Button(onClick = {
                                        // A refusal is the one action that owes the employee an explanation, so it asks
                                        // for one instead of closing the order with nothing to say.
                                        if (action == "reject") rejectTarget = o
                                        else actions.run(onSuccess = vm::load) { container.orders.action(o.id, action) }
                                    }) { Text(stringResource(label)) }
                                }
                                // The restaurant can close an order it has already started preparing; it is not the
                                // employee's cancel and it does not delete the order, it records who closed it and why.
                                if (VENDOR_CANCEL_READY && o.status in setOf("SUBMITTED", "ACCEPTED", "PREPARING")) {
                                    OutlinedButton(onClick = { cancelTarget = o }) { Text(t("Cancel the order", "إلغاء الطلب")) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    rejectTarget?.let { order ->
        var reason by remember(order.id) { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text(t("Refuse this order?", "رفض الطلب ده؟")) },
            text = {
                Column {
                    Text(t("The employee will read this reason.", "الموظف هيقرا السبب ده."), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(t("Reason", "السبب")) }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val why = reason.trim()
                    rejectTarget = null
                    actions.run(onSuccess = vm::load) { container.orders.action(order.id, "reject", why.ifBlank { null }) }
                }) { Text(t("Refuse", "ارفض")) }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text(t("Back", "رجوع")) } },
        )
    }
    cancelTarget?.let { order ->
        var reason by remember(order.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text(t("Cancel this order", "إلغاء الطلب ده")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        t("The reason is recorded with the order, and the allowance, the deferred amount and the cash are unwound. The order stays in the reports as cancelled.",
                          "السبب بيتسجل مع الطلب، والبدل والآجل والكاش بيترجعوا. الطلب بيفضل في التقارير كملغي."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(reason, { reason = it }, label = { Text(t("Reason", "السبب")) }, singleLine = false)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = reason.isNotBlank(),
                    onClick = {
                        actions.run(onSuccess = { cancelTarget = null; vm.load() }) {
                            container.orders.vendorCancel(order.id, reason.trim())
                        }
                    },
                ) { Text(t("Cancel the order", "إلغاء الطلب")) }
            },
            dismissButton = { TextButton(onClick = { cancelTarget = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * A restaurant cancelling an order it has already started preparing. The app side is finished and calls
 * POST /api/v1/orders/{id}/vendor-cancel with a required reason; the switch stays false until that endpoint is live, so
 * nobody is shown a button that fails. Flipping it to true is the only change needed once the server ships it.
 */
private const val VENDOR_CANCEL_READY = false

private fun nextActions(status: String): List<Pair<String, Int>> = when (status) {
    "SUBMITTED" -> listOf("accept" to R.string.accept, "reject" to R.string.reject)
    "ACCEPTED" -> listOf("prepare" to R.string.prepare)
    "PREPARING" -> listOf("ready" to R.string.mark_ready)
    "READY" -> listOf("deliver" to R.string.deliver)
    else -> emptyList()
}

// ------------------------------------------------------------------ platform administrator

@Composable
fun AdminCompanyScreen(container: AppContainer, onBack: () -> Unit) {
    var company by rememberSaveable { mutableStateOf("") }
    var adminName by rememberSaveable { mutableStateOf("") }
    var adminEmail by rememberSaveable { mutableStateOf("") }
    var adminPassword by rememberSaveable { mutableStateOf("") }
    val actions = rememberActions()
    val toast = toastOf()
    val createdText = stringResource(R.string.company_created)
    val valid = company.isNotBlank() && adminName.isNotBlank() && adminEmail.isNotBlank() && adminPassword.length >= 10

    ScreenScaffold(title = stringResource(R.string.admin_companies), onBack = onBack) { padding ->
        Column(Modifier.padding(padding)) {
            FormColumn {
                FormField(company, { company = it }, stringResource(R.string.company_name))
                FormField(adminName, { adminName = it }, stringResource(R.string.admin_name))
                FormField(adminEmail, { adminEmail = it }, stringResource(R.string.admin_email), keyboard = KeyboardType.Email)
                FormField(adminPassword, { adminPassword = it }, stringResource(R.string.initial_password))
                Button(
                    onClick = {
                        actions.run(onSuccess = { toast(createdText); company = ""; adminName = ""; adminEmail = ""; adminPassword = "" }) {
                            container.admin.registerCompany(RegisterCompanyRequest(company.trim(), adminName.trim(), adminEmail.trim(), adminPassword))
                        }
                    },
                    enabled = valid, modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.create)) }
            }
        }
    }
}

// ------------------------------------------------------------------ inventory

@Composable
fun AdminInventoryScreen(container: AppContainer, onBack: () -> Unit) {
    val vendorsVm = rememberLoader("inventory-vendors") { container.catalog.vendors() }
    val vendorsState by vendorsVm.state.collectAsStateWithLifecycle()
    var selectedVendor by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var showRecipe by remember { mutableStateOf(false) }
    var refreshKey by rememberSaveable { mutableStateOf(0) }
    ScreenScaffold(title = stringResource(R.string.inventory_title), onBack = onBack, actions = {
        Row { TextButton(onClick={if(selectedVendor!=null)showRecipe=true}){Text(t("Recipe", "المكونات"))} ; AddAction { if (selectedVendor != null) showCreate = true } }
    }) { padding ->
        Column(Modifier.padding(padding)) {
            when (val state = vendorsState) {
                UiState.Loading -> androidx.compose.material3.CircularProgressIndicator(Modifier.padding(16.dp))
                is UiState.Error -> Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.inventory_load_failed), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = vendorsVm::load) { Text(stringResource(R.string.retry)) }
                }
                is UiState.Success -> {
                    val vendors = state.data
                    if (selectedVendor == null) selectedVendor = vendors.firstOrNull()?.id
                    if (vendors.isEmpty()) EmptyView(stringResource(R.string.inventory_create_vendor_first))
                    else {
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            vendors.forEach { vendor ->
                                FilterChip(selected = selectedVendor == vendor.id, onClick = { selectedVendor = vendor.id }, label = { Text(vendor.name) })
                            }
                        }
                        selectedVendor?.let { vendorId -> InventoryStockList(container, vendorId, refreshKey) }
                    }
                }
            }
        }
    }
    if(showRecipe && selectedVendor!=null){
        val vendorId=selectedVendor!!
        val stockVm=rememberLoader("recipe-stock-$vendorId") { container.inventory.list(vendorId) }
        var menuItemId by rememberSaveable { mutableStateOf("") }
        val selected=remember { androidx.compose.runtime.mutableStateMapOf<String,String>() }
        val actions=rememberActions(); val toast=toastOf()
        AlertDialog(onDismissRequest={showRecipe=false},title={Text(t("Configure menu recipe", "إعداد مكونات الصنف"))},text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(t("Set ingredient quantities consumed for one menu item.", "حدد كميات المكونات اللي بتتستهلك في الصنف الواحد."),style=MaterialTheme.typography.bodySmall)
                FormField(menuItemId,{menuItemId=it},"Menu item ID")
                StateContent(stockVm){stocks->
                    if(stocks.isEmpty()) Text(t("Create ingredient stock items first.", "اعمل أصناف مخزون للمكونات الأول."))
                    stocks.forEach { stock ->
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Checkbox(checked=selected.containsKey(stock.id),onCheckedChange={checked->if(checked)selected[stock.id]="1" else selected.remove(stock.id)})
                            Column(Modifier.weight(1f)){
                                Text(stock.name,style=MaterialTheme.typography.bodyMedium)
                                Text(tx("Available ", "المتاح: ") + "${stock.available} ${stock.unit}",style=MaterialTheme.typography.labelSmall)
                            }
                            if(selected.containsKey(stock.id)) FormField(selected[stock.id]?:"1",{selected[stock.id]=it},"Qty/${stock.unit}",keyboard=KeyboardType.Decimal)
                        }
                    }
                }
            }
        },confirmButton={TextButton(enabled=menuItemId.isNotBlank()&&selected.isNotEmpty()&&selected.values.all{it.toDoubleOrNull()?.let{q->q>0}==true},onClick={
            actions.run(onSuccess={showRecipe=false;toast(tx("Recipe saved", "تم حفظ الوصفة"))}){
                container.inventory.saveRecipe(vendorId,menuItemId.trim(),selected.map{(id,qty)->RecipeLineRequest(id,qty.toDouble())})
            }
        }){Text(t("Save recipe", "احفظ المكونات"))}},dismissButton={TextButton(onClick={showRecipe=false}){Text(stringResource(R.string.cancel))}})
    }

    if (showCreate && selectedVendor != null) {
        var menuItemId by rememberSaveable { mutableStateOf("") }
        var name by rememberSaveable { mutableStateOf("") }
        var sku by rememberSaveable { mutableStateOf("") }
        var unit by rememberSaveable { mutableStateOf("portion") }
        var opening by rememberSaveable { mutableStateOf("") }
        var threshold by rememberSaveable { mutableStateOf("") }
        val actions = rememberActions()
        val toast = toastOf()
        val stockCreatedText = stringResource(R.string.inventory_stock_created)
        FormDialog(
            title = stringResource(R.string.inventory_add_stock), confirmLabel = stringResource(R.string.create),
            enabled = name.isNotBlank() && unit.isNotBlank() && opening.toDoubleOrNull() != null && threshold.toDoubleOrNull() != null,
            onDismiss = { showCreate = false },
            onConfirm = {
                actions.run(onSuccess = { showCreate = false; refreshKey += 1; toast(stockCreatedText) }) {
                    container.inventory.create(selectedVendor!!, CreateStockRequest(menuItemId.trim().takeIf { it.isNotBlank() }, sku.takeIf { it.isNotBlank() }, name.trim(), unit.trim(), opening.toDouble(), threshold.toDouble()))
                }
            },
        ) {
            Text(t("Leave menu item ID empty for a reusable ingredient; fill it only for a direct one-to-one stock link.", "سيب رقم الصنف فاضي لو المكوّن بيتعاد استخدامه؛ املأه بس لو مربوط بصنف واحد بالتحديد."), style = MaterialTheme.typography.bodySmall)
            FormField(menuItemId, { menuItemId = it }, "Menu item ID (optional)")
            FormField(name, { name = it }, stringResource(R.string.inventory_stock_name))
            FormField(sku, { sku = it }, stringResource(R.string.inventory_sku))
            FormField(unit, { unit = it }, stringResource(R.string.inventory_unit))
            FormField(opening, { opening = it }, stringResource(R.string.inventory_opening), keyboard = KeyboardType.Decimal)
            FormField(threshold, { threshold = it }, stringResource(R.string.inventory_threshold), keyboard = KeyboardType.Decimal)
        }
    }
}

@Composable
private fun InventoryStockList(container: AppContainer, vendorId: String, refreshKey: Int) {
    val vm = rememberLoader("inventory-stock-$vendorId-$refreshKey") { container.inventory.list(vendorId) }
    val actions = rememberActions()
    val toast = toastOf()
    val stockAdjustedText = stringResource(R.string.inventory_stock_adjusted)
    val manualIncrementReason = stringResource(R.string.inventory_manual_adjustment)
    StateContent(vm) { stock ->
        if (stock.isEmpty()) EmptyView(stringResource(R.string.inventory_empty))
        else LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(stock, key = { it.id }) { item ->
                var showHistory by rememberSaveable(item.id) { mutableStateOf(false) }
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.inventory_available, "${item.available} ${item.unit}", item.reserved.toString(), item.onHand.toString()), style = MaterialTheme.typography.bodySmall)
                            Text("${stockStatusLabel(item.status)} · " + (item.menuItemId?.take(8)?.let { t("Menu item $it", "صنف منيو $it") } ?: t("Reusable ingredient", "مكوّن يُستخدم أكتر من مرة")),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = {
                                actions.run(onSuccess = { toast(stockAdjustedText); vm.load() }) {
                                    container.inventory.adjust(item.id, -1.0, manualIncrementReason, java.util.UUID.randomUUID().toString())
                                }
                            }) { Text("-1") }
                            TextButton(onClick = {
                                actions.run(onSuccess = { toast(stockAdjustedText); vm.load() }) {
                                    container.inventory.adjust(item.id, 1.0, manualIncrementReason, java.util.UUID.randomUUID().toString())
                                }
                            }) { Text("+1") }
                        }
                    }
                    TextButton(onClick = { showHistory = !showHistory }) { Text(stringResource(R.string.inventory_history)) }
                    if (showHistory) InventoryMovementHistory(container, item.id, refreshKey)
                }
            }
        }
    }
}

@Composable
private fun InventoryMovementHistory(container: AppContainer, stockId: String, refreshKey: Int) {
    val vm = rememberLoader("inventory-history-$stockId-$refreshKey") { container.inventory.movements(stockId) }
    StateContent(vm) { movements ->
        if (movements.isEmpty()) Text(stringResource(R.string.inventory_no_history), style = MaterialTheme.typography.bodySmall)
        else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            movements.forEach { movement ->
                Text("${movement.movementType}: ${movement.quantity} → ${movement.balanceAfter}", style = MaterialTheme.typography.bodySmall)
                movement.reason?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}


/**
 * Who pays for one item. It sits inside the item dialog, and the screenshot harness renders this same composable,
 * so what the picture shows is what the screen shows.
 */
@Composable
fun ItemSubsidySection(
    subsidyOwner: String?,
    subsidyPercent: String,
    onOwner: (String?) -> Unit,
    onPercent: (String) -> Unit,
) {
    androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 8.dp))
    Text(t("Who pays for this item?", "مين اللي بيدفع تمن الصنف ده؟"), style = MaterialTheme.typography.titleSmall)
    val choices = listOf(
        null to t("The company's rules", "حسب قواعد الشركة"),
        "COMPANY" to t("On the company", "على الشركة"),
        "EMPLOYEE" to t("On the employee", "على الموظف"),
        "PARTIAL" to t("Shared", "مدعوم جزئيًا"),
    )
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        choices.forEach { (value, label) ->
            Row(
                Modifier.fillMaxWidth()
                    .clickable { onOwner(value) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = subsidyOwner == value, onClick = { onOwner(value) })
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
    if (subsidyOwner == "PARTIAL") {
        FormField(subsidyPercent, onPercent, t("Company's share %", "نسبة الشركة %"), keyboard = KeyboardType.Number, placeholder = "50")
    }
    Text(
        when (subsidyOwner) {
            "COMPANY" -> t("The employee pays nothing for this item.", "الموظف مش هيدفع حاجة في الصنف ده.")
            "EMPLOYEE" -> t("The employee pays for this item in full.", "الموظف هيدفع الصنف ده كامل.")
            "PARTIAL" -> t("The company pays the share above, the employee pays the rest.", "الشركة بتدفع النسبة اللي فوق، والموظف بيدفع الباقي.")
            else -> t("The company allowance decides, as it does for every other item.", "بدل الشركة هو اللي بيحدد، زي باقي الأصناف.")
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Stock states come from the server in English; say them in the reader's language. */
@androidx.compose.runtime.Composable
private fun stockStatusLabel(status: String): String = when (status.uppercase()) {
    "OK", "IN_STOCK" -> t("in stock", "متاح")
    "LOW", "LOW_STOCK" -> t("running low", "قرب يخلص")
    "OUT", "OUT_OF_STOCK" -> t("out of stock", "خلص")
    else -> status.lowercase().replace('_', ' ')
}

/** 20.0 reads as 20 in a field a person types into. */
private fun plainPercent(value: Double?): String = when {
    value == null -> ""
    value % 1.0 == 0.0 -> value.toInt().toString()
    else -> value.toString()
}
