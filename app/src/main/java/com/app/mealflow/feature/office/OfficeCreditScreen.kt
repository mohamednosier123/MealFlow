package com.app.mealflow.feature.office

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.OfficeCreditDto
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.HeroCard
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.Stat
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.extra
import com.app.mealflow.core.ui.formatDay
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import java.time.LocalDate

/**
 * What the employee owes the office boy, in one place: the things he took from the pantry list and the things he asked
 * the office to buy for him. The two are the same debt, with the same money and the same states; the only difference the
 * screen shows is where the line came from.
 */
@Composable
fun OfficeCreditScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = rememberLoader("office-credit") { container.office.myCredit() }
    val actions = rememberActions()
    var refunding by remember { mutableStateOf<OfficeCreditDto?>(null) }
    ScreenScaffold(title = t("Your account with the office boy", "حسابك مع الأوفيس بوي"), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { credit ->
            val rows = credit.rows
            // One source for the number and the list: what is still owed is what the rows say, so the screen can never
            // show an amount and an empty list at the same time.
            val owed = rows.filter { it.status == "DUE" }.sumOf { it.amount }
            val stillToPay = if (rows.isEmpty()) credit.outstanding else owed
            val paid = rows.filter { it.status == "PAID" }.sumOf { it.amount }
            val late = rows.filter { it.overdue }.sumOf { it.amount }
            LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                item {
                    HeroCard {
                        Text(t("Still to pay", "لسه عليك"), style = MaterialTheme.typography.labelLarge)
                        Text(egp(stillToPay), style = MaterialTheme.typography.displaySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            Stat(t("Paid", "اتسدد"), egp(paid), Modifier.weight(1f), labelLines = 2)
                            Stat(
                                t("Late", "متأخر"), egp(late), Modifier.weight(1f), labelLines = 2,
                                valueColor = if (late > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        // Money the office boy handed back for items that went back: his debt to me, not part of what I owe.
                        if (credit.refundedToMe > 0.0) {
                            Text(t("Came back to you: ", "اترجّعلك: ") + egp(credit.refundedToMe), style = MaterialTheme.typography.bodySmall)
                        }
                        credit.nextDueDate?.let { due ->
                            Text(t("Nearest due date: ", "أقرب استحقاق: ") + dayLabel(due), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    // One sentence about what this debt is, because it is not the company tab and mixing the two is easy.
                    SectionCard(Modifier.fillMaxWidth()) {
                        Text(
                            t(
                                "This is money you owe the office boy, not the company. Anything you take from the pantry list and anything you ask him to buy for you are both here.",
                                "دي فلوس للأوفيس بوي، مش للشركة. أي حاجة تاخدها من قايمة المكتب أو تطلبها منه تكون هنا.",
                            ),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (rows.isEmpty() && stillToPay <= 0.0) {
                    item { EmptyView(t("Nothing is owed to the office boy.", "مفيش حاجة عليك للأوفيس بوي.")) }
                } else if (rows.isEmpty()) {
                    // The amount is real but the lines did not arrive: say so instead of claiming the opposite of the number.
                    item {
                        SectionCard(Modifier.fillMaxWidth()) {
                            Text(
                                t("The details of what you owe did not load. Try again in a moment.", "تفاصيل اللي عليك ماجاتش. جرّب تاني بعد شوية."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                } else {
                    items(rows, key = { it.id }) { row -> CreditLine(row, onRefund = if (row.refundDue) ({ refunding = row }) else null) }
                }
            }
            refunding?.let { row ->
                RefundDialog(
                    row = row,
                    onDismiss = { refunding = null },
                    onConfirm = { reason ->
                        refunding = null
                        actions.run(onSuccess = vm::load) { container.office.refundCredit(row.id, reason) }
                    },
                )
            }
        }
    }
}

/**
 * One line: what it was, where it came from, what it cost, and whether it is still owed. When the money was taken and the
 * thing it was for was then cancelled, the line carries the one thing he still has to do: say he got his money back.
 */
@Composable
private fun CreditLine(row: OfficeCreditDto, onRefund: (() -> Unit)? = null) {
    SectionCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.title?.takeIf { it.isNotBlank() } ?: t("Office item", "حاجة من المكتب"), style = MaterialTheme.typography.titleSmall)
                // The only difference between the two kinds: where the thing came from.
                Text(sourceLabel(row.source), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusChip(
                when {
                    row.status == "REFUNDED" -> t("Money back", "فلوسك رجعت")
                    row.refundDue -> t("Waiting for your money", "مستني فلوسك")
                    row.status == "PAID" -> t("Paid", "متسدد")
                    row.overdue -> t("Late", "متأخر")
                    else -> t("Still to pay", "لسه")
                },
                when {
                    row.status == "REFUNDED" -> MaterialTheme.extra.success
                    row.refundDue -> MaterialTheme.colorScheme.error
                    row.status == "PAID" -> MaterialTheme.extra.success
                    row.overdue -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.extra.warning
                },
            )
        }
        LabeledRow(t("Amount", "المبلغ"), egp(row.amount), emphasized = true)
        if (row.status != "PAID") row.dueDate?.let { LabeledRow(t("Due", "الاستحقاق"), dayLabel(it)) }
        if (row.status == "PAID") row.paidAt?.let { LabeledRow(t("Received", "اتسدد في"), com.app.mealflow.core.ui.formatInstant(it)) }
        if (row.status == "REFUNDED") {
            row.refundedAt?.let { LabeledRow(t("Money came back", "فلوسك رجعت في"), com.app.mealflow.core.ui.formatInstant(it)) }
            row.refundReason?.takeIf { it.isNotBlank() }?.let { LabeledRow(t("Why", "السبب"), it) }
        }
        // The request was cancelled after he paid cash: the money is with the office boy, and the person who handed it
        // over is the one who says he got it back.
        if (onRefund != null) {
            Text(
                t(
                    "This request was cancelled after you paid. When he gives you the money back, say so here.",
                    "الطلب اتلغى بعد ما دفعت. لما يرجّعلك الفلوس، أكد هنا.",
                ),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onRefund) { Text(t("I got my money back from the office boy", "استلمت فلوسي من الأوفيس بوي")) }
        }
    }
}

/**
 * Saying the money came back is a fact about his own pocket, so he says it, and the amount and the person are on the
 * screen before he does. The reason is his to add, not required: the record keeps the time and who confirmed it.
 */
@Composable
internal fun RefundDialog(row: OfficeCreditDto, onDismiss: () -> Unit, onConfirm: (String?) -> Unit) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Did you get your money back?", "استلمت فلوسك؟")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    t(
                        "You paid " + egp(row.amount) + " to " + (row.providerName.ifBlank { "the office boy" }) + " for " + (row.title ?: "this item") + ", and it was cancelled. Confirming records the money as returned to you, and it leaves what you owe him.",
                        "إنت دفعت " + egp(row.amount) + " لـ" + (row.providerName.ifBlank { "الأوفيس بوي" }) + " مقابل " + (row.title ?: "الحاجة دي") + "، والطلب اتلغى. لما تأكد، الفلوس بتتسجل إنها رجعتلك، وبتنزل من اللي عليك.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                FormField(note, { note = it }, t("Anything to add? (optional)", "حاجة تحب تضيفها؟ (اختياري)"))
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(note.trim().ifBlank { null }) }) { Text(t("Yes, I got it", "أيوه استلمتها")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Back", "رجوع")) } },
    )
}

@Composable
private fun sourceLabel(source: String): String = when (source.uppercase()) {
    "REQUEST" -> t("A special request", "طلب خاص")
    else -> t("From the list", "من القايمة")
}

/** The server sends the day as yyyy-mm-dd; the screen says it the way a person reads it. */
private fun dayLabel(iso: String): String = try {
    formatDay(LocalDate.parse(iso.take(10)))
} catch (e: Exception) {
    iso.take(10)
}
