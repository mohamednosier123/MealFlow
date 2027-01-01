package com.app.mealflow.feature.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.OrderStatementRowDto
import com.app.mealflow.core.ui.BillRow
import com.app.mealflow.core.ui.PillTabs
import com.app.mealflow.core.ui.SecondaryPill
import com.app.mealflow.core.ui.SoftPill
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatePanel
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.moneyShort
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import java.time.LocalDate
import java.time.ZoneId

/**
 * The employee's statement for restaurant orders: one line per order with what it cost, what the company covered and
 * what he paid himself, plus the three totals for the period. Cancelled, rejected and unfinished orders stay in the
 * list with their state, because a statement that quietly drops the orders that did not complete is not a statement.
 *
 * The period is a choice, not a rule: this month, or the last thirty days.
 */
@Composable
fun OrderStatementDialog(container: AppContainer, onDismiss: () -> Unit) {
    var period by remember { mutableStateOf(0) }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val from = if (period == 0) today.withDayOfMonth(1) else today.minusDays(30)
    val vm = rememberLoader("order-statement-$period") {
        container.orders.statement(from.toString(), today.plusDays(1).toString())
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxWidth(0.94f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column {
                Text(
                    t("My statement", "كشف حسابي"),
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.End) {
                    PillTabs(listOf(t("This month", "الشهر ده"), t("Last 30 days", "آخر ٣٠ يوم")), period, { period = it })
                }
                // A cancelled order is history, not spending: it is out of the list and out of the totals unless the
                // person asks to see it, so adding the column up by eye gives the same answer as the total underneath.
                var showClosed by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), horizontalArrangement = Arrangement.End) {
                    PillTabs(
                        listOf(t("Counted orders", "الطلبات المحسوبة"), t("Everything", "كل الطلبات")),
                        if (showClosed) 1 else 0, { showClosed = it == 1 },
                    )
                }
                StateContent(vm, Modifier.padding(horizontal = 14.dp)) { statement ->
                    if (statement.rows.isEmpty()) {
                        StatePanel(
                            icon = Icons.Outlined.ReceiptLong,
                            title = t("No orders in this period", "مفيش طلبات في الفترة دي"),
                            body = t("Orders appear here as soon as you place one.", "الطلبات هتظهر هنا أول ما تطلب."),
                        )
                    } else Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val shown = if (showClosed) statement.rows else statement.rows.filter { it.status != "CANCELLED" && it.status != "REJECTED" }
                        shown.forEach { row -> StatementRow(row) }
                        if (showClosed && shown.any { it.status == "CANCELLED" || it.status == "REJECTED" }) {
                            Text(
                                t("Cancelled and rejected orders are shown for the record; they are not in the totals below.",
                                  "الطلبات الملغية والمرفوضة ظاهرة للسجل، ومش محسوبة في الإجماليات اللي تحت."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Surface(
                            Modifier.fillMaxWidth().padding(top = 4.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                statement.ordersTotal?.let { BillRow(t("Orders total", "إجمالي الطلبات"), stringResource(R.string.price_egp, moneyShort(it.amount))) }
                                statement.companyTotal?.let { BillRow(t("The company paid", "الشركة دفعت"), stringResource(R.string.price_egp, moneyShort(it.amount))) }
                                statement.employeeTotal?.let { BillRow(t("You paid", "إنت دفعت"), stringResource(R.string.price_egp, moneyShort(it.amount)), emphasized = true) }
                                // These are the period's totals, not the account: saying so keeps them from being read as
                                // the amount the person still owes, which is a different number in the wallet.
                                Text(
                                    t("These totals are for the period above. What you still owe in total is in your wallet.",
                                      "الإجماليات دي للفترة اللي فوق. إجمالي اللي عليك موجود في محفظتك."),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                    }
                }
                Column(Modifier.padding(14.dp)) { SecondaryPill(t("Close", "إغلاق"), onDismiss) }
            }
        }
    }
}

@Composable
internal fun StatementRow(row: OrderStatementRowDto) {
    // The company's allowance arrives as its own line in the same list, so it reads as part of the statement and not as
    // an order the employee placed.
    if (row.type == "COMPANY_SUBSIDY_EXPENSE" || row.type == "ALLOWANCE_APPLIED") { SubsidyExpenseRow(row); return }
    // A line the server labels with a type is not an order, even when this build has never seen that type: it gets its
    // own card with a translated frame, so it can never show up as an order of zero pounds.
    if (!row.type.isNullOrBlank()) { TypedLineRow(row); return }
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(row.vendorName, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
                // A closed order keeps its state on the line: cancelled, rejected, or simply not finished.
                if (row.status.isNotBlank() && row.status !in setOf("DELIVERED", "ACCEPTED", "PREPARING", "READY", "SUBMITTED")) {
                    SoftPill(statusLabel(row.status), MaterialTheme.colorScheme.error)
                }
            }
            if (row.createdAt.isNotBlank()) {
                Text(formatInstant(row.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
            }
            BillRow(t("Order", "الطلب"), stringResource(R.string.price_egp, moneyShort(row.itemsTotal.amount)))
            BillRow(t("Company share", "حصة الشركة"), "- " + stringResource(R.string.price_egp, moneyShort(row.companySubsidy.amount)))
            BillRow(t("You paid", "دفعت"), stringResource(R.string.price_egp, moneyShort(row.employeePays.amount)), emphasized = true)
            // Every line says where its money stands, even when the server recorded no method: a statement with a silent
            // gap reads as "paid" when it is not.
            val closed = row.status in setOf("CANCELLED", "REJECTED")
            val method = row.paymentMethod?.takeIf { it.isNotBlank() }?.let { com.app.mealflow.core.ui.paymentMethodLabel(it) }
            Text(
                when {
                    closed -> t("Payment: the order was called off", "الدفع: الطلب اتلغى")
                    else -> t("Payment: ", "الدفع: ") + (method?.let { it + " · " } ?: "") + com.app.mealflow.core.ui.paymentStateLabel(row.paymentStatus)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (!closed && row.paymentStatus?.uppercase() == "UNPAID") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** The allowance the company covered, in the statement list next to the orders it was counted on. */
@Composable
private fun SubsidyExpenseRow(row: OrderStatementRowDto) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.tx_COMPANY_SUBSIDY_EXPENSE), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End,
                )
                Text(
                    stringResource(R.string.price_egp, moneyShort(row.companySubsidy.amount)),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            val under = listOf(row.vendorName, if (row.createdAt.isNotBlank()) formatInstant(row.createdAt) else "")
                .filter { it.isNotBlank() }.joinToString(" · ")
            if (under.isNotBlank()) {
                Text(under, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** A statement line that carries a type this build has no wording for: named as words, never as a zero-value order. */
@Composable
private fun TypedLineRow(row: OrderStatementRowDto) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    com.app.mealflow.core.ui.unknownCodeLabel(row.type), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End,
                )
                val shown = if (row.companySubsidy.amount.toDoubleOrNull()?.let { it != 0.0 } == true) row.companySubsidy else row.employeePays
                Text(
                    stringResource(R.string.price_egp, moneyShort(shown.amount)),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            val under = listOf(row.vendorName, if (row.createdAt.isNotBlank()) formatInstant(row.createdAt) else "")
                .filter { it.isNotBlank() }.joinToString(" · ")
            if (under.isNotBlank()) {
                Text(under, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
