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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.mealflow.R
import com.app.mealflow.core.network.OrderDto
import com.app.mealflow.core.network.OrderLineRequest
import com.app.mealflow.core.ui.PrimaryPill
import com.app.mealflow.core.ui.QuantityStepper
import com.app.mealflow.core.ui.moneyShort
import com.app.mealflow.core.ui.t

/**
 * Changing an order before its cutoff: the lines it already has, with a quantity control on each. A line taken to zero
 * is dropped. The server re-prices the order and refuses anything past the cutoff, so this dialog never decides the
 * price or the right to change; it only shows what the person is asking for.
 *
 * Adding a dish that is not already on the order belongs on the menu, not here, so this dialog says so instead of
 * pretending to be a second cart.
 */
@Composable
fun OrderEditDialog(
    order: OrderDto,
    onDismiss: () -> Unit,
    onSave: (lines: List<OrderLineRequest>) -> Unit,
) {
    val quantities = remember(order.id) {
        mutableStateMapOf<String, Int>().apply {
            order.lines.forEach { line -> put(line.itemId + line.optionIds.joinToString(","), line.quantity) }
        }
    }
    val changed = order.lines.any { line -> (quantities[line.itemId + line.optionIds.joinToString(",")] ?: 0) != line.quantity }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxWidth(0.94f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column {
                Text(
                    t("Change this order", "عدّل الطلب ده"),
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                )
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    order.lines.forEach { line ->
                        val key = line.itemId + line.optionIds.joinToString(",")
                        val quantity = quantities[key] ?: line.quantity
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text(line.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
                                    line.options?.takeIf { it.isNotBlank() }?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
                                    }
                                    Text(
                                        stringResource(R.string.price_egp, moneyShort(line.unitPrice.amount)),
                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                                    )
                                }
                                QuantityStepper(
                                    quantity,
                                    onAdd = { quantities[key] = quantity + 1 },
                                    onRemove = { quantities[key] = (quantity - 1).coerceAtLeast(0) },
                                )
                            }
                        }
                    }
                    Text(
                        t("To add a dish that is not here, cancel this order and place a new one.", "لو عايز تضيف صنف مش موجود هنا، الغي الطلب واطلب من جديد."),
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End,
                    )
                }
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryPill(
                        t("Save the change", "احفظ التعديل"),
                        enabled = changed,
                        onClick = {
                            val lines = order.lines.mapNotNull { line ->
                                val key = line.itemId + line.optionIds.joinToString(",")
                                val quantity = quantities[key] ?: 0
                                if (quantity > 0) OrderLineRequest(line.itemId, quantity, line.optionIds) else null
                            }
                            onSave(lines)
                        },
                    )
                    com.app.mealflow.core.ui.SecondaryPill(t("Cancel", "إلغاء"), onDismiss)
                }
            }
        }
    }
}
