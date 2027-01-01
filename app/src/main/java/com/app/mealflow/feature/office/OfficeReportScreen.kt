package com.app.mealflow.feature.office

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.formatDay
import com.app.mealflow.core.ui.numberText
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.tx
import java.time.LocalDate

/**
 * What the company spent on the pantry and where it went, for the owner and the accountant: the numbers the backend
 * already keeps, on one screen, with the period they cover written at the top so a number is never read without it.
 */
@Composable
fun OfficeReportScreen(container: AppContainer, onBack: () -> Unit) {
    var period by rememberSaveable { mutableStateOf("30") }
    val today = LocalDate.now()
    val from = when (period) {
        "month" -> today.withDayOfMonth(1)
        else -> today.minusDays(29)
    }
    val vm = rememberLoader("office-report-$period") { container.office.report(from.toString(), today.toString()) }
    ScreenScaffold(title = t("Pantry report", "تقرير المكتب"), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { report ->
            LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        FilterChip(selected = period == "30", onClick = { period = "30" }, label = { Text(t("Last 30 days", "آخر ٣٠ يوم")) })
                        FilterChip(selected = period == "month", onClick = { period = "month" }, label = { Text(t("This month", "الشهر ده")) })
                    }
                    // The period is read as a date, not as a database value: same digits and month names as the rest of the app.
                    Text(t("From ", "من ") + reportDay(report.from) + t(" to ", " إلى ") + reportDay(report.to), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    SectionCard {
                        LabeledRow(t("Pantry spend", "مصروف المكتب"), egp(report.salesByDay.sumOf { it.sales }), emphasized = true)
                        LabeledRow(t("Orders", "الطلبات"), numberText(report.salesByDay.sumOf { it.orders }.toString()))
                        LabeledRow(t("Collected", "المحصّل"), egp(report.collections.sumOf { it.collected }))
                        LabeledRow(t("Owed by employees", "على الموظفين"), egp(report.outstandingBalances.sumOf { it.balance }))
                    }
                }
                if (report.salesByCategory.isNotEmpty()) {
                    item { SectionTitle(t("By category", "حسب القسم")) }
                    items(report.salesByCategory) { row -> SectionCard { LabeledRow(row.category + " · " + numberText(row.quantity.toString()), egp(row.sales)) } }
                }
                if (report.topProducts.isNotEmpty()) {
                    item { SectionTitle(t("Top products", "أكثر المنتجات")) }
                    items(report.topProducts) { row -> SectionCard { LabeledRow(row.product + " · " + numberText(row.quantity.toString()), egp(row.sales)) } }
                }
                if (report.providers.isNotEmpty()) {
                    // What the company pays for, not what the office boy earns: the things it gives away that he handed
                    // over, and what employees took on the company's tab. His own trading and his cash are his business.
                    item { SectionTitle(t("What the company pays through the office boy", "اللي الشركة بتدفعه عن طريق الأوفيس بوي")) }
                    items(report.providers) { p ->
                        SectionCard {
                            Text(p.fullName, style = MaterialTheme.typography.titleSmall)
                            LabeledRow(t("Company items handed over", "حاجات الشركة اللي اتسلمت"), numberText(p.companyFreeItems.toString()))
                            LabeledRow(t("On the company's tab", "آجل على الشركة"), egp(p.companyDeferred), emphasized = true)
                            LabeledRow(t("Orders completed", "طلبات مكتملة"), numberText(p.completed.toString()))
                            p.avgPrepMinutes?.let { LabeledRow(t("Average prep", "متوسط التجهيز"), "%.0f".format(it) + " " + t("min", "دقيقة")) }
                        }
                    }
                }
                if (report.lowStock.isNotEmpty()) {
                    item { SectionTitle(t("Low stock", "المخزون قرب يخلص")) }
                    items(report.lowStock) { row ->
                        SectionCard { LabeledRow(row.product, numberText(row.stockQty.toString()) + " / " + numberText(row.minStock.toString())) }
                    }
                }
                item {
                    // the accountant wants a file, not a screen: the same rows, as CSV, straight to mail or Drive
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val chooserTitle = t("Export the report", "تصدير التقرير")
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            // The file says the same words as the screen: Arabic headings and Arabic dates, so the accountant
                            // reads one report and not two languages.
                            val csv = buildString {
                                append(tx("Section,Item,Detail,Count,Amount", "القسم,البند,البيان,العدد,المبلغ")).append('\n')
                                report.salesByDay.forEach { append(tx("Day", "يوم")).append(',').append(reportDay(it.day)).append(",,").append(it.orders).append(',').append(it.sales).append('\n') }
                                report.salesByCategory.forEach { append(tx("Category", "قسم")).append(",\"").append(it.category).append("\",,").append(it.quantity).append(',').append(it.sales).append('\n') }
                                report.topProducts.forEach { append(tx("Product", "منتج")).append(",\"").append(it.product).append("\",,").append(it.quantity).append(',').append(it.sales).append('\n') }
                                report.lowStock.forEach { append(tx("Low stock", "مخزون قليل")).append(",\"").append(it.product).append("\",,").append(it.stockQty).append(',').append(it.minStock).append('\n') }
                                report.outstandingBalances.forEach { append(tx("Owed", "مستحق")).append(",\"").append(it.fullName).append("\",,,").append(it.balance).append('\n') }
                                report.collections.forEach { append(tx("Collected", "محصّل")).append(',').append(reportDay(it.day)).append(",,").append(it.payments).append(',').append(it.collected).append('\n') }
                                report.providers.forEach { append(tx("Office boy", "مسؤول المكتب")).append(",\"").append(it.fullName).append("\",").append(tx("Company items", "حاجات الشركة")).append(',').append(it.companyFreeItems).append(',').append(it.companyDeferred).append('\n') }
                            }
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(android.content.Intent.EXTRA_SUBJECT, tx("Pantry report", "تقرير المكتب") + " " + reportDay(report.from) + " - " + reportDay(report.to))
                                putExtra(android.content.Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(android.content.Intent.createChooser(send, chooserTitle))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(t("Export as a file", "تصدير كملف")) }
                }
                item {
                    SectionTitle(t("Product requests", "طلبات المنتجات"))
                    SectionCard {
                        LabeledRow(t("Total", "الإجمالي"), numberText(report.requests.total.toString()))
                        LabeledRow(t("Delivered", "تم التسليم"), numberText(report.requests.delivered.toString()))
                        LabeledRow(t("Open", "مفتوح"), numberText(report.requests.open.toString()))
                        report.requests.fulfilmentRate?.let { LabeledRow(t("Fulfilment", "نسبة التنفيذ"), "%.0f".format(it * 100) + "%") }
                    }
                }
                if (report.salesByDay.isEmpty() && report.salesByCategory.isEmpty()) {
                    item { EmptyView(t("No pantry activity in this period.", "مفيش حركة مكتب في الفترة دي.")) }
                }
            }
        }
    }
}

/** A day the server sends as yyyy-mm-dd, said the way the rest of the app says it. */
private fun reportDay(iso: String): String = try {
    formatDay(LocalDate.parse(iso.take(10)))
} catch (e: Exception) {
    iso.take(10)
}
