package com.app.mealflow.feature.supplies

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.userMessage
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.core.ui.egp
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.tx
import com.app.mealflow.core.ui.toastOf
import kotlinx.coroutines.launch

/**
 * Recording what the company bought from a supplier of office stock: tea, sugar, paper, a one-off errand. It asks for two
 * facts - who it was bought from and how much - because a purchase nobody can enter is a purchase nobody settles. What
 * was bought is optional, and the date is today unless the supplier says otherwise.
 *
 * <p>The supplier himself records the same thing without choosing a supplier: the server knows which supplier his
 * account manages, so he cannot bill the company for somebody else's stock.
 */
@Composable
fun SuppliesPurchaseDialog(container: AppContainer, fixedSupplierName: String? = null, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val actions = rememberActions()
    val toast = toastOf()
    val scope = rememberCoroutineScope()
    var vendorId by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var item by rememberSaveable { mutableStateOf("") }
    var refusal by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    // The supplier list is only read when the company's side opens the dialog; a supplier already knows who he is.
    val vendorsVm = if (fixedSupplierName == null) rememberLoader("supplies-vendors") { container.catalog.vendors() } else null
    val amountValue = amount.toBigDecimalOrNull()
    val canSave = !saving && amountValue != null && amountValue.signum() > 0 && (fixedSupplierName != null || vendorId.isNotBlank())

    fun save() {
        refusal = null
        saving = true
        scope.launch {
            val failure = actions.attempt {
                if (fixedSupplierName != null) container.office.recordMySuppliesPurchase(amount, item.takeIf { it.isNotBlank() })
                else container.office.recordSuppliesPurchase(vendorId, amount, item.takeIf { it.isNotBlank() })
            }
            saving = false
            if (failure == null) {
                toast(tx("Purchase recorded", "الشراء اتسجّل"))
                onSaved()
                onDismiss()
            } else refusal = failure
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Record an office purchase", "سجّل شراء مستلزمات")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (fixedSupplierName != null) {
                    Text(fixedSupplierName, style = MaterialTheme.typography.titleSmall)
                } else vendorsVm?.let { vm ->
                    val state by vm.state.collectAsStateWithLifecycle()
                    Text(t("Supplier", "المورد"), style = MaterialTheme.typography.labelLarge)
                    when (val st = state) {
                        UiState.Loading -> CircularProgressIndicator()
                        is UiState.Error -> Text(st.error.userMessage(androidx.compose.ui.platform.LocalContext.current), color = MaterialTheme.colorScheme.error)
                        is UiState.Success -> {
                            val suppliers = st.data.filter { it.type.equals("SUPPLIES", true) }
                            if (suppliers.isEmpty())
                                Text(t("No supplier of office stock is registered yet.", "مفيش مورد مستلزمات مسجّل لسه."), style = MaterialTheme.typography.bodySmall)
                            suppliers.forEach { v ->
                                Row(Modifier.fillMaxWidth().clickable { vendorId = v.id }, verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = vendorId == v.id, onClick = { vendorId = v.id })
                                    Text(v.name)
                                }
                            }
                        }
                    }
                }
                FormField(amount, { amount = it }, t("Amount", "المبلغ"), keyboard = KeyboardType.Decimal)
                FormField(item, { item = it }, t("What was bought (optional)", "اتشرى إيه (اختياري)"))
                refusal?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(enabled = canSave, onClick = { save() }) { Text(t("Save", "حفظ")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "إلغاء")) } },
    )
}

/**
 * What the supplier delivered, on his own home screen. It is shown only to an account that manages a supplier of office
 * stock: anybody else gets a refusal from the server, which this card reads as "not your screen" and stays away.
 */
@Composable
fun SupplierSuppliesCard(container: AppContainer) {
    val vm = rememberLoader("supplies-mine") { container.office.mySuppliesPurchases() }
    val state by vm.state.collectAsStateWithLifecycle()
    val purchases = when (val st = state) {
        is UiState.Success -> st.data
        else -> null
    } ?: return
    var recording by remember { mutableStateOf(false) }
    val supplierName = purchases.firstOrNull()?.vendorName

    SectionCard {
        Text(t("Office supplies", "مستلزمات المكتب"), style = MaterialTheme.typography.titleMedium)
        Text(supplierName ?: t("What you delivered", "اللي وردته"), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        if (purchases.isEmpty()) {
            Text(t("Nothing recorded yet.", "مفيش حاجة مسجّلة لسه."), style = MaterialTheme.typography.bodySmall)
        }
        purchases.take(3).forEach { p ->
            LabeledRow(p.item ?: t("Purchase", "شراء"), egp(p.amount.toString()) + (if (p.settled) " · " + t("settled", "اتسوّت") else ""))
        }
        Button(onClick = { recording = true }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(t("Record what I delivered", "سجّل توريد"))
        }
    }
    if (recording) {
        SuppliesPurchaseDialog(
            container,
            fixedSupplierName = supplierName ?: t("Your supplier account", "حسابك كمورد"),
            onDismiss = { recording = false },
            onSaved = { vm.load() },
        )
    }
}
