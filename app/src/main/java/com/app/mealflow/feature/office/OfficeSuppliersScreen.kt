package com.app.mealflow.feature.office

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.app.mealflow.AppContainer
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.tx
import java.time.LocalDate

/**
 * The office boy's own suppliers, kept as simple as he needs: who he owes, how much, and when he settles next.
 *
 * <p>His money, not the company's: a purchase he made with his own cash is a debt to the supplier, and a payment closes
 * part of it. Nothing here is a company expense, and nothing here reaches the company's books.
 */
@Composable
internal fun ProviderSuppliersTab(container: AppContainer) {
    val vm = rememberLoader("office-suppliers") { container.office.supplierAccounts() }
    val vendors = rememberLoader("supplier-vendors") { container.catalog.vendors() }
    val actions = rememberActions()
    var adding by rememberSaveable { mutableStateOf<String?>(null) }
    var item by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var reference by rememberSaveable { mutableStateOf("") }

    StateContent(vm) { accounts ->
        Column(Modifier.fillMaxWidth()) {
            val suppliers = (vendors.state.collectAsStateWithLifecycle().value as? com.app.mealflow.core.ui.UiState.Success)?.data.orEmpty()
                .filter { it.type == "SUPPLIES" }
            if (suppliers.isNotEmpty()) {
                Text(t("Buy from a supplier", "اشتري من مورد"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(Spacing.md))
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    suppliers.take(3).forEach { v ->
                        OutlinedButton(onClick = { adding = v.id; item = ""; amount = ""; reference = "" }) { Text(v.name) }
                    }
                }
            }
            if (adding != null) {
                SectionCard(Modifier.padding(Spacing.md)) {
                    FormField(item, { item = it }, t("What you bought", "اشتريت إيه"))
                    FormField(amount, { amount = it }, t("How much", "بكام"))
                    FormField(reference, { reference = it }, t("Reference (optional)", "مرجع (اختياري)"))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Button(enabled = item.isNotBlank() && amount.toDoubleOrNull() != null, onClick = {
                            val value = amount.toDoubleOrNull() ?: return@Button
                            val today = LocalDate.now().toString()
                            actions.run(onSuccess = { adding = null; vm.load() }) {
                                container.office.addSupplierPurchase(adding!!, item, value, today)
                            }
                        }) { Text(t("Record the purchase", "سجّل الشراء")) }
                        OutlinedButton(enabled = amount.toDoubleOrNull() != null, onClick = {
                            val value = amount.toDoubleOrNull() ?: return@OutlinedButton
                            actions.run(onSuccess = { adding = null; vm.load() }) {
                                container.office.addSupplierPayment(adding!!, value, LocalDate.now().toString(), reference.ifBlank { null })
                            }
                        }) { Text(t("I paid him", "سدّدت له")) }
                    }
                }
            }
            if (accounts.isEmpty()) EmptyView(t("No supplier yet. Record a purchase to start.", "مفيش موردين لسه. سجّل شراء تبدأ."))
            else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(accounts, key = { it.id }) { a ->
                    SectionCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(a.supplierName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(egp(a.owed.toString()), style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            a.nextSettlement?.let { t("Next settlement: $it", "التسوية الجاية: $it") } ?: t("No settlement day set", "مفيش يوم تسوية"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            listOf("WEEKLY" to t("Weekly", "أسبوعي"), "BIWEEKLY" to t("Every two weeks", "كل أسبوعين"), "MONTHLY" to t("Monthly", "شهري"))
                                .forEach { (code, label) ->
                                    FilterChip(selected = a.cycle == code, onClick = {
                                        actions.run(onSuccess = { vm.load() }) { container.office.setSupplierTerms(a.vendorId ?: "", code) }
                                    }, label = { Text(label) })
                                }
                        }
                    }
                }
            }
        }
    }
}
