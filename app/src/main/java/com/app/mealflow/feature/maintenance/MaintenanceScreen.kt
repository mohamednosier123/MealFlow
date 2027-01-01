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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.app.mealflow.core.network.MaintenanceCreateRequest
import com.app.mealflow.core.network.MaintenanceRequestDto
import com.app.mealflow.core.network.VendorDto
import com.app.mealflow.core.ui.CameraPhotoField
import com.app.mealflow.core.ui.DateTimeField
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.bidi
import com.app.mealflow.core.ui.defaultDateTime
import com.app.mealflow.core.ui.displayName
import com.app.mealflow.feature.office.egp
import com.app.mealflow.core.ui.extra
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.tx

/**
 * Maintenance, as the company runs it: an employee or the service coordinator raises the request with a photo of the
 * problem and how urgent it is, an administrator approves it, the coordinator hands it to a registered vendor with a
 * visit date, that vendor quotes, the administrator approves the price, the vendor finishes with an after photo, the
 * administrator confirms, and finance records the payment.
 *
 * <p>Every role sees the buttons that belong to it and nothing else: the administrator never types a vendor name or a
 * price, and a vendor only ever sees what was assigned to him.
 */
@Composable
fun MaintenanceScreen(container: AppContainer, onBack: () -> Unit) {
    val session = container.sessionStore.session.collectAsStateWithLifecycle(initialValue = null).value
    if (session == null) {
        ScreenScaffold(title = t("Maintenance", "الصيانة"), onBack = onBack) { EmptyView(t("Sign in again.", "سجّل الدخول تاني.")) }
        return
    }
    val roles = session.roles
    val isAdmin = session.isCompanyAdmin || session.isPlatformAdmin
    val isFinance = session.isFinanceAdmin
    val isCoordinator = "SERVICE_COORDINATOR" in roles
    val isVendor = session.isVendorManager
    val isOffice = session.isOfficeProvider
    val canAssign = isAdmin || isCoordinator

    val vm = rememberLoader("maintenance") { container.office.maintenance() }
    val actions = rememberActions()
    var creating by remember { mutableStateOf(false) }
    var assigning by remember { mutableStateOf<MaintenanceRequestDto?>(null) }
    var quoting by remember { mutableStateOf<MaintenanceRequestDto?>(null) }
    var declining by remember { mutableStateOf<MaintenanceRequestDto?>(null) }
    var completing by remember { mutableStateOf<MaintenanceRequestDto?>(null) }

    ScreenScaffold(title = t("Maintenance", "الصيانة"), onBack = onBack, actions = {
        TextButton(onClick = { creating = true }) { Text(t("New request", "طلب جديد")) }
    }) { padding ->
        StateContent(vm, Modifier.padding(padding)) { list ->
            if (list.isEmpty()) EmptyView(t("No maintenance requests yet.", "مفيش طلبات صيانة لسه."))
            else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(list, key = { it.id }) { m ->
                    SectionCard {
                        Text(m.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            StatusChip(statusLabel(m.status), when (m.status) {
                                "PAID", "CONFIRMED" -> MaterialTheme.extra.success
                                "REJECTED", "CANCELLED", "DECLINED" -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.extra.info
                            })
                            if (m.urgency != "NORMAL") StatusChip(urgencyLabel(m.urgency), MaterialTheme.colorScheme.tertiary)
                        }
                        m.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        m.vendorName?.let { LabeledRow(t("Vendor", "المورد"), it) }
                        m.quoteAmount?.let { LabeledRow(t("Price", "السعر"), egp(it), emphasized = true) }
                        LabeledRow(
                            t("Visit", "الزيارة"),
                            m.scheduledAt?.let { formatInstant(it) } ?: t("Not set", "لم يُحدد"),
                        )
                        m.locationName?.let { LabeledRow(t("Where", "المكان"), it + (m.locationNote?.let { n -> " · $n" } ?: "")) }
                        m.completionPhotoUrl?.let { LabeledRow(t("After photo", "صورة بعد الشغل"), t("on file", "محفوظة")) }
                        if (m.offers.isNotEmpty()) {
                            Text(t("Vendor offers", "عروض الموردين"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                            m.offers.forEach { offer ->
                                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(offer.vendorName ?: t("Vendor", "مورد"), style = MaterialTheme.typography.bodyMedium)
                                        Text(offerLabel(offer.status), style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        offer.amount?.let { egp(it) } ?: t("no price yet", "مفيش سعر لسه"),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    if (canAssign && m.status == "QUOTED" && offer.status == "OFFERED") {
                                        TextButton(onClick = { actions.run(onSuccess = vm::load) { container.office.maintenanceSelectOffer(m.id, offer.id) } }) {
                                            Text(t("Choose", "اختار"))
                                        }
                                    }
                                }
                            }
                        }
                        // Once the work is confirmed, the record says who confirmed it and when, for both sides to see.
                        if (m.confirmedAt != null) {
                            Text(
                                t("Confirmed by ", "أكّده ") + (m.confirmedByName ?: "") + " · " + formatInstant(m.confirmedAt),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (m.events.isNotEmpty()) {
                            Text(t("History", "السجل"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                            m.events.takeLast(6).forEach { e ->
                                // the note is the server's English wording, so it is shown only where it is the person's own
                                // words (why a vendor declined or an administrator rejected); everything else is our own label
                                val own = e.note?.takeIf { e.to == "DECLINED" || e.to == "REJECTED" }
                                Text(
                                    bidi(formatInstant(e.at) + " · " + statusLabel(e.to) + (own?.let { n -> " · " + n } ?: "")),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            when {
                                isAdmin && m.status == "REQUESTED" -> {
                                    Button(onClick = { actions.run(onSuccess = vm::load) { container.office.maintenanceApprove(m.id) } }) {
                                        Text(t("Approve the request", "موافقة على الطلب"))
                                    }
                                }
                                canAssign && (m.status == "APPROVED" || m.status == "DECLINED" || m.status == "ASSIGNED" || m.status == "QUOTED") -> {
                                    OutlinedButton(onClick = { assigning = m }) {
                                        Text(t("Invite a vendor", "اعزم مورد"))
                                    }
                                }
                                isVendor && (m.status == "ASSIGNED" || m.status == "QUOTED") && m.offers.any { it.status == "INVITED" } -> {
                                    Button(onClick = { quoting = m }) { Text(t("Send my price", "ابعت سعري")) }
                                    OutlinedButton(onClick = { declining = m }) { Text(t("I cannot take it", "مش هقدر أستلم")) }
                                }
                                isAdmin && m.status == "SELECTED" -> {
                                    Button(onClick = { actions.run(onSuccess = vm::load) { container.office.maintenanceApprovePrice(m.id) } }) {
                                        Text(t("Approve the price", "موافقة على السعر"))
                                    }
                                }
                                isVendor && m.status == "PRICE_APPROVED" -> {
                                    Button(onClick = { completing = m }) { Text(t("Work finished", "خلصت الشغل")) }
                                }
                                (isAdmin || isOffice) && m.status == "DONE" -> {
                                    Button(onClick = { actions.run(onSuccess = vm::load) { container.office.maintenanceConfirm(m.id) } }) {
                                        Text(t("Confirm the work", "تأكيد الشغل"))
                                    }
                                }
                                (isFinance || isAdmin) && m.status == "CONFIRMED" -> {
                                    Button(onClick = { actions.run(onSuccess = vm::load) { container.office.maintenancePaid(m.id) } }) {
                                        Text(t("Record the payment", "تسجيل الدفع"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating) CreateDialog(container, onDismiss = { creating = false }, onCreated = { creating = false; vm.load() })

    assigning?.let { m ->
        AssignDialog(container, m, onDismiss = { assigning = null }, onAssigned = { assigning = null; vm.load() })
    }

    quoting?.let { m ->
        var amount by rememberSaveable { mutableStateOf("") }
        var note by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { quoting = null },
            title = { Text(t("Your price for ", "سعرك لـ ") + m.title) },
            text = {
                Column {
                    FormField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, t("Price (EGP)", "السعر (جنيه)"), keyboard = KeyboardType.Number)
                    FormField(note, { note = it }, t("What it covers (optional)", "بيشمل إيه (اختياري)"))
                }
            },
            confirmButton = {
                TextButton(enabled = amount.toDoubleOrNull() != null, onClick = {
                    val value = amount.toDouble()
                    quoting = null
                    actions.run(onSuccess = vm::load) { container.office.maintenanceQuote(m.id, value, note) }
                }) { Text(t("Send", "إرسال")) }
            },
            dismissButton = { TextButton(onClick = { quoting = null }) { Text(t("Cancel", "إلغاء")) } },
        )
    }

    declining?.let { m ->
        var reason by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { declining = null },
            title = { Text(t("Why can't you take it?", "ليه مش هتقدر تستلم؟")) },
            text = { FormField(reason, { reason = it }, t("Reason (optional)", "السبب (اختياري)")) },
            confirmButton = {
                TextButton(onClick = {
                    declining = null
                    actions.run(onSuccess = vm::load) { container.office.maintenanceDecline(m.id, reason) }
                }) { Text(t("Decline", "اعتذار")) }
            },
            dismissButton = { TextButton(onClick = { declining = null }) { Text(t("Cancel", "إلغاء")) } },
        )
    }

    completing?.let { m ->
        var photo by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { completing = null },
            title = { Text(t("Finished work", "تم الشغل")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(t("Take a photo of the work after it was done.", "صوّر الشغل بعد ما خلص."), style = MaterialTheme.typography.bodyMedium)
                    CameraPhotoField(
                        photoUrl = photo, onPhoto = { photo = it },
                        label = t("After photo", "صورة بعد الشغل"),
                        upload = { bytes -> container.office.uploadPhoto(bytes) },
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = photo.isNotBlank(), onClick = {
                    completing = null
                    actions.run(onSuccess = vm::load) { container.office.maintenanceComplete(m.id, photo) }
                }) { Text(t("Done", "تم")) }
            },
            dismissButton = { TextButton(onClick = { completing = null }) { Text(t("Cancel", "إلغاء")) } },
        )
    }
}

/** The coordinator's step: a registered vendor from the list, and the day the vendor comes. */
@Composable
private fun AssignDialog(container: AppContainer, request: MaintenanceRequestDto, onDismiss: () -> Unit, onAssigned: () -> Unit) {
    val actions = rememberActions()
    val vendorsVm = rememberLoader("maintenance-vendors") { container.catalog.vendors() }
    var vendorId by rememberSaveable { mutableStateOf(request.vendorId.orEmpty()) }
    // Empty unless a visit was already booked. A date that arrives pre-filled is a date nobody chose, and the button
    // next to it was ready to book it.
    var visitAt by rememberSaveable { mutableStateOf(request.scheduledAt.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Who does the work", "مين هيعمل الشغل")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (request.status == "DECLINED") {
                    Text(
                        t("The previous vendor declined. The visit date is kept unless you change it.", "المورد اللي قبل اعتذر. تاريخ الزيارة زي ما هو إلا لو غيّرته."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                StateContent(vendorsVm) { all: List<VendorDto> ->
                    // only the repair workshops: a restaurant is not who fixes the air conditioning
                    val vendors = all.filter { it.type == "MAINTENANCE" }
                    Text(t("Registered workshops", "الورش المسجلة"), style = MaterialTheme.typography.labelLarge)
                    if (vendors.isEmpty()) Text(t("No workshop is registered yet.", "مفيش ورشة مسجلة لسه."), style = MaterialTheme.typography.bodySmall)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        vendors.forEach { v ->
                            FilterChip(selected = vendorId == v.id, onClick = { vendorId = v.id }, label = { Text(v.displayName()) })
                        }
                    }
                }
                DateTimeField(visitAt, { visitAt = it }, t("Visit date and time", "تاريخ ووقت الزيارة"))
                if (visitAt.isBlank()) {
                    Text(
                        t("Pick the day and time the workshop comes.", "اختار اليوم والوقت اللي الورشة هتيجي فيه."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = vendorId.isNotBlank() && visitAt.isNotBlank(), onClick = {
                onAssigned()
                actions.run { container.office.maintenanceAssign(request.id, vendorId, visitAt) }
            }) { Text(t("Assign", "تعيين")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "إلغاء")) } },
    )
}

@Composable
private fun CreateDialog(container: AppContainer, onDismiss: () -> Unit, onCreated: () -> Unit) {
    val actions = rememberActions()
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf("") }
    var urgency by rememberSaveable { mutableStateOf("NORMAL") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("New maintenance request", "طلب صيانة جديد")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FormField(title, { title = it }, t("What is broken", "إيه اللي باظ"))
                FormField(description, { description = it }, t("Details (optional)", "تفاصيل (اختياري)"))
                Text(t("How urgent is it?", "مستعجل قد إيه؟"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("LOW" to (t("Not urgent", "مش مستعجل")), "NORMAL" to (t("Normal", "عادي")), "URGENT" to (t("Urgent", "مستعجل")))
                        .forEach { (value, label) ->
                            FilterChip(selected = urgency == value, onClick = { urgency = value }, label = { Text(label) })
                        }
                }
                CameraPhotoField(
                    photoUrl = photo, onPhoto = { photo = it },
                    label = t("A photo of the problem", "صورة للمشكلة"),
                    upload = { bytes -> container.office.uploadPhoto(bytes) },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                onCreated()
                actions.run {
                    container.office.createMaintenance(
                        MaintenanceCreateRequest(title.trim(), description.ifBlank { null }, photo.ifBlank { null }, null, null, urgency)
                    )
                }
            }) { Text(t("Create", "إنشاء")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "إلغاء")) } },
    )
}

private fun statusLabel(status: String): String = when (status) {
    "REQUESTED" -> tx("Waiting for approval", "مستني الموافقة")
    "APPROVED" -> tx("Approved, no vendor yet", "اتوافق عليه، مفيش مورد")
    "ASSIGNED" -> tx("Vendor assigned", "المورد متعين")
    "DECLINED" -> tx("Vendor declined", "المورد اعتذر")
    "QUOTED" -> tx("Offers in, choose one", "العروض وصلت، اختار واحد")
    "SELECTED" -> tx("Offer chosen, needs approval", "اتختار عرض، محتاج موافقة")
    "PRICE_APPROVED" -> tx("Price approved", "السعر اتوافق عليه")
    "DONE" -> tx("Work done, needs confirming", "الشغل خلص، محتاج تأكيد")
    "CONFIRMED" -> tx("Confirmed, needs payment", "متأكد، محتاج دفع")
    "PAID" -> tx("Vendor paid", "المورد اتدفع")
    "REJECTED" -> tx("Rejected", "مرفوض")
    else -> tx("Cancelled", "ملغي")
}

private fun offerLabel(status: String): String = when (status) {
    "OFFERED" -> tx("Sent a price", "بعت سعر")
    "SELECTED" -> tx("Chosen", "مختار")
    "NOT_CHOSEN" -> tx("Not chosen", "مش مختار")
    else -> tx("Invited, no price yet", "اتعزم ولسه مابلغش سعر")
}

private fun urgencyLabel(urgency: String): String = when (urgency) {
    "URGENT" -> tx("Urgent", "مستعجل")
    "LOW" -> tx("Not urgent", "مش مستعجل")
    else -> tx("Normal", "عادي")
}
