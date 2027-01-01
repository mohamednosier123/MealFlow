package com.app.mealflow.feature.orders

import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.tx
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.GroupMemberDto
import com.app.mealflow.core.network.GroupOrderDto
import com.app.mealflow.core.ui.Divider
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf
import kotlinx.coroutines.delay

@Composable
fun GroupOrderScreen(groupId: String, container: AppContainer, onBack: () -> Unit, onAddItems: () -> Unit, onOpenChat: () -> Unit) {
    val vm = rememberLoader("group-$groupId") { container.groups.get(groupId) }
    // The mode and who has paid live on the settlement endpoint, not on the order itself.
    val settle = rememberLoader("group-settlement-$groupId") { container.groups.settlement(groupId) }
    val settleState by settle.state.collectAsStateWithLifecycle()
    LaunchedEffect(groupId) { while (true) { delay(8_000); vm.load(); settle.load() } }   // everyone sees the others' changes within seconds
    val actions = rememberActions()
    val toast = toastOf()
    val context = LocalContext.current
    var showInvite by remember { mutableStateOf(false) }
    val cancelledText = stringResource(R.string.group_cancelled)
    val nudgeText = stringResource(R.string.nudge_sent)

    ScreenScaffold(
        title = stringResource(R.string.group_orders_title),
        onBack = onBack,
        actions = { IconButton(onClick = { vm.load(); settle.load() }) { Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.refresh)) } },
    ) { padding ->
        StateContent(vm, Modifier.padding(padding)) { g ->
            val shareText = stringResource(R.string.share_message, g.vendorName, g.shareCode)
            val settlement = (settleState as? UiState.Success)?.data
            val cash = (g.paymentMode ?: settlement?.paymentMode).equals("CASH", ignoreCase = true)
            val isOwner = g.me == g.organizerId
            val paidBy = settlement?.members?.associateBy { it.employeeId }.orEmpty()
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    SectionCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(g.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusChip(statusLabel(g.status), statusColor(g.status))
                        }
                        Text(stringResource(R.string.order_from, g.vendorName), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(t("Settlement", "الدفع"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            StatusChip(
                                if (cash) t("cash", "كاش") else t("deferred", "آجل"),
                                if (cash) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            )
                        }
                        if (isOwner && g.status == "OPEN") {
                            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(enabled = !cash, modifier = Modifier.weight(1f), onClick = {
                                    actions.run(onSuccess = { vm.load(); settle.load() }) { container.groups.setPaymentMode(g.id, "CASH") }
                                }) { Text(t("cash", "كاش")) }
                                OutlinedButton(enabled = cash, modifier = Modifier.weight(1f), onClick = {
                                    actions.run(onSuccess = { vm.load(); settle.load() }) { container.groups.setPaymentMode(g.id, "DEFERRED") }
                                }) { Text(t("deferred", "آجل")) }
                            }
                            Text(
                                t(
                                    "You pick how this is settled: cash among the members, or deferred to the company.",
                                    "إنت اللي بتختار: كاش بين الأعضاء، ولا آجل على الشركة.",
                                ),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(stringResource(R.string.organizer_label) + ": " + g.organizerName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        g.closesAt?.let { Text(stringResource(R.string.group_deadline_label,it),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error) }
                        Divider()
                        Text(stringResource(R.string.share_code_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(g.shareCode, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (g.canAddItems) {
                            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, shareText) }
                                    context.startActivity(Intent.createChooser(send, null))
                                }) { Text(stringResource(R.string.share)) }
                                OutlinedButton(onClick = { showInvite = true }) { Text(stringResource(R.string.invite_colleagues)) }
                            }
                        }
                        Text(
                            stringResource(when (g.status) {
                                "OPEN" -> R.string.open_hint
                                "SUBMITTED", "ACCEPTED", "PREPARING" -> R.string.confirmed_hint
                                else -> R.string.locked_hint
                            }),
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }

                item { SectionTitle(stringResource(R.string.all_items_for_vendor)) }
                item {
                    SectionCard {
                        if (g.consolidated.isEmpty()) Text(stringResource(R.string.no_items_yet), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        // The unit price sits on the line too: four at 20.00 is 80.00, and the reader can check it himself.
                        g.consolidated.forEach {
                            LabeledRow(
                                "${it.quantity} × ${it.name}" + (it.options?.let { o -> " ($o)" } ?: "") + " · " + it.unitPrice.label() + " " + t("each", "للواحدة"),
                                it.total.label(),
                            )
                        }
                    }
                }

                item { SectionTitle(stringResource(R.string.by_person)) }
                items(g.members, key = { it.employeeId }) { member ->
                    MemberCard(
                        member,
                        isMe = member.employeeId == g.me,
                        cash = cash,
                        ownerView = isOwner,
                        paid = paidBy[member.employeeId]?.paidToOrganizer == true || member.paidToOwnerAt != null,
                        onPaid = { actions.run(onSuccess = { vm.load(); settle.load() }) { container.groups.markPaid(g.id, member.employeeId) } },
                    )
                }


                item {
                    SectionCard {
                        LabeledRow(stringResource(R.string.items_total), g.itemsTotal.label())
                        LabeledRow(stringResource(R.string.delivery_fee), g.deliveryFee.label())
                        LabeledRow(stringResource(R.string.company_subsidy), "- " + g.companySubsidy.label())
                        Divider()
                        LabeledRow(stringResource(R.string.total_to_pay), g.employeesPay.label(), emphasized = true)
                        Divider()
                        // The two sides must match: what the order costs is exactly what the members and the company put
                        // in. An order that adds up says nothing at all; one that does not says so, in red, with both numbers.
                        val cost = (g.itemsTotal.amount.toDoubleOrNull() ?: 0.0) + (g.deliveryFee.amount.toDoubleOrNull() ?: 0.0)
                        val funded = (g.employeesPay.amount.toDoubleOrNull() ?: 0.0) + (g.companySubsidy.amount.toDoubleOrNull() ?: 0.0)
                        if (kotlin.math.abs(cost - funded) > 0.01) {
                            Text(
                                t("This order does not add up: it costs ", "الطلب ده مش متوازن: تكلفته ") + com.app.mealflow.core.ui.egp(cost.toString()) +
                                    t(" while the members and the company put in ", " والموظفين والشركة دفعوا ") + com.app.mealflow.core.ui.egp(funded.toString()),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                            )
                        }
                        // Each member's card has to add up to the order's own numbers, or the screen is telling two stories.
                        fun sum(amounts: List<String>) = amounts.sumOf { it.toDoubleOrNull() ?: 0.0 }
                        val memberAllowance = sum(g.members.map { it.companySubsidy.amount })
                        val memberPays = sum(g.members.map { it.employeePays.amount })
                        if (g.members.isNotEmpty() && kotlin.math.abs(memberAllowance - (g.companySubsidy.amount.toDoubleOrNull() ?: 0.0)) > 0.01) {
                            Text(
                                t("The members' allowances add up to ", "مجموع بدل الأعضاء ") + com.app.mealflow.core.ui.egp(memberAllowance.toString()) +
                                    t(" but the company's part is ", " والمساهمة في الكارت ") + g.companySubsidy.label(),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (g.members.isNotEmpty() && kotlin.math.abs(memberPays - (g.employeesPay.amount.toDoubleOrNull() ?: 0.0)) > 0.01) {
                            Text(
                                t("What the members owe adds up to ", "مجموع اللي على الأعضاء ") + com.app.mealflow.core.ui.egp(memberPays.toString()) +
                                    t(" but the order says ", " والطلب بيقول ") + g.employeesPay.label(),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                if (g.status in listOf("SUBMITTED", "ACCEPTED", "PREPARING", "READY")) {
                    item { ContactVendorCard(container, "GROUP", g.id, g.vendorName, active = true) }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (g.canAddItems) {
                            Button(onClick = onAddItems, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_my_items)) }
                        }
                        OutlinedButton(onClick = onOpenChat, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.open_chat)) }
                        if (g.canAddItems && g.members.any { it.employeeId != g.me && it.lines.isEmpty() }) {
                            TextButton(
                                onClick = { actions.run(onSuccess = { toast(nudgeText) }) { container.groups.nudge(g.id) } },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.ask_to_add_items)) }
                        }
                        if (g.status == "OPEN") {
                            OutlinedButton(
                                onClick = { actions.run(onSuccess = vm::load) { container.groups.confirm(g.id) } },
                                enabled = g.consolidated.isNotEmpty(), modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.confirm_order)) }
                        }
                        if (g.me == g.organizerId && (g.status == "OPEN" || g.status == "SUBMITTED")) {
                            TextButton(
                                onClick = { actions.run(onSuccess = { toast(cancelledText); vm.load() }) { container.groups.cancel(g.id) } },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.cancel_group), color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }

            if (showInvite) InviteDialog(g, container, onClose = { showInvite = false }, onInvited = vm::load)
        }
    }
}

/** One person's items and exactly what they pay: their items + their share of delivery - the company's part. */
@Composable
private fun MemberCard(
    m: GroupMemberDto,
    isMe: Boolean,
    cash: Boolean = false,
    ownerView: Boolean = false,
    paid: Boolean = false,
    onPaid: () -> Unit = {},
) {
    SectionCard {
        Text(
            m.employeeName + if (isMe) " " + stringResource(R.string.you_suffix) else "",
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (m.lines.isEmpty()) {
            Text(stringResource(R.string.no_items_yet), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        } else {
            m.lines.forEach { LabeledRow("${it.quantity} x ${it.name}" + (it.options?.let { o -> " ($o)" } ?: ""), it.total.label()) }
            Divider()
            LabeledRow(stringResource(R.string.items_total), m.itemsTotal.label())
            LabeledRow(stringResource(R.string.delivery_share), m.deliveryShare.label())
            Divider()
            // Three numbers, each with a name on it: what his part came to, what the allowance took off it, and what
            // stays on his own wallet. Nobody collects money from anybody any more, so there is no owner's debt here.
            val share = com.app.mealflow.core.ui.egp(
                ((m.itemsTotal.amount.toDoubleOrNull() ?: 0.0) + (m.deliveryShare.amount.toDoubleOrNull() ?: 0.0)).toString(),
            )
            // Two money lines per person, not four: his share with the allowance already taken off it, and what stays on
            // his own wallet. The arithmetic is still all on the first line, so nothing is hidden.
            val subsidy = m.companySubsidy.amount.toDoubleOrNull() ?: 0.0
            LabeledRow(
                if (isMe) t("Your share", "نصيبك") else t("His share", "نصيبه"),
                if (subsidy > 0.0) share + " − " + m.companySubsidy.label() + " " + t("allowance", "بدل") else share,
            )
            LabeledRow(
                if (isMe) t("On your wallet", "عليك في محفظتك") else t("On his wallet", "عليه في محفظته"),
                m.employeePays.label(), emphasized = true,
            )
            if (cash) {
                Divider()
                when {
                    paid -> Text(
                        t("paid", "دفع"),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    )
                    ownerView && !isMe -> Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onPaid,
                    ) { Text(t("Received from ", "استلمت من ") + m.employeeName) }
                    else -> Text(
                        t("The owner confirms when he takes the cash.", "صاحب الطلب هو اللي بيأكد الاستلام."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun InviteDialog(g: GroupOrderDto, container: AppContainer, onClose: () -> Unit, onInvited: () -> Unit) {
    val directory = rememberLoader("directory") { container.groups.directory() }
    val state by directory.state.collectAsStateWithLifecycle()
    val actions = rememberActions()
    val toast = toastOf()
    val invitedText = stringResource(R.string.invited)
    val already = g.members.map { it.employeeId }.toSet()
    val people = ((state as? UiState.Success)?.data.orEmpty()).filter { it.id !in already }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.invite_colleagues)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                people.forEach { p ->
                    TextButton(
                        onClick = { actions.run(onSuccess = { toast(invitedText); onInvited() }) { container.groups.invite(g.id, p.id) } },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(p.fullName) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}
