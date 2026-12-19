package com.app.mealflow.feature.restaurants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.mealflow.R
import com.app.mealflow.core.network.MenuItemDto
import com.app.mealflow.core.network.OptionGroupDto
import com.app.mealflow.core.ui.label

/**
 * Sizes, add-ons and choices for one item. The price differences shown are the server's; the app never adds them up,
 * the cart quote asks the server for the exact total.
 */
@Composable
fun OptionsDialog(item: MenuItemDto, groups: List<OptionGroupDto>, onDismiss: () -> Unit, onConfirm: (optionIds: List<String>, label: String) -> Unit) {
    var selected by remember { mutableStateOf(setOf<String>()) }

    fun countIn(g: OptionGroupDto) = g.options.count { it.id in selected }
    fun minOf(g: OptionGroupDto) = if (g.required) maxOf(1, g.minSelect) else g.minSelect
    fun maxOf(g: OptionGroupDto) = if (g.multi) g.maxSelect else 1
    val valid = groups.all { countIn(it) >= minOf(it) && countIn(it) <= maxOf(it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                groups.forEach { g ->
                    Column {
                        Text(g.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        val hint = when {
                            g.multi -> stringResource(R.string.option_choose_up_to, maxOf(g))
                            g.required -> stringResource(R.string.option_required)
                            else -> null
                        }
                        hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        g.options.forEach { o ->
                            val checked = o.id in selected
                            val canPick = o.available && (checked || !g.multi || countIn(g) < maxOf(g))
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                val toggle = {
                                    selected = when {
                                        checked -> selected - o.id
                                        g.multi -> selected + o.id
                                        else -> selected - g.options.map { it.id }.toSet() + o.id     // single choice: replaces the previous one
                                    }
                                }
                                if (g.multi) Checkbox(checked = checked, onCheckedChange = { toggle() }, enabled = canPick)
                                else RadioButton(selected = checked, onClick = { toggle() }, enabled = canPick)
                                Text(o.name, Modifier.weight(1f))
                                if (!o.available) Text(stringResource(R.string.unavailable), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                else if (o.priceDelta.amount.toBigDecimalOrNull()?.signum() == 1) Text("+ " + o.priceDelta.label(), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val chosen = groups.flatMap { g -> g.options.filter { it.id in selected } }
                onConfirm(chosen.map { it.id }, chosen.joinToString(", ") { it.name })
            }) { Text(stringResource(R.string.add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
