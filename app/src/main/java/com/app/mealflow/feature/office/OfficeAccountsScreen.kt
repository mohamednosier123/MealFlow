package com.app.mealflow.feature.office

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
import com.app.mealflow.core.network.OfficeAccountRowDto
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.formatDay
import com.app.mealflow.core.ui.numberText
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import java.util.UUID

/**
 * Every employee's pantry account for the administrator: what he owes, what he paid, and a place to record the money
 * when it arrives. Kept separate from the meal wallet, which is the company allowance, and from the office boy's own
 * credit ledger, which is the office boy's money.
 */
@Composable
fun OfficeAccountsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = rememberLoader("office-accounts") { container.office.accounts() }
    var period by rememberSaveable { mutableStateOf("WEEKLY") }
    val settlement = rememberLoader("office-settlement-$period") { container.office.settlements(period) }
    var open by remember { mutableStateOf<OfficeAccountRowDto?>(null) }
    ScreenScaffold(title = t("Pantry accounts", "حسابات المكتب"), onBack = onBack) { padding ->
        LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.padding(padding)) {
            item {
                // The screen opened on numbers with no word about what they are. One line, then the numbers.
                SectionCard(Modifier.fillMaxWidth()) {
                    Text(t("What you do here", "بتعمل إيه هنا"), style = MaterialTheme.typography.titleSmall)
                    Text(
                        t(
                            "The pantry account is money the office paid on someone's behalf. Here you see what each person still owes, and you record the payment when he hands it over.",
                            "حساب المكتب هو فلوس دفعها المكتب عن حد. هنا تشوف كل واحد لسه عليه كام، وتسجّل الدفعة لما يدفعها.",
                        ),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                // What the period came to, before the per-person list: charged, collected, still owed.
                StateContent(settlement) { s ->
                    SectionCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            listOf("WEEKLY" to t("This week", "الأسبوع ده"), "MONTHLY" to t("This month", "الشهر ده")).forEach { (key, label) ->
                                if (key == period) Button(onClick = { period = key }, modifier = Modifier.weight(1f)) { Text(label) }
                                else OutlinedButton(onClick = { period = key }, modifier = Modifier.weight(1f)) { Text(label) }
                            }
                        }
                        Text(dayOr(s.start) + " → " + dayOr(s.end), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LabeledRow(t("Charged", "اتسجل عليه"), egp(s.totalCharged))
                        LabeledRow(t("Collected", "اتحصّل"), egp(s.totalPaid))
                        LabeledRow(t("Still owed", "لسه عليه"), egp(s.totalOutstanding), emphasized = true)
                        // A period with nothing in it says so, instead of three zeros that look like a fault.
                        if (s.totalCharged == 0.0 && s.totalPaid == 0.0) {
                            Text(
                                t("Nothing was bought on the pantry account in this period.", "مفيش مشتريات على حساب المكتب في الفترة دي."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                StateContent(vm) { rows ->
            if (rows.isEmpty()) EmptyView(t("Nobody owes the pantry anything.", "محدش عليه حاجة للمكتب."))
            else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                rows.forEach { row ->
                    SectionCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(numberText(row.fullName), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(egp(row.balance), style = MaterialTheme.typography.titleMedium)
                        }
                        if (row.overdue > 0.0) Text(t("Late ", "متأخر ") + egp(row.overdue), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        // A full button, not a word at the end of the card: this is the one thing to do with an account.
                        OutlinedButton(onClick = { open = row }, modifier = Modifier.fillMaxWidth()) { Text(t("Open the account", "افتح الحساب")) }
                    }
                }
            }
                }
            }
        }
    }
    open?.let { row ->
        AccountDialog(container, row, onDismiss = { open = null }, onPaid = { vm.load() })
    }
}

@Composable
private fun AccountDialog(container: AppContainer, row: OfficeAccountRowDto, onDismiss: () -> Unit, onPaid: () -> Unit) {
    val account = rememberLoader("office-account-${row.employeeId}") { container.office.employeeAccount(row.employeeId) }
    val statement = rememberLoader("office-statement-${row.employeeId}") { container.office.employeeStatement(row.employeeId, "MONTHLY") }
    val actions = rememberActions()
    var amount by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(numberText(row.fullName)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                StateContent(account) { a ->
                    LabeledRow(t("Owed", "عليه"), egp(a.balance), emphasized = true)
                    LabeledRow(t("Paid", "دفع"), egp(a.totalPaid))
                    LabeledRow(t("Purchases", "مشتريات"), egp(a.totalPurchases))
                    LabeledRow(t("Refunded", "مرتجع"), egp(a.totalRefunded))
                    a.creditLimit?.let { LabeledRow(t("Credit limit", "حد الائتمان"), egp(it)) }
                }
                StateContent(statement) { s ->
                    SectionTitle(t("Statement", "كشف الحساب") + " · " + dayOr(s.start) + " → " + dayOr(s.end))
                    LabeledRow(t("Opening", "رصيد أول"), egp(s.openingBalance))
                    LabeledRow(t("Charges", "مستحق"), egp(s.charges))
                    LabeledRow(t("Payments", "مدفوع"), egp(s.payments))
                    LabeledRow(t("Closing", "رصيد آخر"), egp(s.closingBalance), emphasized = true)
                    s.entries.take(20).forEach { e -> LabeledRow((e.memo ?: entryKind(e.kind)) + " · " + dayOr(e.at.take(10)), egp(e.amount)) }
                }
                com.app.mealflow.core.ui.NumberField(amount, { amount = it }, t("Amount received (EGP)", "المبلغ المستلم (جنيه)"))
            }
        },
        confirmButton = {
            TextButton(
                enabled = (amount.toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                    val value = amount.toDouble()
                    actions.run(onSuccess = { amount = ""; account.load(); statement.load(); onPaid() }) {
                        container.office.collect(row.employeeId, value, "CASH", null, UUID.randomUUID().toString())
                    }
                },
            ) { Text(t("Record the payment", "تسجيل الدفعة")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Close", "إغلاق")) } },
    )
}

/** A date the server sends as yyyy-mm-dd, said the way a person reads it. */
private fun dayOr(iso: String): String = try {
    formatDay(java.time.LocalDate.parse(iso.take(10)))
} catch (e: Exception) {
    iso.take(10)
}

/** Ledger kinds come from the server in English; say them in the reader's language. */
@androidx.compose.runtime.Composable
private fun entryKind(kind: String): String = when (kind.uppercase()) {
    "CHARGE" -> t("purchase", "مشتريات")
    "PAYMENT" -> t("payment", "دفعة")
    "REFUND" -> t("refund", "مرتجع")
    else -> kind.lowercase().replace('_', ' ')
}
