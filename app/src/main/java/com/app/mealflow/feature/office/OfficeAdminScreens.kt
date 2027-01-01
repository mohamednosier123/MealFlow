package com.app.mealflow.feature.office

import com.app.mealflow.core.ui.LabeledRow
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.OfficeProviderDto
import com.app.mealflow.core.network.OfficeSettingsRequest
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf

/** A company administrator's Office Services setup: on or off, how people may pay, the credit limit, delivery locations, categories and who the office boys are. */
@Composable
fun OfficeAdminScreen(container: AppContainer, onBack: () -> Unit) {
    val data = rememberLoader("office-admin") { Triple(container.office.settings(), container.office.locations(), container.office.providers()) }
    ScreenScaffold(title = t("Office settings", "إعدادات خدمات المكتب"), onBack = onBack) { padding ->
        StateContent(data, Modifier.padding(padding)) { (settings, locations, providers) ->
            val actions = rememberActions()
            val toast = toastOf()
            val savedText = t("Saved", "تم الحفظ")
            val addedText = t("Added", "تمت الإضافة")
            var enabled by rememberSaveable { mutableStateOf(settings.enabled) }
            var payLater by rememberSaveable { mutableStateOf(settings.payLaterEnabled) }
    var allowCash by rememberSaveable { mutableStateOf(settings.allowCashToProvider) }
    var allowWeek by rememberSaveable { mutableStateOf(settings.allowCreditWeek) }
    var allowMonth by rememberSaveable { mutableStateOf(settings.allowCreditMonth) }
    var prepMinutes by rememberSaveable { mutableStateOf(settings.expectedPrepMinutes.toString()) }
    var companyRate by rememberSaveable { mutableStateOf("%.2f".format((settings.platformRateCompany ?: 0.0) * 100)) }
    val reimb = rememberLoader("admin-reimbursements") { container.office.reimbursements() }
    val credit = rememberLoader("admin-provider-credit") { container.office.providerCredit() }
    val fees = rememberLoader("admin-platform-fees") { container.office.platformFees() }
            var payNow by rememberSaveable { mutableStateOf(settings.payImmediatelyEnabled) }
            var period by rememberSaveable { mutableStateOf(settings.settlementPeriod) }
            var limit by rememberSaveable { mutableStateOf(settings.defaultCreditLimit?.toString() ?: "") }
            var newLocation by rememberSaveable { mutableStateOf("") }
            var parent by rememberSaveable { mutableStateOf<String?>(null) }
            var newCategory by rememberSaveable { mutableStateOf("") }
            var scoping by remember { mutableStateOf<OfficeProviderDto?>(null) }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SectionCard {
                    ToggleRow(t("Office Services are on", "خدمات المكتب مفعّلة"), enabled) { enabled = it }
                    ToggleRow(t("Allow \"pay on delivery\"", "السماح بالدفع عند الاستلام"), payNow) { payNow = it }
                    ToggleRow(t("Allow the employee tab (pay later)", "السماح بالحساب الآجل (الدفع لاحقاً)"), payLater) { payLater = it }
                    // the office boy's own credit: cash at the door, or a due date he agrees to
                    ToggleRow(t("Allow cash to the office boy", "السماح بالكاش للأوفيس بوي"), allowCash) { allowCash = it }
                    ToggleRow(t("Allow credit to the end of the week", "السماح بالآجل لآخر الأسبوع"), allowWeek) { allowWeek = it }
                    ToggleRow(t("Allow credit to the end of the month", "السماح بالآجل لآخر الشهر"), allowMonth) { allowMonth = it }
                    FormField(prepMinutes, { prepMinutes = it.filter(Char::isDigit).take(5) }, t("Expected prep time in minutes", "وقت التجهيز المتوقع بالدقائق"), keyboard = KeyboardType.Number)
                    // the platform's rate on what the company is charged, as a percentage. The office boy's side has no field on purpose.
                    FormField(companyRate, { companyRate = it.filter { c -> c.isDigit() || c == '.' } }, t("Platform fee on company orders (%)", "عمولة المنصة على طلبات الشركة (%)"), keyboard = KeyboardType.Decimal)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        FilterChip(selected = period == "WEEKLY", onClick = { period = "WEEKLY" }, label = { Text(t("Weekly settlement", "تسوية أسبوعية")) })
                        FilterChip(selected = period == "MONTHLY", onClick = { period = "MONTHLY" }, label = { Text(t("Monthly settlement", "تسوية شهرية")) })
                    }
                    FormField(limit, { limit = it }, t("Default credit limit (EGP, empty = none)", "حد الائتمان الافتراضي (جنيه، فاضي = بدون حد)"), keyboard = KeyboardType.Decimal)
                    Button(
                        enabled = payNow || payLater, modifier = Modifier.fillMaxWidth(),
                        onClick = { actions.run(onSuccess = { toast(savedText) }) { container.office.saveSettings(OfficeSettingsRequest(enabled, payLater, payNow, period, "SATURDAY", limit.toDoubleOrNull(), prepMinutes.toIntOrNull(), allowCash, allowWeek, allowMonth, (companyRate.toDoubleOrNull() ?: 0.0) / 100.0, null)) } },
                    ) { Text(t("Save settings", "حفظ الإعدادات")) }
                }
                SectionTitle(t("Delivery locations", "أماكن التسليم"))
                SectionCard {
                    if (locations.isEmpty()) Text(t("Add at least one location so employees can choose where to receive things.", "أضف مكان واحد على الأقل علشان الموظف يختار مكان الاستلام."), style = MaterialTheme.typography.bodySmall)
                    locations.forEach { Text(it.path.ifBlank { it.name }, style = MaterialTheme.typography.bodyMedium) }
                    FormField(newLocation, { newLocation = it }, t("New location (building, floor, department...)", "مكان جديد (مبنى، دور، قسم...)"))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        FilterChip(selected = parent == null, onClick = { parent = null }, label = { Text(t("Top level", "مستوى أعلى")) })
                        locations.forEach { l -> FilterChip(selected = parent == l.id, onClick = { parent = l.id }, label = { Text(l.name) }) }
                    }
                    OutlinedButton(enabled = newLocation.isNotBlank(), onClick = { actions.run(onSuccess = { newLocation = ""; data.load() }) { container.office.createLocation(newLocation.trim(), parent) } }, modifier = Modifier.fillMaxWidth()) { Text(t("Add location", "إضافة مكان")) }
                }
                SectionTitle(t("Product categories", "أقسام المنتجات"))
                SectionCard {
                    FormField(newCategory, { newCategory = it }, t("New category (Drinks, Snacks...)", "قسم جديد (مشروبات، سناكس...)"))
                    OutlinedButton(enabled = newCategory.isNotBlank(), onClick = { actions.run(onSuccess = { newCategory = ""; toast(addedText) }) { container.office.createCategory(newCategory.trim()) } }, modifier = Modifier.fillMaxWidth()) { Text(t("Add category", "إضافة قسم")) }
                    Text(t("Products are added by the office boy from the Stock tab, or by you there too.", "المنتجات بيضيفها المسؤول من تبويب المخزون في لوحة المكتب."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // what the office boys are owed, kept apart from the company tab
                SectionTitle(t("Office boys' money", "فلوس مسؤولي المكتب"))
                SectionCard {
                    StateContent(reimb) { owed ->
                        val due = owed.filter { it.status == "DUE" }
                        if (due.isEmpty()) Text(t("Nothing owed to an office boy right now.", "مفيش مستحقات لمسؤول مكتب دلوقتي."), style = MaterialTheme.typography.bodySmall)
                        else {
                            Text(t("The company owes them ", "الشركة عليهم ") + egp(due.sumOf { it.amount }), style = MaterialTheme.typography.titleSmall)
                            due.forEach { r ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(r.providerName + " · " + egp(r.amount), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { actions.run(onSuccess = { reimb.load(); credit.load() }) { container.office.settleReimbursement(r.id) } }) { Text(t("Mark settled", "تم السداد")) }
                                }
                            }
                        }
                    }
                    StateContent(credit) { rows ->
                        val due = rows.filter { it.status == "DUE" }
                        if (due.isNotEmpty()) {
                            Text(t("Employees owe office boys ", "الموظفين عليهم للمسؤولين ") + egp(due.sumOf { it.amount }), style = MaterialTheme.typography.titleSmall)
                            due.filter { it.overdue }.forEach { c ->
                                // A raw yyyy-mm-dd in an Arabic screen is not a date a person reads; a missing one is said, not left blank.
                                val since = c.dueDate?.let { iso -> runCatching { com.app.mealflow.core.ui.formatDay(java.time.LocalDate.parse(iso.take(10))) }.getOrNull() }
                                Text(
                                    c.employeeName + " · " + egp(c.amount) + (since?.let { t(" · late since ", " · متأخر من ") + it }
                                        ?: t(" · late, no date recorded", " · متأخر من غير تاريخ محدد")),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
                // the platform's cut on what the company is charged, per the rate in the settings
                SectionTitle(t("Platform fees", "عمولة المنصة"))
                SectionCard {
                    StateContent(fees) { report ->
                        LabeledRow(t("Company orders", "طلبات الشركة"), egp(report.companyBase))
                        LabeledRow(t("Platform fee", "عمولة المنصة"), egp(report.companyFee), emphasized = true)
                    }
                }
                SectionTitle(t("Office boys", "مسؤولو المكتب"))
                SectionCard {
                    if (providers.isEmpty()) Text(t("Give an employee the OFFICE_PROVIDER role in Employees, then switch them on here.", "اعطي موظف دور OFFICE_PROVIDER من شاشة الموظفين وبعدين فعّله هنا."), style = MaterialTheme.typography.bodySmall)
                    providers.forEach { p ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(if (p.locationIds.isEmpty()) t("All locations", "كل الأماكن") else t("${p.locationIds.size} locations", "${p.locationIds.size} أماكن"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { scoping = p }) { Text(t("Locations", "الأماكن")) }
                            Switch(checked = p.active, onCheckedChange = { on -> actions.run(onSuccess = data::load) { container.office.setProvider(p.employeeId, on, p.locationIds) } })
                        }
                    }
                }
            }
            scoping?.let { p ->
                var chosen by remember(p.employeeId) { mutableStateOf(p.locationIds.toSet()) }
                AlertDialog(
                    onDismissRequest = { scoping = null }, title = { Text(t("Where ${p.fullName} works", "الأماكن اللي بيخدمها ${p.fullName}")) },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Text(t("Leave all unticked to cover every location.", "سيبها كلها فاضية لتغطية كل الأماكن."), style = MaterialTheme.typography.bodySmall)
                            locations.forEach { l ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = l.id in chosen, onCheckedChange = { on -> chosen = if (on) chosen + l.id else chosen - l.id })
                                    Text(l.path.ifBlank { l.name })
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { scoping = null; actions.run(onSuccess = data::load) { container.office.setProvider(p.employeeId, p.active, chosen.toList()) } }) { Text(t("Save", "حفظ")) } },
                    dismissButton = { TextButton(onClick = { scoping = null }) { Text(t("Back", "رجوع")) } },
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
