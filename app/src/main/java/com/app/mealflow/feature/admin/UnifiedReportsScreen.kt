package com.app.mealflow.feature.admin

import com.app.mealflow.core.ui.localizedName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.UnifiedReportRowDto
import com.app.mealflow.core.ui.DateField
import com.app.mealflow.core.ui.Divider
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.egp
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import java.time.LocalDate

/**
 * One table for every service: what each employee spent on restaurants, the buffet and the office pantry, how much of
 * the allowance went with it, and what he still owes. The totals on top are the company's own reading of the same
 * period, so the numbers on this screen always reconcile with the wallet.
 */
@Composable
fun UnifiedReportsScreen(container: AppContainer, onBack: () -> Unit) {
    var from by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var to by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val vm = rememberLoader("unified-report") { container.reporting.unified(from, to) }
    // A new range is a new question: ask it again instead of showing yesterday's answer under today's dates.
    LaunchedEffect(from, to) { vm.load() }

    ScreenScaffold(title = stringResource(R.string.admin_unified_reports), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { r ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    SectionCard {
                        DateField(from, { from = it }, t("From", "من تاريخ"))
                        DateField(to, { to = it }, t("To", "إلى تاريخ"))
                    }
                }
                item {
                    SectionCard {
                        Text(t("Totals", "الإجمالي"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        // The company's share is inside this number: it is what the period cost, not what the employees paid.
                        LabeledRow(t("Consumption, company's share included", "الاستهلاك شامل نصيب الشركة"), egp(r.totals.consumption.toString()), emphasized = true)
                        LabeledRow(t("Allowance used", "البدل المستخدم"), egp(r.totals.allowances.toString()))
                        // A balance, not a figure for the period: the dates above narrow what was spent, not what is owed.
                        LabeledRow(t("Currently owed by employees", "المستحق الحالي على الموظفين"), egp(r.totals.owedByEmployees.toString()), emphasized = true)
                        Text(
                            t("What is owed is the balance now, not for the chosen period; the dates above narrow the spending.",
                              "المستحق رقم حالي مش مربوط بالفترة المختارة؛ الفترة فوق بتحدد المصروف بس."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (r.totals.owedToOfficeBoy != 0.0) {
                            LabeledRow(t("Between employees and the office boy", "بين الموظفين والأوفيس بوي"), egp(r.totals.owedToOfficeBoy.toString()))
                            Text(
                                t("His own money, not the company's, so it is not part of the figure above.",
                                  "دي فلوسه هو مش فلوس الشركة، فمش داخلة في الرقم اللي فوق."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Divider()
                        LabeledRow(t("Restaurants", "المطاعم"), egp(r.totals.restaurantsSpent.toString()))
                        LabeledRow(t("Buffet", "البوفيه"), egp(r.totals.buffetSpent.toString()))
                        LabeledRow(t("Office pantry", "الأوفيس"), egp(r.totals.officeSpent.toString()))
                    }
                }
                item { SectionTitle(t("Per employee", "لكل موظف")) }
                if (r.rows.isEmpty()) {
                    item { Text(t("Nobody spent anything in this period.", "محدش صرف حاجة في الفترة دي."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(r.rows, key = { it.employeeId }) { row -> EmployeeRow(row) }
                item { DownloadCard(container, from, to) }
            }
        }
    }
}

/** The same table as a spreadsheet, for the person who has to send it on. */
@Composable
private fun DownloadCard(container: AppContainer, from: String, to: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val toast = com.app.mealflow.core.ui.toastOf()
    var busy by remember { androidx.compose.runtime.mutableStateOf(false) }
    val failedText = t("The file could not be downloaded.", "الملف ما اتنزّلش.")
    SectionCard {
        androidx.compose.material3.OutlinedButton(
            enabled = !busy, modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (busy) return@OutlinedButton
                busy = true
                scope.launch {
                    val outcome = runCatching { container.exports.download(com.app.mealflow.core.data.ExportFormat.UNIFIED_XLSX, from, to) }
                    busy = false
                    outcome.onSuccess { file ->
                        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = com.app.mealflow.core.data.ExportFormat.UNIFIED_XLSX.mime
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(android.content.Intent.createChooser(send, null))
                    }.onFailure { toast(failedText) }
                }
            },
        ) { Text(if (busy) t("Preparing the file…", "بيتجهّز…") else t("Download the table (Excel)", "نزّل الجدول (Excel)")) }
    }
}

/** What a person owes, or what is owed back to them: the sign is said in words, not printed as a minus. */
@Composable
private fun owedPhrase(value: Double): String {
    val shown = egp(kotlin.math.abs(value).toString())
    return if (value < 0) t("owes them ", "ليه ") + shown else t("owes ", "عليه ") + shown
}

@Composable
private fun EmployeeRow(row: UnifiedReportRowDto) {
    SectionCard {
        Text(row.employee.localizedName(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        // A service nobody used stays off the card; a zero line is noise, not information. Every owed figure is said as
        // what it is - owed by the person, or owed back to them - so no column ever shows a minus sign.
        if (row.restaurantsSpent > 0.0 || row.restaurantsOwed != 0.0) {
            LabeledRow(t("Restaurants", "المطاعم"), egp(row.restaurantsSpent.toString()) + " · " + owedPhrase(row.restaurantsOwed))
        }
        if (row.buffetSpent > 0.0 || row.buffetOwed != 0.0) {
            LabeledRow(t("Buffet", "البوفيه"), egp(row.buffetSpent.toString()) + " · " + owedPhrase(row.buffetOwed))
        }
        if (row.officeSpent > 0.0 || row.officeOwed != 0.0) {
            LabeledRow(t("Office pantry", "الأوفيس"), egp(row.officeSpent.toString()) + " · " + owedPhrase(row.officeOwed))
        }
        if (row.groupOwed != 0.0) LabeledRow(t("Group orders", "طلبات جماعية"), owedPhrase(row.groupOwed))
        if (row.otherOwed != 0.0) LabeledRow(t("Adjustments", "تسويات"), owedPhrase(row.otherOwed))
        if (row.allowanceUsed > 0.0) LabeledRow(t("Allowance used", "البدل المستخدم"), egp(row.allowanceUsed.toString()))
        Divider()
        LabeledRow(t("Currently owed", "المستحق الحالي"), owedPhrase(row.totalOwed), emphasized = true)
        if (row.officeBoyOwed != 0.0) LabeledRow(t("Owed to the office boy", "للأوفيس بوي"), owedPhrase(row.officeBoyOwed))
    }
}
