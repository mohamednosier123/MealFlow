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
    LaunchedEffect(groupId) { while (true) { delay(8_000); vm.load() } }   // everyone sees the others' changes within seconds
    val actions = rememberActions()
    val toast = toastOf()
    val context = LocalContext.current
    var showInvite by remember { mutableStateOf(false) }
    val cancelledText = stringResource(R.string.group_cancelled)
    val nudgeText = stringResource(R.string.nudge_sent)

    ScreenScaffold(
        title = stringResource(R.string.group_orders_title),
        onBack = onBack,
        actions = { IconButton(onClick = vm::load) { Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.refresh)) } },
    ) { padding ->
        StateContent(vm, Modifier.padding(padding)) { g ->
            val shareText = stringResource(R.string.share_message, g.vendorName, g.shareCode)
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    SectionCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(g.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusChip(statusLabel(g.status), statusColor(g.status))
                        }
                        Text(stringResource(R.string.order_from, g.vendorName), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        g.consolidated.forEach { LabeledRow("${it.quantity} x ${it.name}" + (it.options?.let { o -> " ($o)" } ?: ""), it.total.label()) }
                    }
                }

                item { SectionTitle(stringResource(R.string.by_person)) }
                items(g.members, key = { it.employeeId }) { member ->
                    MemberCard(
                        member,
                        isMe = member.employeeId == g.me,
                        isOwner = g.me == g.organizerId,
                        onConfirmPaid = {
                            val amount = member.amountDueToOwner?.amount ?: member.employeePays.amount
                            actions.run(onSuccess = { toast(tx("Recorded", "اتسجل")); vm.load() }) {
                                container.groups.markMemberPaid(g.id, member.employeeId, amount)
                            }
                        },
                    )
                }

                // The owner's three numbers: what he paid, what the members owe him, what the company owes him.
                if (g.me == g.organizerId && g.members.any { it.amountDueToOwner != null }) {
                    item {
                        SectionCard {
                            Text(t("Collection", "التحصيل"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val oweTotal = g.members.sumOf { it.amountDueToOwner?.amount?.toDoubleOrNull() ?: 0.0 }
                            val paidTotal = g.members.sumOf { it.paidToOwnerAmount?.amount?.toDoubleOrNull() ?: 0.0 }
                            LabeledRow(t("Members owe you", "الأعضاء عليهم لك"), com.app.mealflow.core.ui.egp(oweTotal.toString()), emphasized = true)
                            LabeledRow(t("You have collected", "اللي استلمته"), com.app.mealflow.core.ui.egp(paidTotal.toString()))
                            LabeledRow(t("The company owes you", "الشركة عليها لك"), com.app.mealflow.core.ui.egp(g.companySubsidy.amount))
                            Text(
                                t("The company's share comes back to you in the month-end settlement.", "حصة الشركة بترجع لك في تسوية آخر الشهر."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                t("The order stays pending until you confirm every member has paid.", "الطلب بيفضل معلق لحد ما تأكد إن كل عضو دفع."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item {
                    SectionCard {
                        LabeledRow(stringResource(R.string.items_total), g.itemsTotal.label())
                        LabeledRow(stringResource(R.string.delivery_fee), g.deliveryFee.label())
                        LabeledRow(stringResource(R.string.company_subsidy), "- " + g.companySubsidy.label())
                        Divider()
                        LabeledRow(stringResource(R.string.total_to_pay), g.employeesPay.label(), emphasized = true)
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
private fun MemberCard(m: GroupMemberDto, isMe: Boolean, isOwner: Boolean = false, onConfirmPaid: () -> Unit = {}) {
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
            LabeledRow(stringResource(R.string.company_subsidy), "- " + m.companySubsidy.label())
            LabeledRow(stringResource(if (isMe) R.string.you_pay else R.string.member_pays), m.employeePays.label(), emphasized = true)
            // The member's own allowance covers his own share, never the order as a whole.
            m.allowanceApplied?.let { LabeledRow(t("His allowance covered", "بدله غطى"), "- " + it.label()) }
            m.amountDueToOwner?.let { due ->
                Divider()
                LabeledRow(t("Owes the owner", "عليه لصاحب الطلب"), due.label(), emphasized = true)
            }
            // Only the owner confirms he took the money; the member's own word does not settle it.
            if (isOwner && m.amountDueToOwner != null) {
                if (m.paidToOwnerAt != null) {
                    Text(
                        t("Received ", "اتستلم ") + formatInstant(m.paidToOwnerAt),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    OutlinedButton(onClick = onConfirmPaid, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(t("I received it", "استلمت"))
                    }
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
