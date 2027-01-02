package com.app.mealflow.feature.admin

import com.app.mealflow.core.ui.tx
import com.app.mealflow.core.ui.money
import com.app.mealflow.core.ui.latin
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.*
import com.app.mealflow.core.ui.*
import kotlinx.coroutines.launch
import java.util.UUID
import com.app.mealflow.core.data.ExportFormat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.app.mealflow.R
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.NumberField

@Composable
fun AdminBuffetsScreen(container: AppContainer, onBack: () -> Unit, onOpenSession: (String) -> Unit = {}) {
    val vm = rememberLoader("buffets") { container.buffets.list() }
    var selected by remember { mutableStateOf<BuffetSessionDto?>(null) }
    var create by remember { mutableStateOf(false) }
    val vendorsVm = rememberLoader("buffet-vendors") { container.catalog.vendors() }
    val vendors by vendorsVm.state.collectAsStateWithLifecycle()
    val actions = rememberActions()
    val toast = toastOf()
    ScreenScaffold(title = t("Buffet management", "إدارة البوفيهات"), onBack = onBack, actions = { TextButton(onClick={create=true}){Text(t("Create", "إضافة"))} }) { padding ->
        StateContent(vm, Modifier.padding(padding)) { buffets ->
            if (buffets.isEmpty()) EmptyView(stringResource(R.string.admin_empty_buffets))
            else LazyColumn(contentPadding=PaddingValues(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                items(buffets, key={it.id}) { item ->
                    SectionCard(Modifier.clickable { onOpenSession(item.id) }) {
                        Text(item.name, style=MaterialTheme.typography.titleMedium)
                        Text("${sessionStatusLabel(item.status)} · ${t("capacity", "السعة")} ${com.app.mealflow.core.ui.latin(item.capacity)}")
                        Text("${formatInstant(item.startsAt)} – ${formatInstant(item.endsAt)}", style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if(create) {
        val vendorList=(vendors as? UiState.Success)?.data.orEmpty()
        var vendorId by remember { mutableStateOf(vendorList.firstOrNull()?.id.orEmpty()) }
        var name by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var start by remember { mutableStateOf(com.app.mealflow.core.ui.defaultDateTime(24)) }
        var end by remember { mutableStateOf(com.app.mealflow.core.ui.defaultDateTime(27)) }
        var capacity by remember { mutableStateOf("50") }
        AlertDialog(onDismissRequest={create=false}, title={Text(t("Create buffet session", "إنشاء جلسة بوفيه"))},
            text={ Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                if(vendorList.isEmpty()) Text(t("Create a vendor first.", "اعمل مطعم الأول."))
                else vendorList.forEach { v -> Row { RadioButton(vendorId==v.id,{vendorId=v.id}); Text(v.displayName(),Modifier.padding(top=12.dp)) } }
                OutlinedTextField(name,{name=it},label={Text(t("Session name", "اسم الجلسة"))})
                OutlinedTextField(description,{description=it},label={Text(t("Description", "الوصف"))})
                com.app.mealflow.core.ui.DateTimeField(start,{start=it},"Start")
                com.app.mealflow.core.ui.DateTimeField(end,{end=it},"End")
                NumberField(capacity,{capacity=it},t("Capacity", "السعة"),decimals=false)
            }}, confirmButton={TextButton(enabled=vendorId.isNotBlank()&&name.isNotBlank()&&capacity.toIntOrNull()!=null,onClick={
                actions.run(onSuccess={create=false;vm.load();toast(tx("Buffet created", "تم إنشاء البوفيه"))}) {
                    container.buffets.create(CreateBuffetRequest(vendorId,name,description.takeIf{it.isNotBlank()},start,end,capacity.toInt()))
                }
            }){Text(t("Create", "إضافة"))}}, dismissButton={TextButton(onClick={create=false}){Text(t("Cancel", "إلغاء"))}})
    }
    selected?.let { session ->
        var itemName by remember(session.id) { mutableStateOf("") }
        var itemPrice by remember(session.id) { mutableStateOf("") }
        var quantity by remember(session.id) { mutableStateOf("20") }
        var selectedStock by rememberSaveable(session.id) { mutableStateOf("") }
        var perPerson by rememberSaveable(session.id) { mutableStateOf("1") }
        var deliveryFor by remember(session.id) { mutableStateOf(false) }
        val stockVm=rememberLoader("buffet-stock-${session.vendorId}") { container.inventory.list(session.vendorId) }
        val itemVm = rememberLoader("buffet-items-${session.id}") { container.buffets.items(session.id) }
        AlertDialog(onDismissRequest={selected=null}, title={Text(session.name)}, text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(t("Session items", "أصناف الجلسة"))
                StateContent(itemVm) { list -> list.forEach { Text("${it.name} · ${egp(it.price.toString())} · " + t("qty ", "الكمية ") + it.quantity) } }
                Text(t("Optional inventory linkage", "ربط بالمخزون (اختياري)"),style=MaterialTheme.typography.titleSmall)
                StateContent(stockVm) { stocks ->
                    Row { RadioButton(selectedStock.isBlank(),{selectedStock=""});Text(t("No stock tracking", "مفيش تتبع مخزون"),Modifier.padding(top=12.dp)) }
                    stocks.forEach { stock ->
                        Row {
                            RadioButton(selectedStock==stock.id,{selectedStock=stock.id})
                            Text("${stock.name} · ${t("available", "متاح")} ${stock.available} ${stock.unit}",Modifier.padding(top=12.dp))
                        }
                    }
                }
                if(selectedStock.isNotBlank()) NumberField(perPerson,{perPerson=it},t("Stock quantity per attendee", "كمية المخزون للفرد"))
                OutlinedTextField(itemName,{itemName=it},label={Text(t("New item name", "اسم الصنف الجديد"))})
                NumberField(itemPrice,{itemPrice=it},t("Price EGP", "السعر بالجنيه"))
                NumberField(quantity,{quantity=it},t("Quantity", "الكمية"),decimals=false)
                // Handing the meals over is its own job, so it gets its own door rather than living inside "add item".
                com.app.mealflow.core.ui.SecondaryPill(t("Hand over meals", "تسليم الوجبات"), onClick = { deliveryFor = true })
            }
        }, confirmButton={TextButton(enabled=itemName.isNotBlank()&&itemPrice.toDoubleOrNull()!=null&&quantity.toIntOrNull()!=null&&(selectedStock.isBlank()||perPerson.toDoubleOrNull()?.let{it>0}==true),onClick={
            actions.run(onSuccess={itemName="";itemVm.load();toast(tx("Item added", "تمت إضافة الصنف"))}) {
                container.buffets.addItem(session.id,CreateBuffetItemRequest(itemName,price=itemPrice.toDouble(),quantity=quantity.toInt(),
                    stockItemId=selectedStock.takeIf{it.isNotBlank()},perPersonQuantity=if(selectedStock.isNotBlank()) perPerson.toDoubleOrNull() else null))
            }
        }){Text(t("Add item", "إضافة صنف"))}}, dismissButton={TextButton(onClick={selected=null}){Text(t("Close", "إغلاق"))}})
        if (deliveryFor) {
            com.app.mealflow.feature.buffet.BuffetDeliveryDialog(session.id, session.name, container, onDismiss = { deliveryFor = false })
        }
    }
}

@Composable
fun AdminReportsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm=rememberLoader("order-report") { container.reporting.summary() }
    val departmentsVm=rememberLoader("order-report-departments") { container.reporting.byDepartment() }
    val vendorsVm=rememberLoader("order-report-vendors") { container.reporting.byVendor() }
    // A line in the report is a place, not a label: tapping it opens that department's or that vendor's own page.
    var openRow by remember { mutableStateOf<Pair<String, ReportDimensionDto>?>(null) }
    val departmentState by departmentsVm.state.collectAsStateWithLifecycle()
    val vendorState by vendorsVm.state.collectAsStateWithLifecycle()
    val open = openRow
    if (open != null) {
        ReportDimensionPage(open.first, open.second, onBack = { openRow = null })
        return
    }
    ScreenScaffold(title=stringResource(R.string.admin_reports),onBack=onBack) { padding ->
        LazyColumn(Modifier.padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item {
                StateContent(vm) { r ->
                    // One card, one sum: the order value on top and the two shares underneath it as parts of that value,
                    // so the numbers read as an addition instead of four loose figures nobody can reconcile.
                    SectionCard {
                        Text(t("Order totals", "إجمالي الطلبات"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        com.app.mealflow.core.ui.LabeledRow(
                            t("Orders", "عدد الطلبات"),
                            if (r.orders == 0L) t("None yet", "مفيش طلبات") else latin(r.orders),
                        )
                        com.app.mealflow.core.ui.LabeledRow(t("Value of the orders", "قيمة الطلبات"), egp(r.amount.toString()), emphasized = true)
                        com.app.mealflow.core.ui.LabeledRow(t("Of which the allowance", "منها البدل"), egp(r.companySubsidy.toString()))
                        com.app.mealflow.core.ui.LabeledRow(t("Of which the employee paid", "منها مساهمة الموظف"), egp(r.employeePays.toString()))
                    }
                }
            }
            item { Text(t("By department", "حسب القسم"),style=MaterialTheme.typography.titleLarge) }
            departmentRows(departmentState, onOpen = { openRow = "department" to it }, retry = departmentsVm::load)
            item { Text(t("By vendor", "حسب المطعم"),style=MaterialTheme.typography.titleLarge) }
            vendorRows(vendorState, onOpen = { openRow = "vendor" to it }, retry = vendorsVm::load)
            item {
                SectionCard {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val scope = rememberCoroutineScope()
                    val toast = toastOf()
                    var busy by remember { mutableStateOf(false) }
                    fun take(format: ExportFormat) {
                        if (busy) return
                        busy = true
                        scope.launch {
                            val outcome = runCatching { container.exports.download(format) }
                            busy = false
                            outcome.onSuccess { file ->
                                val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = format.mime
                                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(android.content.Intent.createChooser(send, format.fileName))
                            }.onFailure { toast(it.message ?: context.getString(R.string.export_failed)) }
                        }
                    }
                    Text(stringResource(R.string.reports_export_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.reports_export_hint), style = MaterialTheme.typography.bodySmall)
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { take(ExportFormat.CONSUMPTION_XLSX) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.export_consumption))
                        }
                        OutlinedButton(onClick = { take(ExportFormat.ORDERS_XLSX) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.export_orders_xlsx))
                        }
                        OutlinedButton(onClick = { take(ExportFormat.ORDERS_PDF) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.export_orders_pdf))
                        }
                        OutlinedButton(onClick = { take(ExportFormat.ORDERS_CSV) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.export_orders_csv))
                        }
                    }
                }
            }
        }
    }
}

/** One department per line, and the line is the way into that department's page. */
private fun androidx.compose.foundation.lazy.LazyListScope.departmentRows(
    state: UiState<List<ReportDimensionDto>>,
    onOpen: (ReportDimensionDto) -> Unit,
    retry: () -> Unit,
) {
    reportRows(state, empty = R.string.admin_empty_departments, onOpen = onOpen, retry = retry)
}

private fun androidx.compose.foundation.lazy.LazyListScope.vendorRows(
    state: UiState<List<ReportDimensionDto>>,
    onOpen: (ReportDimensionDto) -> Unit,
    retry: () -> Unit,
) {
    reportRows(state, empty = R.string.admin_empty_vendors, onOpen = onOpen, retry = retry)
}

/**
 * The report's sections are lists, not a pile of cards inside one cell: each line is its own row, and a row opens the
 * page behind it. Reading a report means scanning lines, and tapping the one that looks wrong.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.reportRows(
    state: UiState<List<ReportDimensionDto>>,
    empty: Int,
    onOpen: (ReportDimensionDto) -> Unit,
    retry: () -> Unit = {},
) {
    when (val s = state) {
        is UiState.Loading -> item { SkeletonList(3) }
        is UiState.Error -> item { ErrorView(s.error.userMessage(androidx.compose.ui.platform.LocalContext.current), onRetry = retry) }
        is UiState.Success -> {
            val rows = s.data
            if (rows.isEmpty()) item { EmptyView(stringResource(empty)) }
            else items(rows) { row ->
                SectionCard(Modifier.clickable { onOpen(row) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(row.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(money(row.amount) + " " + stringResource(R.string.currency_egp), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(stringResource(R.string.report_orders, latin(row.orders.toLong())) + " · " + t("tap for details", "اضغط للتفاصيل"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/**
 * The page behind one line of the report: the same figures the line showed, plus the share split and what an average
 * order is worth here. Nothing is invented: every number comes from the row the report already returned.
 */
@Composable
private fun ReportDimensionPage(kind: String, row: ReportDimensionDto, onBack: () -> Unit) {
    val isDepartment = kind == "department"
    ScreenScaffold(title = if (isDepartment) t("Department", "قسم") else t("Vendor", "مطعم"), onBack = onBack) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard {
                Text(row.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    if (isDepartment) t("What this department ordered in the period of the report.", "اللي طلبه القسم ده في فترة التقرير.")
                    else t("What was ordered from this vendor in the period of the report.", "اللي اتطلب من المطعم ده في فترة التقرير."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SectionCard {
                Text(t("The figures", "الأرقام"), style = MaterialTheme.typography.titleSmall)
                com.app.mealflow.core.ui.LabeledRow(t("Orders", "عدد الطلبات"), latin(row.orders.toLong()))
                com.app.mealflow.core.ui.LabeledRow(t("Value of the orders", "قيمة الطلبات"), money(row.amount) + " " + stringResource(R.string.currency_egp), emphasized = true)
                com.app.mealflow.core.ui.LabeledRow(t("Of which the allowance", "منها البدل"), money(row.companySubsidy) + " " + stringResource(R.string.currency_egp))
                com.app.mealflow.core.ui.LabeledRow(t("Of which the employee paid", "منها مساهمة الموظف"), money(row.employeePays) + " " + stringResource(R.string.currency_egp))
                val average = runCatching { money(row.amount.toBigDecimal().divide(row.orders.toBigDecimal(), 2, java.math.RoundingMode.HALF_UP).toPlainString()) }.getOrNull()
                if (row.orders > 0 && average != null) {
                    com.app.mealflow.core.ui.LabeledRow(t("Average order", "متوسط الطلب"), average + " " + stringResource(R.string.currency_egp))
                }
            }
        }
    }
}

/**
 * A team poll: the choices while it is open, then the count and the share each choice got. The vote names the choice
 * by its id, so a renamed choice still lands on the right line, and a closed poll never shows a button that cannot work.
 */
@Composable
private fun PollCard(poll: TeamPollDto, showVoters: Boolean, onVote: (String) -> Unit, onClose: (() -> Unit)? = null) {
    val open = poll.status.equals("OPEN", ignoreCase = true)
    val mine = poll.myVoteOptionId
    val showResults = !open || mine != null
    SectionCard {
        Text(poll.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            pollStatusLabel(poll.status) + " · " + tx("closes ", "يقفل ") + com.app.mealflow.core.ui.formatInstant(poll.closesAt),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Closing is offered to the administrator and the coordinator only, and only while the poll is open.
        if (open && onClose != null) {
            OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(t("Close the poll", "اقفل الاستفتاء"))
            }
        }
        if (open && mine == null) {
            Text(t("Pick one", "اختار واحد"), style = MaterialTheme.typography.labelLarge)
            poll.options.forEach { option ->
                OutlinedButton(onClick = { onVote(option.id) }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text(option.text)
                }
            }
        }
        if (showResults) {
            Divider(Modifier.padding(vertical = 6.dp))
            if (mine != null) {
                val myText = poll.options.firstOrNull { it.id == mine }?.text
                    ?: poll.results.firstOrNull { it.optionId == mine }?.text.orEmpty()
                Text(
                    t("Your vote is recorded: ", "صوتك اتسجل: ") + myText,
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                )
            }
            if (!open) {
                Text(tx("Closed", "مقفول"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
            }
            Text(
                t("Total votes: ", "إجمالي الأصوات: ") + com.app.mealflow.core.ui.latin(poll.totalVotes),
                style = MaterialTheme.typography.bodySmall,
            )
            val rows = if (poll.results.isNotEmpty()) poll.results
            else poll.options.map { TeamPollResultDto(optionId = it.id, text = it.text) }
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        com.app.mealflow.core.ui.latin(row.votes) + " · " + percentText(row.percent),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { (row.percent / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(50)),
                )
                // Only the company administrator sees who voted for what: the rest see the count, which is the point.
                if (showVoters && row.voters.isNotEmpty()) {
                    Text(
                        row.voters.joinToString("، ") { it.name + " · " + com.app.mealflow.core.ui.formatInstant(it.at) },
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** A share of the poll, written the way the screen writes numbers: ٣٣٫٣٪. */
@Composable
private fun percentText(percent: Double): String =
    com.app.mealflow.core.ui.numberText(String.format(java.util.Locale.US, "%.1f", percent)) + t("%", "٪")

@Composable
fun TeamAutomationScreen(container: AppContainer, onBack: () -> Unit, session: com.app.mealflow.core.network.Session) {
    val pollsVm=rememberLoader("team-polls") { container.reporting.polls() }
    val recurringVm=rememberLoader("recurring-orders") { container.reporting.recurring() }
    val vendorsVm=rememberLoader("automation-vendors") { container.catalog.vendors() }
    val vendors by vendorsVm.state.collectAsStateWithLifecycle()
    val actions=rememberActions()
    val toast=toastOf()
    var createPoll by remember { mutableStateOf(false) }
    var createRecurring by remember { mutableStateOf(false) }
    ScreenScaffold(title=t("Team polls", "تصويتات الفريق"),onBack=onBack,actions={
        // Creating a poll and scheduling a repeating order are the administrator's two jobs here. An employee who
        // presses them gets a refusal from the server, so they are not offered at all.
        if (session.canManage) {
            TextButton(onClick={createPoll=true}){Text(t("New poll", "تصويت جديد"))}
            TextButton(onClick={createRecurring=true}){Text(t("Schedule", "جدولة"))}
        }
    }) { padding ->
        Column(Modifier.padding(padding)) {
            Text(t("Team food polls", "تصويتات الأكل"),style=MaterialTheme.typography.titleLarge,modifier=Modifier.padding(16.dp))
            // The tab has to say what it is for in one line, otherwise the person has to guess why they are here.
            Text(t("Agree with your team on what to order, or set an order to repeat on its own.",
                   "اتفق مع فريقك على طلب النهاردة، أو خلّي طلبك يتكرر لوحده."),
                style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant,
                modifier=Modifier.padding(horizontal=16.dp).padding(bottom=8.dp))
            StateContent(pollsVm) { polls ->
                if(polls.isEmpty()) EmptyView(stringResource(R.string.admin_empty_polls))
                else LazyColumn(contentPadding=PaddingValues(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    items(polls,key={it.id}) { poll ->
                        PollCard(
                            poll,
                            showVoters = session.canManage,
                            onVote = { optionId ->
                                actions.run(onSuccess = { toast(tx("Vote saved", "تم حفظ التصويت")); pollsVm.load() }) {
                                    container.reporting.vote(poll.id, optionId)
                                }
                            },
                            onClose = if (session.canManage) {
                                {
                                    actions.run(onSuccess = { toast(tx("Poll closed", "تم قفل التصويت")); pollsVm.load() }) {
                                        container.reporting.closePoll(poll.id)
                                    }
                                }
                            } else null,
                        )
                    }
                }
            }
            Text(t("Recurring orders", "الطلبات المتكررة"),style=MaterialTheme.typography.titleLarge,modifier=Modifier.padding(16.dp))
            StateContent(recurringVm) { schedules ->
                if(schedules.isEmpty()) EmptyView(stringResource(R.string.admin_empty_recurring))
                else LazyColumn(contentPadding=PaddingValues(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    items(schedules,key={it.id}) { schedule ->
                        SectionCard {
                            Text("${scheduleKindLabel(schedule.scheduleKind)} · ${schedule.localTime.take(5)}",style=MaterialTheme.typography.titleMedium)
                            Text(tx("Next run: ", "التشغيل الجاي: ") + (schedule.nextRunAt?.let { com.app.mealflow.core.ui.formatInstant(it) } ?: tx("Not scheduled", "غير مجدول")),style=MaterialTheme.typography.bodySmall)
                            Text(tx("Status: ", "الحالة: ") + (if (schedule.active) tx("Active", "شغال") else tx("Paused", "موقوف")))
                            if(schedule.active) TextButton(onClick={
                                actions.run(onSuccess={recurringVm.load();toast(tx("Schedule paused", "تم إيقاف الجدول"))}) { container.reporting.deactivateRecurring(schedule.id) }
                            }){Text(t("Pause schedule", "إيقاف الجدولة"))}
                        }
                    }
                }
            }
        }
    }
    val vendorList=(vendors as? UiState.Success)?.data.orEmpty()
    if(createPoll) {
        var vendorId by remember { mutableStateOf(vendorList.firstOrNull()?.id.orEmpty()) }
        var title by remember { mutableStateOf("") }
        val options = remember { mutableStateListOf("", "") }
        var closesAt by remember { mutableStateOf(com.app.mealflow.core.ui.defaultDateTime(2)) }
        val filled = options.map { it.trim() }.filter { it.isNotBlank() }
        AlertDialog(onDismissRequest={createPoll=false},title={Text(t("Create team poll", "إنشاء تصويت"))},text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(t("Which supplier", "مين المورد"),style=MaterialTheme.typography.labelLarge)
                vendorList.forEach { v -> Row(verticalAlignment=Alignment.CenterVertically){ RadioButton(vendorId==v.id,{vendorId=v.id});Text(v.displayName()) } }
                OutlinedTextField(title,{title=it},label={Text(t("Poll title", "عنوان التصويت"))},modifier=Modifier.fillMaxWidth())
                Text(t("Options", "الاختيارات"),style=MaterialTheme.typography.labelLarge)
                options.forEachIndexed { index, value ->
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value,{options[index]=it},label={Text(t("Option", "اختيار")+" ${index+1}")},modifier=Modifier.weight(1f))
                        if (options.size>2) TextButton(onClick={options.removeAt(index)}){Text(t("Remove","حذف"))}
                    }
                }
                TextButton(onClick={options.add("")},enabled=options.size<6){Text(t("Add an option", "زوّد اختيار"))}
                com.app.mealflow.core.ui.DateTimeField(closesAt,{closesAt=it},t("Closes at", "يقفل امتى"))
            }
        },confirmButton={TextButton(enabled=vendorId.isNotBlank()&&title.isNotBlank()&&filled.size>=2,onClick={
            actions.run(onSuccess={createPoll=false;pollsVm.load();toast(tx("Poll created", "تم إنشاء الاستطلاع"))}) {
                container.reporting.createPoll(CreateTeamPollRequest(vendorId,title,filled,closesAt))
            }
        }){Text(t("Create", "إضافة"))}},dismissButton={TextButton(onClick={createPoll=false}){Text(t("Cancel", "إلغاء"))}})
    }
    if(createRecurring) {
        var vendorId by remember { mutableStateOf(vendorList.firstOrNull()?.id.orEmpty()) }
        var kind by remember { mutableStateOf("WEEKLY") }
        val days = remember { mutableStateListOf(1,2,3,4,5) }
        var time by remember { mutableStateOf("12:00") }
        var itemId by remember { mutableStateOf("") }
        var quantity by remember { mutableIntStateOf(1) }
        var menu by remember { mutableStateOf<MenuDto?>(null) }
        LaunchedEffect(vendorId) { itemId=""; menu = runCatching { container.catalog.menu(vendorId) }.getOrNull() }
        val items = menu?.categories?.flatMap { it.items }.orEmpty()
        val dayNames = listOf(1 to t("Mon","الاتنين"),2 to t("Tue","التلات"),3 to t("Wed","الأربع"),4 to t("Thu","الخميس"),5 to t("Fri","الجمعة"),6 to t("Sat","السبت"),7 to t("Sun","الحد"))
        AlertDialog(onDismissRequest={createRecurring=false},title={Text(t("Schedule a recurring order", "جدولة طلب متكرر"))},text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(t("Which supplier", "مين المورد"),style=MaterialTheme.typography.labelLarge)
                vendorList.forEach { v -> Row(verticalAlignment=Alignment.CenterVertically){ RadioButton(vendorId==v.id,{vendorId=v.id});Text(v.displayName()) } }
                Text(t("Which item", "إيه الطلب"),style=MaterialTheme.typography.labelLarge)
                if (items.isEmpty()) Text(t("Pick a supplier first, then its menu appears here.", "اختار المورد الأول، وبعدها القائمة هتظهر هنا."),style=MaterialTheme.typography.bodySmall)
                items.forEach { item ->
                    FilterChip(selected=itemId==item.id,onClick={itemId=item.id},label={Text(item.displayName())})
                }
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(t("How many", "الكمية"))
                    TextButton(onClick={if (quantity>1) quantity--}){Text("−")}
                    Text("$quantity",style=MaterialTheme.typography.titleMedium)
                    TextButton(onClick={if (quantity<20) quantity++}){Text("+")}
                }
                Row { FilterChip(selected=kind=="DAILY",onClick={kind="DAILY"},label={Text(t("Every day", "كل يوم"))});Spacer(Modifier.width(8.dp));FilterChip(selected=kind=="WEEKLY",onClick={kind="WEEKLY"},label={Text(t("Some days", "أيام محددة"))}) }
                if (kind=="WEEKLY") {
                    Column {
                        dayNames.chunked(4).forEach { row ->
                            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                row.forEach { (d,label) ->
                                    FilterChip(selected=days.contains(d),onClick={ if (days.contains(d)) days.remove(d) else days.add(d) },label={Text(label)})
                                }
                            }
                        }
                    }
                }
                com.app.mealflow.core.ui.TimeField(time,{time=it},t("At what time", "الساعة كام"))
            }
        },confirmButton={TextButton(enabled=vendorId.isNotBlank()&&itemId.isNotBlank()&&time.matches(Regex("\\d{2}:\\d{2}"))&&(kind=="DAILY"||days.isNotEmpty()),onClick={
            val payload = "{\"lines\":[{\"itemId\":\"$itemId\",\"quantity\":$quantity}]}"
            actions.run(onSuccess={createRecurring=false;recurringVm.load();toast(tx("Recurring order scheduled", "تم جدولة الطلب المتكرر"))}) {
                container.reporting.createRecurring(CreateRecurringOrderRequest(vendorId,kind,if (kind=="DAILY") (1..7).toList() else days.sorted(),time,payload))
            }
        }){Text(t("Schedule", "جدولة"))}},dismissButton={TextButton(onClick={createRecurring=false}){Text(t("Cancel", "إلغاء"))}})
    }
}


/** Nobody has taken this one yet: either no driver is named, or the server says it is still up for grabs. */
private fun AdminDeliveryDto.isWaitingForDriver(): Boolean =
    namedDriver() == null || status.trim().uppercase() in setOf("AVAILABLE", "UNASSIGNED", "PENDING")

/** The server writes a dash when nobody has taken the delivery, which is not a name and must not be printed as one. */
private fun AdminDeliveryDto.namedDriver(): String? =
    driverName?.trim()?.takeIf { it.isNotEmpty() && it != "-" && it != "—" }

/** The delivery's own state, in the reader's language, with a translated fallback for a code the app has not met. */
@Composable
private fun deliveryStatusLabel(status: String): String = when (status.trim().uppercase()) {
    "AVAILABLE" -> t("Waiting for a driver", "مستني مندوب")
    "ASSIGNED" -> t("With a driver", "مع المندوب")
    "PICKED_UP", "PICKED" -> t("Picked up", "اتاخد من المطعم")
    "IN_TRANSIT", "ON_THE_WAY" -> t("On the way", "في الطريق")
    "DELIVERED" -> t("Delivered", "اتسلّم")
    "FAILED" -> t("Failed", "فشل")
    "CANCELLED" -> t("Cancelled", "ملغي")
    else -> com.app.mealflow.core.ui.unknownCodeLabel(status)
}

@Composable
fun AdminDeliveriesScreen(container: AppContainer,onBack:()->Unit) {
    // The company's own delivery list, not the driver's: one endpoint answers "where is every order", and a delivery
    // still waiting for a driver is put first because that is the one that needs a decision.
    val deliveriesVm=rememberLoader("admin-deliveries") { container.delivery.allDeliveries() }
    val driversVm=rememberLoader("admin-delivery-drivers") { container.admin.drivers() }
    val driversState by driversVm.state.collectAsStateWithLifecycle()
    var selectedOrder by remember { mutableStateOf<AdminDeliveryDto?>(null) }
    val actions=rememberActions()
    val toast=toastOf()
    ScreenScaffold(title=t("Delivery assignment", "توزيع التوصيل"),onBack=onBack) { padding ->
        StateContent(deliveriesVm,Modifier.padding(padding)) { deliveries ->
            if(deliveries.isEmpty()) EmptyView(stringResource(R.string.admin_empty_deliveries))
            else LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                items(
                    deliveries.sortedWith(
                        compareBy({ !it.isWaitingForDriver() }, { it.vendorName }),
                    ),
                ) { delivery ->
                    SectionCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(delivery.vendorName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusChip(deliveryStatusLabel(delivery.status), MaterialTheme.colorScheme.primary)
                        }
                        Text(delivery.employeeName, style = MaterialTheme.typography.bodyMedium)
                        // Whose driver it is, or the plain fact that nobody has taken it yet.
                        Text(
                            delivery.namedDriver()?.let { t("Driver: ", "المندوب: ") + it }
                                ?: t("Waiting for a driver", "مستني مندوب"),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (delivery.isWaitingForDriver()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        delivery.estimatedAt?.let {
                            Text(t("Arrives ", "الوصول ") + com.app.mealflow.core.ui.formatInstant(it), style = MaterialTheme.typography.bodySmall)
                        }
                        delivery.lastLocationAt?.let {
                            Text(t("Last location ", "آخر موقع ") + com.app.mealflow.core.ui.formatInstant(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (delivery.isWaitingForDriver()) {
                            OutlinedButton(onClick={selectedOrder=delivery}, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) { Text(t("Assign driver", "إسناد سواق")) }
                        }
                    }
                }
            }
        }
    }
    selectedOrder?.let { delivery ->
        val drivers=(driversState as? UiState.Success)?.data.orEmpty()
        var driverUserId by remember(delivery.id) { mutableStateOf(drivers.firstOrNull()?.userId.orEmpty()) }
        AlertDialog(onDismissRequest={selectedOrder=null},title={Text(t("Assign delivery driver", "إسناد سواق التوصيل"))},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                if(drivers.isEmpty()) Text(t("No driver accounts found. Add a driver from Employees first.", "مفيش حسابات سواقين. ضيف سواق من شاشة الموظفين الأول."))
                drivers.forEach { driver ->
                    Row {
                        RadioButton(driverUserId==driver.userId,{driverUserId=driver.userId})
                        Text("${driver.fullName} · ${driver.email}",Modifier.padding(top=12.dp))
                    }
                }
            }
        },confirmButton={TextButton(enabled=driverUserId.isNotBlank(),onClick={
            actions.run(onSuccess={selectedOrder=null;deliveriesVm.load();toast(tx("Driver assigned", "تم تعيين السواق"))}) {
                container.delivery.assign(delivery.orderId,driverUserId)
            }
        }){Text(t("Assign", "إسناد"))}},dismissButton={TextButton(onClick={selectedOrder=null}){Text(t("Cancel", "إلغاء"))}})
    }
}


@Composable
fun AdminPaymentsScreen(container: AppContainer,onBack:()->Unit) {
    val vm=rememberLoader("pending-payment-settlements") { container.payments.pending() }
    val actions=rememberActions()
    val toast=toastOf()
    ScreenScaffold(title=t("Payment settlements", "تسويات المدفوعات"),onBack=onBack,actions={
        // After a confirmation the list must be re-read, so give it a door of its own too.
        TextButton(onClick={vm.load()}){Text(t("Refresh", "تحديث"))}
    }) { padding ->
        StateContent(vm,Modifier.padding(padding)) { pending ->
            if(pending.isEmpty()) EmptyView(stringResource(R.string.admin_empty_settlements))
            else LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                items(pending,key={it.id}) { payment ->
                    // Empty: the reference is the provider's, and a made-up one filed the settlement as if it had one.
                    var reference by rememberSaveable(payment.id) { mutableStateOf("") }
                    SectionCard {
                        Text(payment.employeeName,style=MaterialTheme.typography.titleMedium)
                        Text(payment.employeeEmail,style=MaterialTheme.typography.bodySmall)
                        Text(paymentMethodLabel(payment.provider) + " · " + egp(payment.amount.toString()))
                        Text(tx("An order · ", "طلب · ") + paymentStatusLabel(payment.status),style=MaterialTheme.typography.bodySmall)
                        // Money that is not waiting for a settlement says which kind it is: a refund owed because the
                        // cash was already in the office boy's hand, or an order called off before anybody took it.
                        when {
                            payment.status == "REFUND_PENDING" -> {
                                Text(t("Refund pending - the cash was collected", "مسترد معلّق (الكاش اتقبض)"),
                                    style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.error)
                                // The money goes back from here: a reason and the reference the refund was made with,
                                // because a refund nobody can reconcile is a refund nobody can defend.
                                var refundReason by rememberSaveable(payment.id) { mutableStateOf("") }
                                var refundRef by rememberSaveable(payment.id) { mutableStateOf("") }
                                OutlinedTextField(refundReason,{refundReason=it},label={Text(t("Why the money goes back", "سبب الاسترداد"))},modifier=Modifier.fillMaxWidth())
                                OutlinedTextField(refundRef,{refundRef=it},label={Text(t("Refund reference", "مرجع الاسترداد"))},modifier=Modifier.fillMaxWidth())
                                Button(enabled=refundReason.isNotBlank() && refundRef.isNotBlank(),onClick={
                                    actions.run(onSuccess={vm.load();toast(tx("Refund recorded", "تم تسجيل الاسترداد"))}) {
                                        container.payments.refund(payment.id, refundReason, refundRef)
                                    }
                                },modifier=Modifier.fillMaxWidth()){Text(t("Give the money back", "ردّ الفلوس"))}
                            }
                            payment.status == "CANCELLED" -> Text(
                                t("Cancelled before collection - nothing is owed", "ملغي قبل القبض - مفيش مبلغ مطلوب"),
                                style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant)
                            else -> {
                                OutlinedTextField(reference,{reference=it},label={Text(t("Settlement reference", "مرجع التسوية"))},modifier=Modifier.fillMaxWidth())
                                Button(enabled=reference.isNotBlank(),onClick={
                                    actions.run(onSuccess={vm.load();toast(tx("Settlement posted to employee ledger", "تم ترحيل التسوية على حساب الموظف"))}) {
                                        container.payments.confirm(payment.id,reference)
                                    }
                                },modifier=Modifier.fillMaxWidth()){Text(t("Confirm settlement", "تأكيد التسوية"))}
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun AdminAuditScreen(container: AppContainer,onBack:()->Unit) {
    var action by rememberSaveable { mutableStateOf("") }
    var resource by rememberSaveable { mutableStateOf("") }
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    var refresh by rememberSaveable { mutableStateOf(0) }
    val vm=rememberLoader("admin-audit-$refresh") { container.audit.events(1000,action.takeIf{it.isNotBlank()},resource.takeIf{it.isNotBlank()},from.takeIf{it.isNotBlank()},to.takeIf{it.isNotBlank()}) }
    ScreenScaffold(title=t("Audit log", "سجل التغييرات"),onBack=onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SectionCard(Modifier.padding(12.dp)) {
                FormField(action,{action=it},t("Action contains", "نوع الحركة فيه"))
                FormField(resource,{resource=it},t("Resource type contains", "نوع العنصر فيه"))
                FormField(from,{from=it},t("From (date and time)", "من (تاريخ ووقت)"))
                FormField(to,{to=it},t("To (date and time)", "إلى (تاريخ ووقت)"))
                Button(onClick={refresh++},modifier=Modifier.fillMaxWidth()){Text(t("Apply filters", "تطبيق الفلاتر"))}
            }
            StateContent(vm,Modifier.weight(1f)) { events ->
                if(events.isEmpty()) EmptyView(stringResource(R.string.admin_empty_audit))
                else LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    items(events,key={it.id}) { event ->
                        SectionCard {
                            Text(auditActionLabel(event.action),style=MaterialTheme.typography.titleMedium)
                            // What was touched, in words, with the record's own short reference so an administrator can tell
                            // two office orders apart: "طلب مكتب #7D907F61". The id is optional on the server, so a row
                            // without one simply carries no reference; the JSON payload stays off the card.
                            Text(
                                auditResourceLabel(event.resourceType) +
                                    (event.resourceId?.take(8)?.uppercase()?.let { " #" + it } ?: ""),
                                style=MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                t("By ", "بواسطة ") + (event.actorId?.let { t("an account", "حساب مستخدم") } ?: t("the system", "النظام")),
                                style=MaterialTheme.typography.bodySmall,
                            )
                            Text(com.app.mealflow.core.ui.formatInstant(event.createdAt),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}


/** What a settlement can pay for. Each kind is its own settlement: a meal, a box of supplies, a repair, a gift, a catered event. */
private val SETTLEMENT_KINDS = listOf("ORDERS", "SUPPLIES", "MAINTENANCE", "GIFTS", "CATERING")

/**
 * Settles a supplier for one kind of thing at a time. Every amount shown comes from the server; the app sends the
 * supplier, the period, the commission and the kind, and nothing else. A gift campaign and a catered event are billed
 * by the screens that own them, so they are read here by their kind and never created here.
 */
@Composable
fun AdminVendorSettlementsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = rememberLoader("vendor-settlements") { container.payments.vendorSettlements() }
    val vendors = rememberLoader("settlement-vendors") { container.catalog.vendors() }
    val actions = rememberActions()
    val toast = toastOf()
    var kind by rememberSaveable { mutableStateOf("ORDERS") }
    var vendorId by rememberSaveable { mutableStateOf("") }
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    // Empty, not zero: a commission nobody typed is not a commission of nothing, and a settlement at 0% pays the
    // supplier in full without anybody deciding to.
    var commission by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf<VendorSettlementPreviewDto?>(null) }
    // Two requests feed this screen; when either fails say it once, with one retry.
    val listState by vm.state.collectAsStateWithLifecycle()
    val vendorsState by vendors.state.collectAsStateWithLifecycle()
    val loadError = (vendorsState as? UiState.Error)?.error ?: (listState as? UiState.Error)?.error
    fun retryAll() { vendors.load(); vm.load() }

    fun rate(): String = (commission.toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO).divide(java.math.BigDecimal(100)).toPlainString()
    val ready = vendorId.isNotBlank() && Regex("\\d{4}-\\d{2}-\\d{2}").matches(from) && Regex("\\d{4}-\\d{2}-\\d{2}").matches(to) && commission.toBigDecimalOrNull() != null

    ScreenScaffold(title = androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.admin_vendor_settlements), onBack = onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (loadError != null) {
                item {
                    SectionCard {
                        Text(loadError.userMessage(androidx.compose.ui.platform.LocalContext.current), color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { retryAll() }) { Text(androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.retry)) }
                    }
                }
            }
            if (loadError == null) {
            item {
                SectionCard {
                    Text(t("What is being settled", "التسوية على إيه"), style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SETTLEMENT_KINDS.forEach { k ->
                            FilterChip(selected = kind == k, onClick = { kind = k; vendorId = ""; preview = null }, label = { Text(settlementKindLabel(k)) })
                        }
                    }
                }
            }
            item {
                SectionCard {
                    when (kind) {
                        // Billed by the flow that owns the money: approving the gift quote, receiving the catered food.
                        "GIFTS" -> Text(t("A gift campaign is billed when its price is approved, and it appears here with its kind.",
                            "حملة الهدايا بتتسجل وقت اعتماد سعرها، وبتظهر هنا بنوعها."))
                        "CATERING" -> Text(t("A catered event is billed when the food is received, and it appears here with its kind.",
                            "المناسبة بتتسجل وقت استلام الأكل، وبتظهر هنا بنوعها."))
                        else -> {
                            InlineState(vendors) { list ->
                                val fits = list.filter { vendorFitsKind(it.type, kind) }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(t("Supplier", "المورد"), style = MaterialTheme.typography.labelLarge)
                                    if (fits.isEmpty()) Text(t("No supplier of this kind is registered yet.", "مفيش مورد من النوع ده مسجّل لسه."),
                                        style = MaterialTheme.typography.bodySmall)
                                    fits.forEach { v ->
                                        Row(Modifier.fillMaxWidth().clickable { vendorId = v.id; preview = null }, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                            RadioButton(selected = vendorId == v.id, onClick = { vendorId = v.id; preview = null })
                                            Text(v.name)
                                        }
                                    }
                                }
                            }
                            com.app.mealflow.core.ui.DateField(from, { from = it; preview = null }, androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_from))
                            com.app.mealflow.core.ui.DateField(to, { to = it; preview = null }, androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_to))
                            FormField(commission, { commission = it; preview = null }, androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_commission),
                                keyboard = androidx.compose.ui.text.input.KeyboardType.Decimal)
                            OutlinedButton(enabled = ready, modifier = Modifier.fillMaxWidth(), onClick = {
                                actions.run { preview = container.payments.previewVendorSettlement(vendorId, from, to, rate(), kind) }
                            }) { Text(androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_preview)) }
                            preview?.let { p ->
                                LabeledRow(settlementGrossLabel(kind), egp(p.gross.toString()) + " (" + settlementCountLabel(kind, p.orderCount) + ")")
                                LabeledRow(t("Commission rate", "نسبة العمولة"), rateText(p.commissionRate))
                                LabeledRow(t("Commission", "العمولة"), egp(p.commission.toString()))
                                LabeledRow(t("Cash already collected", "الكاش المقبوض"), egp(p.cashCollected.toString()))
                                LabeledRow(androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_net), egp(p.net.toString()), emphasized = true)
                                if (p.net < 0) Text(t("The supplier owes the company on this period.", "المورد مدين للشركة في الفترة دي."),
                                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                Button(enabled = p.orderCount > 0 && p.net >= 0, modifier = Modifier.fillMaxWidth(), onClick = {
                                    actions.run(onSuccess = { preview = null; vm.load(); toast(tx("Done", "تم")) }) { container.payments.createVendorSettlement(vendorId, from, to, rate(), kind) }
                                }) { Text(androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_create)) }
                            }
                        }
                    }
                }
            }
            item {
                InlineState(vm) { list ->
                    val ofKind = list.filter { (it.kind ?: "ORDERS").uppercase() == kind }
                    if (ofKind.isEmpty()) EmptyView(androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_empty))
                    else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { ofKind.forEach { s -> SettlementCard(s, container, vm::load) } }
                }
            }
            }
        }
    }
}

/** Only a supplier of the kind being settled can be settled for it: a restaurant sells no repairs, a workshop sells no meals. */
private fun vendorFitsKind(type: String, kind: String): Boolean = when (kind) {
    "MAINTENANCE" -> type.equals("MAINTENANCE", true)
    "SUPPLIES" -> type.equals("SUPPLIES", true)
    else -> type.equals("RESTAURANT", true) || type.equals("COFFEE_SHOP", true)
}

@Composable
private fun SettlementCard(s: VendorSettlementDto, container: AppContainer, reload: () -> Unit) {
    val actions = rememberActions()
    var reference by rememberSaveable(s.id) { mutableStateOf("") }
    var reason by rememberSaveable(s.id) { mutableStateOf("") }
    val kind = s.kind ?: "ORDERS"
    SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(s.vendorName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            com.app.mealflow.core.ui.StatusPill(settlementStatusLabel(s.status), when (s.status) { "PAID" -> MaterialTheme.extra.success; "APPROVED" -> MaterialTheme.extra.info; "VOID" -> MaterialTheme.colorScheme.error; else -> MaterialTheme.extra.warning })
        }
        Text(settlementKindLabel(kind), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(periodText(s.periodStart, s.periodEnd) + " · " + settlementCountLabel(kind, s.orderCount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LabeledRow(androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_net), egp(s.net.toString()), emphasized = true)
        s.payoutReference?.let { Text(t("Payment reference: ", "مرجع الدفع: ") + it, style = MaterialTheme.typography.bodySmall) }
        when (s.status) {
            "DRAFT" -> Button(modifier = Modifier.fillMaxWidth(), onClick = { actions.run(onSuccess = reload) { container.payments.approveVendorSettlement(s.id) } }) {
                Text(androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_approve))
            }
            "APPROVED" -> {
                FormField(reference, { reference = it }, androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_reference))
                Button(enabled = reference.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = { actions.run(onSuccess = reload) { container.payments.payVendorSettlement(s.id, reference) } }) {
                    Text(androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_pay))
                }
            }
        }
        if (s.status == "DRAFT" || s.status == "APPROVED") {
            FormField(reason, { reason = it }, androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_reason))
            TextButton(enabled = reason.isNotBlank(), onClick = { actions.run(onSuccess = reload) { container.payments.voidVendorSettlement(s.id, reason) } }) {
                Text(androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.settle_void))
            }
        }
    }
}

/** A settlement's kind in the reader's language: the server says ORDERS, SUPPLIES, MAINTENANCE, GIFTS or CATERING. */
@Composable
private fun settlementKindLabel(kind: String): String = when (kind.uppercase()) {
    "SUPPLIES" -> t("Office supplies", "مستلزمات المكتب")
    "MAINTENANCE" -> t("Maintenance", "صيانة")
    "GIFTS" -> t("Gifts", "هدايا")
    "CATERING" -> t("Catering", "كاترينج")
    else -> t("Restaurant meals", "أكل المطاعم")
}

/** What was counted on this settlement: orders, jobs, purchases, campaigns or events. The server sends the count. */
@Composable
private fun settlementCountLabel(kind: String, count: Int): String = when (kind.uppercase()) {
    "MAINTENANCE" -> stringResource(R.string.settle_jobs, count)
    "SUPPLIES" -> stringResource(R.string.settle_items, count)
    "GIFTS" -> stringResource(R.string.settle_campaigns, count)
    "CATERING" -> stringResource(R.string.settle_events, count)
    else -> stringResource(R.string.settle_orders, count)
}

/** The first number of a preview is what the supplier is owed for, so its label says which thing was counted. */
@Composable
private fun settlementGrossLabel(kind: String): String = when (kind.uppercase()) {
    "MAINTENANCE" -> t("Finished jobs", "أعمال منتهية")
    "SUPPLIES" -> t("Purchases", "مشتريات")
    else -> stringResource(R.string.settle_gross)
}


/** Like StateContent but sized to its content, so it can sit inside a scrolling list (StateContent fills the screen). */
@Composable
private fun <T> InlineState(vm: LoadViewModel<T>, content: @Composable (T) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    when (val st = state) {
        UiState.Loading -> CircularProgressIndicator()
        is UiState.Error -> Column {
            Text(st.error.userMessage(androidx.compose.ui.platform.LocalContext.current), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = vm::load) { Text(androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.retry)) }
        }
        is UiState.Success -> content(st.data)
    }
}


/** Buffet session states come from the server in English; show them in the reader's language. */
@androidx.compose.runtime.Composable
internal fun sessionStatusLabel(status: String): String = when (status.uppercase()) {
    "OPEN" -> t("open", "مفتوح")
    "CLOSED" -> t("closed", "مقفول")
    "CANCELLED", "CANCELED" -> t("cancelled", "ملغي")
    "FULL" -> t("full", "مكتمل")
    else -> status.lowercase().replace('_', ' ')
}

/** A repeat comes as DAILY or WEEKLY from the server; say it in words. */
@androidx.compose.runtime.Composable
private fun scheduleKindLabel(kind: String): String = when (kind.uppercase()) {
    "DAILY" -> t("every day", "كل يوم")
    "WEEKLY" -> t("every week", "كل أسبوع")
    "MONTHLY" -> t("every month", "كل شهر")
    else -> kind.lowercase().replace('_', ' ')
}

/** Poll states come from the server in English; show them in the reader's language. */
@androidx.compose.runtime.Composable
private fun pollStatusLabel(status: String): String = when (status.uppercase()) {
    "OPEN" -> t("open", "مفتوح")
    "CLOSED" -> t("closed", "مقفول")
    else -> status.lowercase()
}

/** How the money arrived, said plainly instead of the server's code. */
@androidx.compose.runtime.Composable
private fun paymentMethodLabel(provider: String): String = when (provider.uppercase()) {
    "CASH" -> t("cash", "كاش")
    "TRANSFER", "BANK_TRANSFER" -> t("transfer", "تحويل")
    "WALLET" -> t("wallet", "محفظة")
    "PAYROLL", "SALARY" -> t("from salary", "من الراتب")
    else -> provider.lowercase().replace('_', ' ')
}

/** Where the settlement stands, in words: what the finance person has to do next. */
@androidx.compose.runtime.Composable
private fun paymentStatusLabel(status: String): String = when (status.uppercase()) {
    "PENDING_CASH_CONFIRMATION" -> t("cash waiting for confirmation", "كاش مستني تأكيد")
    // The order was called off after the cash was collected: the money has to go back, so the line says that and not
    // "waiting" on a confirmation that will never come.
    "REFUND_PENDING" -> t("cash to give back", "كاش مطلوب رجوعه")
    "PENDING_PAYROLL_EXPORT" -> t("salary deduction waiting for export", "خصم مرتب مستني التصدير")
    "PENDING" -> t("waiting", "مستني")
    "CONFIRMED" -> t("confirmed", "متأكد")
    "SETTLED" -> t("settled", "اتسوّى")
    "FAILED" -> t("failed", "فشل")
    else -> status.lowercase().replace('_', ' ')
}

/**
 * Every action the server records, said in the reader's language. A log that answers "another change" for most of its
 * rows is a log nobody can read: the restaurant's own orders were there all along and the screen never named them.
 */
@androidx.compose.runtime.Composable
private fun auditActionLabel(action: String): String = when (action.uppercase()) {
    // the restaurant order and the shared one
    "ORDER_PLACED" -> t("Order placed", "اتعمل طلب")
    "ORDER_ACCEPTED" -> t("Order accepted", "تم قبول طلب")
    "ORDER_REJECTED" -> t("Order rejected", "تم رفض طلب")
    "ORDER_PREPARING" -> t("Order being prepared", "الطلب بيتحضّر")
    "ORDER_READY" -> t("Order ready", "الطلب جاهز")
    "ORDER_DELIVERED" -> t("Order delivered", "تم تسليم طلب")
    "ORDER_CANCELLED" -> t("Order cancelled", "تم إلغاء طلب")
    "ORDER_DELETED" -> t("Order deleted", "اتمسح طلب")
    "GROUP_ORDER_DELETED" -> t("Shared order deleted", "اتمسح طلب جماعي")
    // the buffet
    "BUFFET_RESERVED" -> t("Buffet order placed", "طلب بوفيه")
    "BUFFET_RESERVATION_CANCELLED" -> t("Buffet order cancelled", "إلغاء طلب بوفيه")
    "BUFFET_RESERVATION_DELIVERED" -> t("Buffet order handed over", "تسليم طلب بوفيه")
    "BUFFET_RESERVATION_DELETED" -> t("Buffet order deleted", "مسح طلب بوفيه")
    "BUFFET_WEEK_CASH_COLLECTED" -> t("Week's cash collected", "تحصيل كاش الأسبوع")
    "BUFFET_CASH_COLLECTED" -> t("Counter cash collected", "تحصيل كاش الكاشير")
    "BUFFET_WEEK_BLOCK_WAIVED" -> t("Late-week block waived", "إعفاء من منع الأسبوع المتأخر")
    "BUFFET_RESERVATION_ATTENDED" -> t("Buffet order attended", "تسجيل حضور طلب بوفيه")
    // the office shop and its requests
    "OFFICE_ORDER_PLACED" -> t("Office order placed", "اتعمل طلب مكتب")
    "OFFICE_ORDER_ACCEPTED" -> t("Office order accepted", "تم قبول طلب مكتب")
    "OFFICE_ORDER_PREPARING" -> t("Office order being prepared", "طلب المكتب بيتجهّز")
    "OFFICE_ORDER_READY_FOR_DELIVERY" -> t("Office order ready", "طلب المكتب جاهز")
    "OFFICE_ORDER_OUT_FOR_DELIVERY" -> t("Office order on the way", "طلب المكتب في الطريق")
    "OFFICE_ORDER_DELIVERED" -> t("Office order delivered", "تم تسليم طلب مكتب")
    "OFFICE_ORDER_CANCELLED" -> t("Office order cancelled", "تم إلغاء طلب مكتب")
    "OFFICE_REQUEST_CREATED" -> t("Product requested", "اتعمل طلب منتج")
    "OFFICE_REQUEST_UNDER_REVIEW" -> t("Request under review", "طلب منتج تحت المراجعة")
    "OFFICE_REQUEST_APPROVED" -> t("Request approved", "تمت الموافقة على الطلب")
    "OFFICE_REQUEST_PRICE_PROPOSED", "OFFICE_PRICE_PROPOSED" -> t("Price proposed", "تم اقتراح سعر")
    "OFFICE_REQUEST_PRICE_APPROVED", "OFFICE_PRICE_APPROVED" -> t("Price approved", "تمت الموافقة على السعر")
    "OFFICE_REQUEST_PURCHASE_METHOD" -> t("How it is paid for", "طريقة الدفع اتحددت")
    "OFFICE_REQUEST_PURCHASING" -> t("Being bought", "جاري الشراء")
    "OFFICE_REQUEST_READY" -> t("Ready with the office boy", "جاهز عند الأوفيس بوي")
    "OFFICE_REQUEST_DELIVERED" -> t("Product delivered", "تم تسليم المنتج")
    "OFFICE_REQUEST_CANCELLED" -> t("Request cancelled", "تم إلغاء الطلب")
    "OFFICE_PAYMENT_RECORDED" -> t("Office payment recorded", "تم تسجيل دفعة للمكتب")
    "OFFICE_REFUND" -> t("Pantry refund", "استرداد من المكتب")
    "OFFICE_PROVIDER_CREDIT_PAID" -> t("Office boy's credit paid", "سداد ائتمان الأوفيس بوي")
    "OFFICE_WEEK_BLOCK_WAIVED" -> t("Office week block waived", "إعفاء من منع الأسبوع")
    "OFFICE_SUBSCRIPTION_RAISED" -> t("Subscription raised", "اتعمل اشتراك")
    "OFFICE_SUBSCRIPTION_CONFIRMED" -> t("Subscription confirmed", "تم تأكيد الاشتراك")
    "OFFICE_SUBSCRIPTION_DELIVERED" -> t("Subscription delivered", "تم تسليم الاشتراك")
    "OFFICE_SUBSCRIPTION_INVOICE_PAID" -> t("Subscription paid", "تم سداد الاشتراك")
    "OFFICE_SUBSCRIPTION_SKIPPED" -> t("Subscription skipped", "تم تخطي الاشتراك")
    // maintenance
    "MAINTENANCE_REQUESTED" -> t("Fault reported", "اتبلّغ عن عطل")
    "MAINTENANCE_APPROVED" -> t("Maintenance approved", "تمت الموافقة على الصيانة")
    "MAINTENANCE_ASSIGNED" -> t("Sent to a workshop", "اتحوّل لورشة")
    "MAINTENANCE_QUOTED" -> t("Workshop sent a price", "الورشة بعتت سعر")
    "MAINTENANCE_OFFER_SELECTED" -> t("Workshop chosen", "تم اختيار الورشة")
    "MAINTENANCE_PRICE_APPROVED" -> t("Price approved", "تمت الموافقة على السعر")
    "MAINTENANCE_CONFIRMED" -> t("Work confirmed", "تم تأكيد الشغل")
    "MAINTENANCE_PAID" -> t("Maintenance paid", "تم سداد الصيانة")
    "MAINTENANCE_REJECTED" -> t("Maintenance refused", "تم رفض الصيانة")
    "MAINTENANCE_REQUEST_DELETED" -> t("Maintenance request deleted", "اتمسح طلب الصيانة")
    // gifts
    "GIFT_CAMPAIGN_CREATED" -> t("Gift campaign started", "اتعملت حملة هدايا")
    "GIFT_CAMPAIGN_APPROVED" -> t("Gift campaign approved", "تمت الموافقة على الحملة")
    "GIFT_CAMPAIGN_RECEIVED" -> t("Gifts received", "الهدايا وصلت")
    "GIFT_QUOTE_PROPOSED" -> t("Gift price proposed", "اتقترح سعر للهدايا")
    "GIFT_QUOTE_SELECTED" -> t("Gift price chosen", "تم اختيار سعر الهدايا")
    "GIFT_HANDED_OUT" -> t("Gift handed out", "تم تسليم هدية")
    "GIFT_HANDOUT_UNDONE" -> t("Gift hand-out undone", "تم التراجع عن تسليم هدية")
    // delivery
    "DELIVERY_ASSIGNED" -> t("Driver assigned", "تم إسناد سواق")
    "DELIVERY_CLAIMED" -> t("Driver took the order", "السواق خد الطلب")
    "DELIVERY_PICKED_UP" -> t("Order picked up", "الطلب اتستلم من المطعم")
    "DELIVERY_DELIVERED" -> t("Order handed over", "الطلب اتسلّم")
    // money
    "PAYMENT_INTENT_CREATED" -> t("Payment started", "بدأت عملية دفع")
    "PAYMENT_SETTLED" -> t("Payment settled", "تم تحصيل دفعة")
    "PAYMENT_SETTLED_BY_WEBHOOK" -> t("Payment settled by the provider", "تم تحصيل دفعة من مزوّد الدفع")
    "PAYMENT_FAILED_BY_WEBHOOK" -> t("Payment failed", "الدفع فشل")
    "PAYMENT_CONFIRMED" -> t("Payment confirmed", "تم تأكيد دفعة")
    "PAYMENT_REFUNDED" -> t("Payment refunded", "تم رد دفعة")
    "PENDING_PAYMENT_CANCELLED" -> t("Pending payment cancelled", "اتلغت دفعة معلّقة")
    "VENDOR_SETTLEMENT_CREATED", "SUPPLIER_SETTLEMENT_DRAFTED" -> t("Settlement drafted", "اتعملت مسودة تسوية")
    "VENDOR_SETTLEMENT_APPROVED" -> t("Settlement approved", "تم اعتماد التسوية")
    "VENDOR_SETTLEMENT_PAID" -> t("Settlement paid", "تم سداد التسوية")
    "VENDOR_SETTLEMENT_VOIDED", "SUPPLIER_SETTLEMENT_VOIDED" -> t("Settlement cancelled", "اتلغت التسوية")
    // the rest of the day
    "TEAM_POLL_CREATED" -> t("Poll started", "اتعمل استطلاع")
    "TEAM_POLL_CLOSED" -> t("Poll closed", "اتقفل الاستطلاع")
    "TEAM_POLL_VOTED" -> t("Vote cast", "تم التصويت")
    "RECURRING_ORDER_CREATED" -> t("Recurring order added", "اتضاف طلب متكرر")
    "RECURRING_ORDER_DEACTIVATED" -> t("Recurring order stopped", "اتوقف طلب متكرر")
    "INVENTORY_ITEM_CREATED" -> t("Stock item added", "اتضاف صنف للمخزون")
    "INVENTORY_ADJUSTED" -> t("Stock adjusted", "تم تعديل المخزون")
    "INVENTORY_RECIPE_REPLACED" -> t("Recipe changed", "اتغيرت الوصفة")
    "INVENTORY_RESERVATION_COMMITTED" -> t("Stock taken", "اتخصم من المخزون")
    "INVENTORY_RESERVATION_RELEASED" -> t("Stock returned", "اترجّع للمخزون")
    "NUTRITION_UPDATED" -> t("Nutrition updated", "اتحدثت بيانات التغذية")
    "NUTRITION_VERIFIED" -> t("Nutrition verified", "تم التحقق من التغذية")
    "SUBSIDY_POLICY_CREATED" -> t("Subsidy policy added", "تمت إضافة سياسة دعم")
    "DEMO_DATA_CLEANUP" -> t("Demo data cleaned up", "تنظيف بيانات تجريبية")
    "LOGIN" -> t("Sign in", "تسجيل دخول")
    // A code this build has no words for still has to read as Arabic: the raw code is not a sentence.
    else -> t("Another change", "تغيير تاني")
}

/** What the change was on, in words. */
@androidx.compose.runtime.Composable
private fun auditResourceLabel(type: String): String = when (type.uppercase()) {
    "ORDER" -> t("Order", "طلب مطعم")
    "GROUP_ORDER" -> t("Shared order", "طلب جماعي")
    "OFFICE_ORDER" -> t("Office order", "طلب مكتب")
    "OFFICE_REQUEST" -> t("Pantry request", "طلب منتج")
    "OFFICE_CREDIT" -> t("Office credit", "ائتمان المكتب")
    "BUFFET_SESSION" -> t("Buffet session", "جلسة بوفيه")
    "BUFFET_RESERVATION" -> t("Buffet order", "طلب بوفيه")
    "DELIVERY" -> t("Delivery", "توصيل")
    "PAYMENT" -> t("Payment", "دفعة")
    "PAYMENT_INTENT" -> t("Payment attempt", "محاولة دفع")
    "EMPLOYEE" -> t("Employee", "موظف")
    "MAINTENANCE" -> t("Maintenance", "صيانة")
    "GIFT_CAMPAIGN" -> t("Gift campaign", "حملة هدايا")
    "TEAM_POLL" -> t("Poll", "استطلاع")
    "RECURRING_ORDER" -> t("Recurring order", "طلب متكرر")
    "CATERING_EVENT" -> t("Catering event", "طلب كاترينج")
    "STOCK_ITEM", "INVENTORY" -> t("Stock", "مخزون")
    "SETTLEMENT", "VENDOR_SETTLEMENT", "SUPPLIER_SETTLEMENT" -> t("Settlement", "تسوية")
    else -> t("A record", "سجل")
}

/** A settlement's state in the reader's language: the server's word is DRAFT, APPROVED, PAID or VOID. */
@androidx.compose.runtime.Composable
private fun settlementStatusLabel(status: String): String = when (status.uppercase()) {
    "DRAFT" -> t("Draft", "مسودة")
    "APPROVED" -> t("Approved", "معتمدة")
    "PAID" -> t("Paid", "مدفوعة")
    "VOID" -> t("Cancelled", "ملغاة")
    else -> t("Not known", "غير معروفة")
}

/** The period a settlement covers, said the way the app says dates. */
@androidx.compose.runtime.Composable
private fun periodText(start: String, end: String): String = runCatching {
    com.app.mealflow.core.ui.formatDay(java.time.LocalDate.parse(start.take(10))) + " ← " +
        com.app.mealflow.core.ui.formatDay(java.time.LocalDate.parse(end.take(10)))
}.getOrDefault(start + " ← " + end)

/**
 * A commission rate as the person typed it: 12.5% stays 12.5%. Cutting it to a whole number turned every half percent
 * into a different rate on the screen than the one the settlement is made at.
 */
@androidx.compose.runtime.Composable
private fun rateText(rate: Double): String {
    val percent = rate * 100
    return com.app.mealflow.core.ui.latin(percent) + "%"
}
