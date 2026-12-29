package com.app.mealflow.feature.office

import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.OfficeImportEmployeePreview
import com.app.mealflow.core.network.OfficeImportEmployeeRow
import com.app.mealflow.core.network.OfficeImportFileRequest
import com.app.mealflow.core.network.OfficeImportProductPreview
import com.app.mealflow.core.network.OfficeImportProductRow
import com.app.mealflow.core.network.OfficeImportResult
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.toastOf
import com.app.mealflow.core.ui.rememberActions

/**
 * Onboarding by spreadsheet, for the administrator. They pick the file they already have, see exactly what will be
 * created and which rows cannot be read and why, and only then commit. Nothing is written by the preview.
 *
 * Products columns: name, price, category, stock, free. Employees columns: name, email, department.
 */
@Composable
fun OfficeImportScreen(container: AppContainer, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var filename by rememberSaveable { mutableStateOf<String?>(null) }
    var payload by rememberSaveable { mutableStateOf<String?>(null) }
    var productPreview by remember { mutableStateOf<OfficeImportProductPreview?>(null) }
    var employeePreview by remember { mutableStateOf<OfficeImportEmployeePreview?>(null) }
    var result by remember { mutableStateOf<OfficeImportResult?>(null) }
    val actions = rememberActions()
    val toast = toastOf()
    val context = LocalContext.current
    val unreadable = t("The file could not be read.", "الملف مقروءش.")

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "import.xlsx"
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null) { toast(unreadable); return@rememberLauncherForActivityResult }
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        filename = name
        payload = encoded
        productPreview = null
        employeePreview = null
        result = null
        val request = OfficeImportFileRequest(name, encoded)
        if (tab == 0) {
            actions.run { productPreview = container.office.previewProductImport(request) }
        } else {
            actions.run { employeePreview = container.office.previewEmployeeImport(request) }
        }
    }

    ScreenScaffold(title = t("Import from Excel", "استيراد من Excel"), onBack = onBack) { padding ->
        Column(Modifier.padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                listOf(t("Products", "المنتجات"), t("Employees", "الموظفين")).forEachIndexed { i, label ->
                    Tab(selected = tab == i, onClick = { tab = i; result = null }, text = { Text(label) })
                }
            }
            LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                item {
                    SectionCard {
                        Text(
                            if (tab == 0) t("Columns: name, price, category, stock, free (yes/no)", "الأعمدة: الاسم، السعر، القسم، المخزون، مجاني (yes/no)")
                            else t("Columns: name, email, department", "الأعمدة: الاسم، الإيميل، القسم"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        filename?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        OutlinedButton(onClick = { picker.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "text/comma-separated-values", "application/vnd.ms-excel")) }, modifier = Modifier.fillMaxWidth()) {
                            Text(t("Choose the file", "اختار الملف"))
                        }
                    }
                }
                if (tab == 0) {
                    productPreview?.let { preview ->
                        item { SectionTitle(t("Ready ", "جاهز ") + preview.ready.toString() + t(" of ", " من ") + preview.total.toString()) }
                        items(preview.rows) { row -> ProductImportRow(row) }
                        item {
                            Button(
                                enabled = preview.ready > 0 && payload != null,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val request = OfficeImportFileRequest(filename ?: "import.xlsx", payload!!)
                                    actions.run { result = container.office.commitProductImport(request); productPreview = null }
                                },
                            ) { Text(t("Save these products", "احفظ المنتجات دي")) }
                        }
                    }
                } else {
                    employeePreview?.let { preview ->
                        item { SectionTitle(t("Ready ", "جاهز ") + preview.ready.toString() + t(" of ", " من ") + preview.total.toString()) }
                        items(preview.rows) { row -> EmployeeImportRow(row) }
                        item {
                            Button(
                                enabled = preview.ready > 0 && payload != null,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val request = OfficeImportFileRequest(filename ?: "import.xlsx", payload!!)
                                    actions.run { result = container.office.commitEmployeeImport(request); employeePreview = null }
                                },
                            ) { Text(t("Create these employees", "أنشئ الموظفين دول")) }
                        }
                    }
                }
                result?.let { r ->
                    item {
                        SectionCard {
                            LabeledRow(t("Created", "تم إنشاء"), r.created.toString(), emphasized = true)
                            LabeledRow(t("Updated", "تم تحديث"), r.updated.toString())
                            LabeledRow(t("Skipped", "تم تخطي"), r.skipped.toString())
                            r.errors.take(10).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
                if (productPreview == null && employeePreview == null && result == null) {
                    item { EmptyView(t("Choose a file to see what will be created.", "اختار ملف علشان تشوف هيتعمل إيه.")) }
                }
            }
        }
    }
}

@Composable
private fun ProductImportRow(row: OfficeImportProductRow) {
    SectionCard {
        Text(row.name.ifBlank { t("Row ", "صف ") + row.row }, style = MaterialTheme.typography.titleSmall)
        LabeledRow(t("Price", "السعر"), row.price?.let { egp(it) } ?: "—")
        LabeledRow(t("Category", "القسم"), row.category.ifBlank { "—" })
        LabeledRow(t("Stock", "المخزون"), (row.stock ?: 0).toString())
        if (row.free) Text(t("Free - the company covers it", "مجاني - الشركة بتتحملها"), style = MaterialTheme.typography.bodySmall)
        row.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun EmployeeImportRow(row: OfficeImportEmployeeRow) {
    SectionCard {
        Text(row.fullName.ifBlank { t("Row ", "صف ") + row.row }, style = MaterialTheme.typography.titleSmall)
        LabeledRow(t("Email", "الإيميل"), row.email.ifBlank { "—" })
        LabeledRow(t("Department", "القسم"), row.department.ifBlank { "—" })
        row.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}
