package com.app.mealflow.feature.office

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.app.mealflow.AppContainer
import com.app.mealflow.core.ui.HeroCard
import com.app.mealflow.core.ui.ItemCard
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.SoftProgress
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.Stat
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.extra
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.rememberLoader

@Composable
fun OfficeAccountScreen(container: AppContainer, onBack: () -> Unit) {
    var period by rememberSaveable { mutableStateOf("WEEKLY") }
    val account = rememberLoader("office-account") { container.office.account() }
    val statement = rememberLoader("office-statement-$period") { container.office.statement(period) }
    ScreenScaffold(title = t("My account", "حسابي"), onBack = onBack) { padding ->
        StateContent(account, Modifier.padding(padding)) { a ->
            LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                item {
                    HeroCard {
                        Text(t("I owe", "المطلوب مني"), style = MaterialTheme.typography.labelLarge)
                        Text(egp(a.remaining), style = MaterialTheme.typography.displaySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            Stat(t("Purchases", "المشتريات"), egp(a.totalPurchases), Modifier.weight(1f), labelLines = 2)
                            Stat(t("Paid", "المدفوع"), egp(a.totalPaid), Modifier.weight(1f), labelLines = 2)
                            Stat(t("Overdue", "متأخر"), egp(a.overdue), Modifier.weight(1f), labelLines = 2, valueColor = if (a.overdue > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        a.creditLimit?.let { limit ->
                            LabeledRow(t("Credit limit", "حد الائتمان"), egp(limit))
                            SoftProgress((a.exposure / limit).toFloat().coerceIn(0f, 1f), color = if (a.exposure >= limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                            Text(t("Available: ", "المتاح: ") + egp(a.availableCredit), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        FilterChip(selected = period == "WEEKLY", onClick = { period = "WEEKLY" }, label = { Text(t("Weekly statement", "كشف أسبوعي")) })
                        FilterChip(selected = period == "MONTHLY", onClick = { period = "MONTHLY" }, label = { Text(t("Monthly statement", "كشف شهري")) })
                    }
                }
                item {
                    StateContentInline(statement) { s ->
                        SectionCard {
                            Text(officeDay(s.start) + " → " + officeDay(s.end), style = MaterialTheme.typography.titleSmall)
                            LabeledRow(t("Opening balance", "الرصيد الافتتاحي"), egp(s.openingBalance))
                            LabeledRow(t("Purchases", "المشتريات"), egp(s.charges))
                            LabeledRow(t("Payments", "المدفوعات"), egp(s.payments))
                            if (s.refunds > 0) LabeledRow(t("Refunds", "المرتجعات"), egp(s.refunds))
                            LabeledRow(t("Closing balance", "الرصيد الختامي"), egp(s.closingBalance), emphasized = true)
                        }
                        SectionTitle(t("Transactions", "الحركات"))
                        if (s.entries.isEmpty()) Text(t("No transactions in this period.", "مفيش حركات في الفترة دي."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        s.entries.forEach { e ->
                            ItemCard {
                                Column(Modifier.weight(1f)) {
                                    Text(entryLabel(e.kind), style = MaterialTheme.typography.titleSmall)
                                    Text(formatInstant(e.at) + (e.memo?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text((if (e.amount > 0) "+" else "") + egp(e.amount), style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false,
                                    color = if (e.amount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.extra.success)
                            }
                        }
                    }
                }
            }
        }
    }
}
