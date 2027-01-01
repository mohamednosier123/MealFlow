package com.app.mealflow.feature.gifts

import com.app.mealflow.core.ui.numberText
import com.app.mealflow.core.ui.formatDay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.GiftCampaignDto
import com.app.mealflow.core.network.GiftRecipientDto
import com.app.mealflow.core.network.GiftSupplierDto
import com.app.mealflow.core.network.Session
import com.app.mealflow.core.ui.money
import com.app.mealflow.feature.office.t
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Gifts and occasions. The administrator raises a campaign and approves one supplier's quote; the office boy brings that quote,
 * marks the goods received and records who got what; everyone else sees the gift they are entitled to. Nothing on this screen
 * tells the company how the platform makes its money: it shows the price the company pays.
 */
@Composable
fun GiftsScreen(container: AppContainer, session: Session, onBack: () -> Unit, onNew: () -> Unit, onHandouts: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val staff = session.isCompanyAdmin || session.isPlatformAdmin || session.isOfficeProvider
    // The campaigns are the company's own paperwork: a vendor or a plain employee was offered a tab that never loaded
    // (their campaigns list was never asked for, so it sat on "loading" for ever). They only get their own gifts.
    val canSeeCampaigns = staff || "SERVICE_COORDINATOR" in session.roles
    var campaigns by remember { mutableStateOf<List<GiftCampaignDto>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var quoting by remember { mutableStateOf<GiftCampaignDto?>(null) }
    // One door, two tabs: what I was given, and the campaigns the company runs. The old build made them two doors
    // and a person had to guess which one held his own gift.
    var tab by rememberSaveable { mutableStateOf(if (canSeeCampaigns) 1 else 0) }

    LaunchedEffect(reload) {
        error = null
        runCatching { if (canSeeCampaigns) container.gifts.campaigns() else emptyList<GiftCampaignDto>() }
            .onSuccess { campaigns = it }
            .onFailure { error = it.friendly(); campaigns = emptyList() }
    }

    fun act(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            runCatching { block() }.onFailure { error = it.friendly() }
            busy = false
            reload += 1
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(t("Back", "رجوع")) }
            Text(t("Gifts and occasions", "الهدايا والمناسبات"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp))
        }
        if (canSeeCampaigns) Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(t("My gifts", "هداياي"), t("Campaigns", "الحملات")).forEachIndexed { index, label ->
                if (index == tab) Button(onClick = { tab = index }, modifier = Modifier.weight(1f)) { Text(label) }
                else OutlinedButton(onClick = { tab = index }, modifier = Modifier.weight(1f)) { Text(label) }
            }
        }
        // The list owns the rest of the screen: a lazy list inside a card would be measured with no height at all.
        if (tab == 0) com.app.mealflow.feature.gifts.MyGiftsContent(container, Modifier.weight(1f).fillMaxWidth())
        if (tab == 1 && (session.isCompanyAdmin || session.isPlatformAdmin)) {
            Button(onClick = onNew, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(t("Raise a campaign", "اعمل حملة هدايا"))
            }
        }
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 4.dp))
        }
        if (tab != 1) return@Column
        val list = campaigns
        if (list == null) {
            Text(t("Loading…", "جاري التحميل…"), modifier = Modifier.padding(16.dp))
        } else if (list.isEmpty()) {
            Text(
                t("No campaigns yet. A campaign is one occasion: the item, the delivery date and who receives it.",
                    "مفيش حملات لسه. الحملة مناسبة واحدة: الصنف وميعاد التسليم ومين هيستلم."),
                modifier = Modifier.padding(16.dp),
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                items(list, key = { it.id }) { campaign ->
                    CampaignCard(
                        campaign = campaign,
                        staff = staff,
                        admin = session.isCompanyAdmin || session.isPlatformAdmin,
                        provider = session.isOfficeProvider,
                        busy = busy,
                        coordinator = "SERVICE_COORDINATOR" in session.roles,
                        vendorManager = session.isVendorManager,
                        onQuote = { quoting = campaign },
                        onSelect = { quoteId -> act { container.gifts.select(campaign.id, quoteId) } },
                        onApprove = { quoteId -> act { container.gifts.approve(campaign.id, quoteId) } },
                        onDecline = { quoteId -> act { container.gifts.decline(campaign.id, quoteId, null) } },
                        onReceive = { act { container.gifts.receive(campaign.id) } },
                        onCancel = { act { container.gifts.cancel(campaign.id, null) } },
                        onHandouts = { onHandouts(campaign.id) },
                    )
                }
            }
        }
    }

    quoting?.let { campaign ->
        QuoteDialog(
            campaign = campaign,
            loadSuppliers = { container.gifts.suppliers() },
            onDismiss = { quoting = null },
            onSend = { supplierId, price, promised, note ->
                quoting = null
                act { container.gifts.quote(campaign.id, supplierId, price, promised, note) }
            },
        )
    }
}

@Composable
private fun CampaignCard(
    campaign: GiftCampaignDto,
    staff: Boolean,
    admin: Boolean,
    provider: Boolean,
    busy: Boolean,
    coordinator: Boolean,
    vendorManager: Boolean,
    onQuote: () -> Unit,
    onSelect: (String) -> Unit,
    onApprove: (String) -> Unit,
    onDecline: (String) -> Unit,
    onReceive: () -> Unit,
    onCancel: () -> Unit,
    onHandouts: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(campaign.itemName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(statusLabel(campaign.status), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text(com.app.mealflow.core.ui.bidi(occasionLabel(campaign.occasion, campaign.occasionLabel)), style = MaterialTheme.typography.bodyMedium)
            Text(
                // Every number on this line goes through the formatter, and the date is said the way the app says dates.
                t("${numberText(campaign.totalQuantity.toString())} gifts · ${numberText(campaign.recipientCount.toString())} people · deliver ${giftDay(campaign.deliveryDate)}",
                    "${numberText(campaign.totalQuantity.toString())} هدية · ${numberText(campaign.recipientCount.toString())} شخص · التسليم ${giftDay(campaign.deliveryDate)}"),
                style = MaterialTheme.typography.bodySmall,
            )
            campaign.supplierName?.let { Text(t("Supplier: $it", "المورد: $it"), style = MaterialTheme.typography.bodySmall) }
            campaign.approvedTotal?.let {
                Text(t("Company pays ${money(it.toString())} EGP", "الشركة تدفع ${money(it.toString())} جنيه"), style = MaterialTheme.typography.bodyMedium)
            }
            if (campaign.status == "RECEIVED" || campaign.status == "COMPLETED") {
                Text(
                    t("Handed out ${numberText(campaign.handedOut.toString())} of ${numberText(campaign.recipientCount.toString())}",
                        "اتسلم ${numberText(campaign.handedOut.toString())} من ${numberText(campaign.recipientCount.toString())}"),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val open = campaign.openQuote
                if (vendorManager && (campaign.status == "DRAFT" || campaign.status == "QUOTED")) {
                    OutlinedButton(onClick = onQuote, enabled = !busy) { Text(t("Send my price", "ابعت سعري")) }
                }
                if (admin && campaign.status == "QUOTED" && campaign.quotes.any { it.status == "SELECTED" }) {
                    val chosen = campaign.quotes.first { it.status == "SELECTED" }
                    Button(onClick = { onApprove(chosen.id) }, enabled = !busy) { Text(t("Approve the chosen price", "موافقة على السعر المختار")) }
                    OutlinedButton(onClick = { onDecline(chosen.id) }, enabled = !busy) { Text(t("Decline", "رفض")) }
                }
                if (staff && campaign.status == "APPROVED") {
                    OutlinedButton(onClick = onReceive, enabled = !busy) { Text(t("Goods arrived", "الهدايا وصلت")) }
                }
                if (provider && (campaign.status == "RECEIVED" || campaign.status == "COMPLETED")) {
                    OutlinedButton(onClick = onHandouts, enabled = !busy) { Text(t("Who got what", "مين استلم")) }
                }
                if (admin && (campaign.status == "DRAFT" || campaign.status == "QUOTED" || campaign.status == "APPROVED")) {
                    TextButton(onClick = onCancel, enabled = !busy) { Text(t("Cancel", "إلغاء")) }
                }
            }
            val offers = campaign.quotes.filter { it.status == "PROPOSED" || it.status == "SELECTED" }
            if (offers.isNotEmpty()) {
                Text(t("Supplier offers", "عروض الموردين"), style = MaterialTheme.typography.labelLarge)
                offers.forEach { q ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(q.supplierName ?: t("Supplier", "مورد"), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                t("${money(q.total.toString())} EGP, delivery ${giftDay(q.promisedDate)}",
                                    "${money(q.total.toString())} جنيه، التسليم ${giftDay(q.promisedDate)}"),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (q.status == "SELECTED") {
                            Text(t("Chosen", "مختار"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        } else if (coordinator && campaign.status == "QUOTED") {
                            TextButton(onClick = { onSelect(q.id) }, enabled = !busy) { Text(t("Choose", "اختار")) }
                        }
                    }
                }
            }
        }
    }
}

/** The office boy brings the supplier's price. The server works out the total, so only the unit price is asked for. */
@Composable
private fun QuoteDialog(
    campaign: GiftCampaignDto,
    loadSuppliers: suspend () -> List<GiftSupplierDto>,
    onDismiss: () -> Unit,
    onSend: (String, Double, String, String?) -> Unit,
) {
    var suppliers by remember { mutableStateOf<List<GiftSupplierDto>?>(null) }
    var supplierId by remember { mutableStateOf<String?>(null) }
    var price by remember { mutableStateOf("") }
    var promised by remember { mutableStateOf(campaign.deliveryDate) }
    var note by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    val chooseSupplier = t("Choose the supplier", "اختار المورد")
    val enterPrice = t("Enter the price of one gift", "اكتب سعر الهدية الواحدة")
    val badDate = t("The delivery date must look like 2027-03-20", "الميعاد يكون بالشكل 2027-03-20")
    LaunchedEffect(Unit) {
        runCatching { loadSuppliers() }.onSuccess {
            suppliers = it
            supplierId = it.firstOrNull()?.id
        }.onFailure { problem = it.friendly() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Supplier quote", "عرض سعر المورد")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    t("${numberText(campaign.totalQuantity.toString())} gifts for ${numberText(campaign.recipientCount.toString())} people",
                        "${numberText(campaign.totalQuantity.toString())} هدية لـ ${numberText(campaign.recipientCount.toString())} شخص"),
                    style = MaterialTheme.typography.bodySmall,
                )
                val list = suppliers
                if (list != null && list.isEmpty()) {
                    Text(
                        t("No gift supplier yet. A company administrator adds one as a gift shop first.",
                            "مفيش مورد هدايا لسه. الأدمن يضيفه كمحل هدايا الأول."),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                list?.forEach { supplier ->
                    FilterChip(
                        selected = supplierId == supplier.id,
                        onClick = { supplierId = supplier.id },
                        label = { Text(supplier.name) },
                    )
                }
                com.app.mealflow.core.ui.NumberField(price, { price = it }, t("Price each (EGP)", "سعر الواحدة (جنيه)"))
                OutlinedTextField(
                    value = promised,
                    onValueChange = { promised = it },
                    label = { Text(t("Supplier delivers on (YYYY-MM-DD)", "المورد يسلّم يوم (سنة-شهر-يوم)")) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(t("Note (optional)", "ملاحظة (اختياري)")) },
                    singleLine = true,
                )
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val id = supplierId
                val unit = price.toDoubleOrNull()
                if (id == null) {
                    problem = chooseSupplier
                } else if (unit == null || unit <= 0) {
                    problem = enterPrice
                } else if (runCatching { LocalDate.parse(promised) }.isFailure) {
                    problem = badDate
                } else {
                    onSend(id, unit, promised, note)
                }
            }) { Text(t("Send for approval", "ابعت للموافقة")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "إلغاء")) } },
    )
}

/** Who received their gift. One row per person; the last hand-over completes the campaign. */
@Composable
fun GiftHandoutsScreen(container: AppContainer, campaignId: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var campaign by remember { mutableStateOf<GiftCampaignDto?>(null) }
    var recipients by remember { mutableStateOf<List<GiftRecipientDto>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        runCatching { container.gifts.campaign(campaignId) to container.gifts.recipients(campaignId) }
            .onSuccess { (c, r) -> campaign = c; recipients = r }
            .onFailure { error = it.friendly() }
    }

    fun act(block: suspend () -> Unit) {
        scope.launch {
            runCatching { block() }.onFailure { error = it.friendly() }
            reload += 1
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(t("Back", "رجوع")) }
            Text(t("Who got what", "مين استلم"), style = MaterialTheme.typography.titleLarge)
        }
        campaign?.let {
            Text(it.itemName, style = MaterialTheme.typography.titleMedium)
            Text(
                t("Handed out ${it.handedOut} of ${it.recipientCount}", "اتسلم ${it.handedOut} من ${it.recipientCount}"),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val list = recipients
        if (list == null) {
            Text(t("Loading…", "جاري التحميل…"), modifier = Modifier.padding(16.dp))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                items(list, key = { it.employeeId }) { person ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.padding(end = 8.dp)) {
                            Text(person.employeeName, style = MaterialTheme.typography.bodyLarge)
                            person.department?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                        if (person.handedOut) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(t("Received", "استلم"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                TextButton(onClick = { act { container.gifts.undoHandOut(campaignId, person.employeeId) } }) {
                                    Text(t("Undo", "تراجع"))
                                }
                            }
                        } else {
                            Button(onClick = { act { container.gifts.handOut(campaignId, person.employeeId, person.quantity, null) } }) {
                                Text(t("Handed to them", "اتسلمت له"))
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

/** The administrator raises one campaign. */
@Composable
fun GiftNewScreen(container: AppContainer, onBack: () -> Unit, onCreated: () -> Unit) {
    val scope = rememberCoroutineScope()
    var occasion by remember { mutableStateOf("RAMADAN") }
    var label by remember { mutableStateOf("") }
    var itemName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var perRecipient by remember { mutableStateOf("1") }
    var deliveryDate by remember { mutableStateOf(LocalDate.now().plusDays(21).toString()) }
    var leadDays by remember { mutableStateOf("7") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val badDate = t("The delivery date must look like 2027-03-20", "الميعاد يكون بالشكل 2027-03-20")

    val occasions = listOf("RAMADAN" to (t("Ramadan", "رمضان")), "EID" to (t("Eid", "العيد")),
        "SHAM_EL_NESSIM" to (t("Sham El-Nessim", "شم النسيم")), "BIRTHDAY" to (t("Birthday", "عيد ميلاد")),
        "OTHER" to (t("Other", "مناسبة تانية")))

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(t("Back", "رجوع")) }
            Text(t("New campaign", "حملة جديدة"), style = MaterialTheme.typography.titleLarge)
        }
        Text(t("The occasion", "المناسبة"), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            occasions.forEach { (key, text) ->
                FilterChip(selected = occasion == key, onClick = { occasion = key }, label = { Text(text) })
            }
        }
        if (occasion == "OTHER") {
            OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text(t("Name the occasion", "اسم المناسبة")) }, singleLine = true)
        }
        OutlinedTextField(value = itemName, onValueChange = { itemName = it }, label = { Text(t("The gift", "الهدية")) }, singleLine = true)
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(t("Description (optional)", "وصف (اختياري)")) })
        com.app.mealflow.core.ui.NumberField(perRecipient, { perRecipient = it }, t("How many each person gets", "كل شخص ياخد كام"), decimals = false)
        // A date field, not a free text box: the day is picked and printed the way every other date on the app is printed.
        com.app.mealflow.core.ui.DateField(deliveryDate, { deliveryDate = it }, t("Delivery date", "ميعاد التسليم"))
        com.app.mealflow.core.ui.NumberField(leadDays, { leadDays = it }, t("Remind me this many days before", "فكرني قبل الميعاد بكام يوم"), decimals = false)
        Text(
            t("The whole company receives it. The office boy brings a supplier's price next, and you approve it.",
                "كل الشركة هتستلم. الأوفيس بوي هيجيب عرض سعر من المورد وانت توافق عليه."),
            style = MaterialTheme.typography.bodySmall,
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            enabled = !busy && itemName.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val parsed = runCatching { LocalDate.parse(deliveryDate) }.isSuccess
                if (!parsed) {
                    error = badDate
                } else {
                busy = true
                error = null
                scope.launch {
                    runCatching {
                        container.gifts.create(
                            occasion = occasion,
                            occasionLabel = if (occasion == "OTHER") label else null,
                            itemName = itemName,
                            itemDescription = description,
                            quantityPerRecipient = perRecipient.toIntOrNull() ?: 1,
                            deliveryDate = deliveryDate,
                            recipientScope = "ALL",
                            departmentId = null,
                            reminderLeadDays = leadDays.toIntOrNull(),
                        )
                    }.onSuccess { onCreated() }.onFailure { error = it.friendly() }
                    busy = false
                }
                }
            },
        ) { Text(t("Raise the campaign", "اعمل الحملة")) }
    }
}

@Composable
private fun occasionLabel(occasion: String, label: String?): String = when (occasion) {
    "RAMADAN" -> t("Ramadan", "رمضان")
    "EID" -> t("Eid", "العيد")
    "SHAM_EL_NESSIM" -> t("Sham El-Nessim", "شم النسيم")
    "BIRTHDAY" -> t("Birthday", "عيد ميلاد")
    else -> label ?: t("Occasion", "مناسبة")
}

@Composable
private fun statusLabel(status: String): String = when (status) {
    "DRAFT" -> t("Waiting for a quote", "مستنية عرض سعر")
    "QUOTED" -> t("Quote to approve", "عرض سعر للموافقة")
    "APPROVED" -> t("Approved", "تمت الموافقة")
    "RECEIVED" -> t("Goods arrived", "الهدايا وصلت")
    "COMPLETED" -> t("Everyone received", "الكل استلم")
    "CANCELLED" -> t("Cancelled", "ملغاة")
    else -> com.app.mealflow.core.ui.unknownCodeLabel(status)
}

/** The message the server sent, without the HTTP noise. The server writes these in English with a code in front. */
internal fun Throwable.friendly(): String {
    // A refusal is not a message to read out: "HTTP 403 Forbidden" on an Arabic screen tells the person nothing.
    // The status is turned into the sentence that goes with it, the same way every other screen does it.
    if (this is retrofit2.HttpException) {
        return when (code()) {
            401 -> "الجلسة انتهت. سجّل الدخول تاني."
            403 -> "مالكش صلاحية للإجراء ده."
            404 -> "الحاجة دي مش موجودة."
            in 500..599 -> "السيرفر مش بيرد دلوقتي. جرّب تاني بعد شوية."
            else -> "الإجراء ما تمّش. جرّب تاني."
        }
    }
    // a failure has to say what failed: the server's own words when it answered, otherwise the kind of failure
    val raw = message?.takeIf { it.isNotBlank() }
    if (raw == null) {
        return when (this) {
            is java.net.UnknownHostException, is java.net.ConnectException ->
                "مش قادر أوصل للسيرفر. اتأكد من الإنترنت ومن عنوان السيرفر في شاشة الدخول."
            is java.net.SocketTimeoutException -> "السيرفر مش بيرد. جرّب تاني بعد لحظة."
            is java.io.IOException -> "انقطعت الاتصال بالسيرفر. جرّب تاني."
            else -> this::class.java.simpleName + " (بدون تفاصيل)"
        }
    }
    val marker = raw.indexOf(": ")
    val cleaned = if (marker in 1..80) raw.substring(marker + 2) else raw
    return if (cleaned.length > 200) cleaned.take(200) else cleaned
}

/** A campaign date as the app says dates: ١ فبراير ٢٠٢٧, not 2027-02-01. */
private fun giftDay(iso: String): String = try {
    com.app.mealflow.core.ui.formatDay(java.time.LocalDate.parse(iso.take(10)))
} catch (e: Exception) {
    iso.take(10)
}
