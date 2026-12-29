package com.app.mealflow.feature.maintenance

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.MaintenanceCreateRequest
import com.app.mealflow.core.network.MaintenanceRequestDto
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.extra
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.tx

/**
 * Maintenance, for the administrator only. A request, a tradesman, his price, the approval, the visit, the office boy's
 * photo that it was done, and the payment. The employee never sees this screen.
 */
@Composable
fun MaintenanceScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = rememberLoader("maintenance") { container.office.maintenance() }
    val actions = rememberActions()
    var creating by remember { mutableStateOf(false) }
    var quoting by remember { mutableStateOf<MaintenanceRequestDto?>(null) }
    var naming by remember { mutableStateOf<MaintenanceRequestDto?>(null) }
    ScreenScaffold(title = t("Maintenance", "الصيانة"), onBack = onBack, actions = {
        TextButton(onClick = { creating = true }) { Text(t("New request", "طلب جديد")) }
    }) { padding ->
        StateContent(vm, Modifier.padding(padding)) { list ->
            if (list.isEmpty()) EmptyView(t("No maintenance requests yet.", "مفيش طلبات صيانة لسه."))
            else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(list, key = { it.id }) { m ->
                    SectionCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(m.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusChip(statusLabel(m.status), when (m.status) {
                                "PAID", "CONFIRMED" -> MaterialTheme.extra.success
                                "REJECTED", "CANCELLED" -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.extra.info
                            })
                        }
                        m.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        m.vendorName?.let { LabeledRow(t("Vendor", "المورد"), it) }
                        m.quoteAmount?.let { LabeledRow(t("Price", "السعر"), com.app.mealflow.feature.office.egp(it), emphasized = true) }
                        m.scheduledAt?.let { LabeledRow(t("Visit", "الزيارة"), formatInstant(it)) }
                        m.locationName?.let { LabeledRow(t("Where", "المكان"), it + (m.locationNote?.let { n -> " · $n" } ?: "")) }
                        m.completionPhotoUrl?.let { Text(t("Done, with a photo on file.", "تم، وفيه صورة محفوظة."), style = MaterialTheme.typography.bodySmall) }
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            when (m.status) {
                                "REQUESTED" -> {
                                    OutlinedButton(onClick = { naming = m }) { Text(t("Name the vendor", "حدد المورد")) }
                                    Button(onClick = { quoting = m }) { Text(t("Price", "سعر")) }
                                }
                                "QUOTED" -> Button(onClick = { actions.run(onSuccess = vm::load) { container.office.maintenanceApprove(m.id) } }) { Text(t("Approve", "موافقة")) }
                                "APPROVED" -> OutlinedButton(onClick = { actions.run(onSuccess = vm::load) { container.office.maintenanceSchedule(m.id, java.time.OffsetDateTime.now().plusDays(1).toString()) } }) { Text(t("Book tomorrow", "احجز بكرة")) }
                                "SCHEDULED" -> Button(onClick = { actions.run(onSuccess = vm::load) { container.office.maintenanceDone(m.id, null) } }) { Text(t("Work done", "تم الشغل")) }
                                "DONE" -> Button(onClick = { actions.run(onSuccess = vm::load) { container.office.maintenanceConfirm(m.id) } }) { Text(t("Confirm", "تأكيد")) }
                                "CONFIRMED" -> Button(onClick = { actions.run(onSuccess = vm::load) { container.office.maintenancePaid(m.id) } }) { Text(t("Vendor paid", "تم دفع المورد")) }
                            }
                        }
                    }
                }
            }
        }
    }
    if (creating) CreateDialog(container, onDismiss = { creating = false }, onCreated = { creating = false; vm.load() })
    quoting?.let { m ->
        var amount by rememberSaveable { mutableStateOf("") }
        var note by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { quoting = null },
            title = { Text(t("Price for ", "سعر ") + m.title) },
            text = {
                Column {
                    FormField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, t("Price (EGP)", "السعر (جنيه)"), keyboard = KeyboardType.Number)
                    FormField(note, { note = it }, t("What it covers (optional)", "بيشمل إيه (اختياري)"))
                }
            },
            confirmButton = {
                TextButton(enabled = (amount.toDoubleOrNull() ?: 0.0) >= 0.0 && amount.isNotBlank(), onClick = {
                    val value = amount.toDouble()
                    quoting = null
                    actions.run(onSuccess = vm::load) { container.office.maintenanceQuote(m.id, value, note) }
                }) { Text(t("Save", "حفظ")) }
            },
            dismissButton = { TextButton(onClick = { quoting = null }) { Text(t("Cancel", "إلغاء")) } },
        )
    }
    naming?.let { m ->
        var name by rememberSaveable { mutableStateOf(m.vendorName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { naming = null },
            title = { Text(t("Who does the work", "مين هيعمل الشغل")) },
            text = { FormField(name, { name = it }, t("Vendor or tradesman", "المورد أو الفني")) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val value = name.trim()
                    naming = null
                    actions.run(onSuccess = vm::load) { container.office.maintenanceVendor(m.id, value) }
                }) { Text(t("Save", "حفظ")) }
            },
            dismissButton = { TextButton(onClick = { naming = null }) { Text(t("Cancel", "إلغاء")) } },
        )
    }
}

@Composable
private fun CreateDialog(container: AppContainer, onDismiss: () -> Unit, onCreated: () -> Unit) {
    val actions = rememberActions()
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("New maintenance request", "طلب صيانة جديد")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FormField(title, { title = it }, t("What is broken", "إيه اللي باظ"))
                FormField(description, { description = it }, t("Details (optional)", "تفاصيل (اختياري)"))
                FormField(photo, { photo = it }, t("Photo link (optional)", "لينك صورة (اختياري)"))
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                onCreated()
                actions.run { container.office.createMaintenance(MaintenanceCreateRequest(title.trim(), description.ifBlank { null }, photo.ifBlank { null })) }
            }) { Text(t("Create", "إنشاء")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "إلغاء")) } },
    )
}

private fun statusLabel(status: String): String = when (status) {
    "REQUESTED" -> tx("Requested", "مطلوب")
    "QUOTED" -> tx("Priced", "اتسعّر")
    "APPROVED" -> tx("Approved", "تمت الموافقة")
    "SCHEDULED" -> tx("Visit booked", "الزيارة محجوزة")
    "DONE" -> tx("Work done", "تم الشغل")
    "CONFIRMED" -> tx("Confirmed", "مؤكد")
    "PAID" -> tx("Vendor paid", "المورد اتدفع")
    "REJECTED" -> tx("Rejected", "مرفوض")
    else -> tx("Cancelled", "ملغي")
}
