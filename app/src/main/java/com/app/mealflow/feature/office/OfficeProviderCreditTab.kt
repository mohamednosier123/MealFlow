package com.app.mealflow.feature.office

import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.extra
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.app.mealflow.AppContainer
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader

@Composable
internal fun ProviderCreditTab(container: AppContainer) {
    val vm = rememberLoader("provider-credit") { container.office.providerCredit() }
    val owed = rememberLoader("provider-reimbursements") { container.office.reimbursements() }
    val session by container.sessionStore.session.collectAsStateWithLifecycle(initialValue = null)
    val actions = rememberActions()
    val context = androidx.compose.ui.platform.LocalContext.current
    StateContent(vm) { rows ->
        // he is reminded on his own phone the morning after a debt goes late
        com.app.mealflow.core.reminders.CreditReminders.scheduleForProvider(context, rows)
        // The numbers themselves live in the one summary at the top of the screen, so the same money is never written
        // twice with two values: this tab is the list of who and what, not a second set of totals.
        if (rows.isEmpty()) EmptyView(t("Nobody owes you anything.", "محدش عليه حاجة."))
        else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            items(rows, key = { it.id }) { c ->
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(c.employeeName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        com.app.mealflow.core.ui.StatusChip(
                            when {
                                c.status == "REFUNDED" -> t("Returned", "اترجعت")
                                c.refundDue -> t("To be given back", "لازم ترجّعها")
                                c.status == "PAID" -> t("Paid", "مدفوع")
                                c.overdue -> t("Late", "متأخر")
                                else -> t("Due", "مستحق")
                            },
                            when {
                                c.status == "REFUNDED" -> MaterialTheme.colorScheme.onSurfaceVariant
                                c.refundDue -> MaterialTheme.colorScheme.error
                                c.status == "PAID" -> MaterialTheme.extra.success
                                c.overdue -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.extra.warning
                            },
                        )
                    }
                    LabeledRow(t("Amount", "المبلغ"), egp(c.amount), emphasized = true)
                    // the server sends the date as an ISO day; the screen says it the way every other screen does
                    c.dueDate?.let { LabeledRow(t("Due date", "تاريخ الاستحقاق"), com.app.mealflow.core.ui.formatDay(java.time.LocalDate.parse(it.take(10)))) }
                    // Confirming the money is a one-time act: once it is recorded the button is still there, shut, so
                    // the screen says the money came in instead of offering to record it again.
                    ActionButton(t("Payment received", "استلمت المبلغ"), enabled = c.status == "DUE") {
                        if (c.status == "DUE") actions.run(onSuccess = vm::load) { container.office.markCreditPaid(c.id) }
                    }
                    // He does not confirm this one: the money was never his, and the person who paid it is the one who
                    // says he got it back. His side only shows that it went back, and when.
                    if (c.status == "REFUNDED") {
                        c.refundedAt?.let { LabeledRow(t("Returned on", "اترجعت في"), com.app.mealflow.core.ui.formatInstant(it)) }
                        c.refundReason?.takeIf { it.isNotBlank() }?.let { LabeledRow(t("Why", "السبب"), it) }
                    }
                }
            }
            // free items the company covers: what he paid is owed back to him, not lost
            item {
                StateContent(owed) { list ->
                    if (list.isNotEmpty()) {
                        SectionTitle(t("The company owes you", "الشركة عليها لك"))
                        list.forEach { r ->
                            SectionCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(r.providerName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    com.app.mealflow.core.ui.StatusChip(
                                        if (r.status == "SETTLED") t("Settled", "اتسدد") else t("Owed to you", "مستحق لك"),
                                        if (r.status == "SETTLED") MaterialTheme.extra.success else MaterialTheme.extra.warning,
                                    )
                                }
                                LabeledRow(t("Amount", "المبلغ"), egp(r.amount), emphasized = true)
                                if (r.status == "DUE" && session?.isCompanyAdmin == true) {
                                    ActionButton(t("Mark settled", "تم السداد")) { actions.run(onSuccess = { owed.load() }) { container.office.settleReimbursement(r.id) } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable

@Composable
internal fun ReasonDialog(title: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { FormField(reason, { reason = it }, t("Reason (optional)", "السبب (اختياري)")) },
        confirmButton = { TextButton(onClick = { onConfirm(reason) }) { Text(t("Confirm", "تأكيد")) } }, dismissButton = { TextButton(onClick = onDismiss) { Text(t("Back", "رجوع")) } })
}

@Composable

@Composable
internal fun PriceDialog(title: String, hint: String?, initial: Double?, askNote: Boolean, onDismiss: () -> Unit, onConfirm: (Double, String?) -> Unit) {
    var total by remember { mutableStateOf(initial?.toString() ?: "") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                FormField(total, { total = it }, t("Total price (EGP)", "السعر الإجمالي (جنيه)"), keyboard = KeyboardType.Decimal)
                if (askNote) FormField(note, { note = it }, t("Note (optional)", "ملاحظة (اختياري)"))
            }
        },
        confirmButton = { TextButton(enabled = (total.toDoubleOrNull() ?: 0.0) > 0, onClick = { onConfirm(total.toDouble(), note.ifBlank { null }) }) { Text(t("Send", "إرسال")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Back", "رجوع")) } },
    )
}

@Composable

@Composable
internal fun NumberDialog(title: String, label: String, onDismiss: () -> Unit, signed: Boolean = false, initial: String = "", onConfirm: (Double) -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = { FormField(v, { v = it }, label, keyboard = if (signed) KeyboardType.Number else KeyboardType.Decimal) },
        confirmButton = { TextButton(enabled = v.toDoubleOrNull() != null && v.toDouble() != 0.0, onClick = { onConfirm(v.toDouble()) }) { Text(t("Save", "حفظ")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Back", "رجوع")) } },
    )
}

@Composable
