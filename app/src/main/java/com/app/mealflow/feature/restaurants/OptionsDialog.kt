package com.app.mealflow.feature.restaurants

import com.app.mealflow.core.ui.displayName
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import com.app.mealflow.R
import com.app.mealflow.core.network.MenuItemDto
import com.app.mealflow.core.network.OptionGroupDto
import com.app.mealflow.core.ui.PrimaryPill
import com.app.mealflow.core.ui.SoftPill
import com.app.mealflow.core.ui.moneyShort
import com.app.mealflow.core.ui.t

/**
 * Sizes, add-ons and choices for one dish, drawn as the approved design: one cream block per group, a white row per
 * choice with its round control, a sold-out choice greyed with "خلص", and one full-width "أضف" that stays disabled
 * until every required group has an answer. The price differences shown are the server's; the app never adds them up,
 * the cart quote asks the server for the exact total.
 */
@Composable
fun OptionsDialog(item: MenuItemDto, groups: List<OptionGroupDto>, onDismiss: () -> Unit, onConfirm: (optionIds: List<String>, label: String) -> Unit) {
    var selected by remember { mutableStateOf(setOf<String>()) }

    fun countIn(g: OptionGroupDto) = g.options.count { it.id in selected }
    fun minOf(g: OptionGroupDto) = if (g.required) maxOf(1, g.minSelect) else g.minSelect
    fun maxOf(g: OptionGroupDto) = if (g.multi) g.maxSelect else 1
    val valid = groups.all { countIn(it) >= minOf(it) && countIn(it) <= maxOf(it) }
    val missing = groups.firstOrNull { countIn(it) < minOf(it) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxWidth(0.94f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column {
                Text(
                    item.displayName(),
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                )
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    groups.forEach { g ->
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(g.name, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                                val hint = when {
                                    g.multi -> stringResource(R.string.option_choose_up_to, maxOf(g))
                                    g.required -> t("Required · choose one", "مطلوب • اختار واحد")
                                    else -> null
                                }
                                hint?.let { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End) }
                                g.options.forEach { o ->
                                    val checked = o.id in selected
                                    val canPick = o.available && (checked || !g.multi || countIn(g) < maxOf(g))
                                    val toggle = {
                                        selected = when {
                                            checked -> selected - o.id
                                            g.multi -> selected + o.id
                                            else -> selected - g.options.map { it.id }.toSet() + o.id     // single choice: replaces the previous one
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (o.available) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant),
                                        onClick = toggle,
                                        enabled = canPick,
                                    ) {
                                        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            if (g.multi) Checkbox(checked = checked, onCheckedChange = { toggle() }, enabled = canPick)
                                            else RadioButton(selected = checked, onClick = { toggle() }, enabled = canPick)
                                            Spacer(Modifier.size(6.dp))
                                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                                Text(
                                                    o.name, style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (o.available) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.End,
                                                )
                                                if (!o.available) {
                                                    Text(t("Ran out today", "خلص النهارده"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                } else if (o.priceDelta.amount.toBigDecimalOrNull()?.signum() == 1) {
                                                    Text("+ " + stringResource(R.string.price_egp, moneyShort(o.priceDelta.amount)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            if (!o.available) { Spacer(Modifier.size(8.dp)); SoftPill(stringResource(R.string.item_sold_out), MaterialTheme.colorScheme.onSurfaceVariant, filled = false) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (missing != null) {
                        Text(
                            t("Choose " + missing.name + " first, then you can add it.", "اختار " + missing.name + " الأول علشان تقدر تضيف."),
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.End,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Box(Modifier.padding(14.dp)) {
                    PrimaryPill(
                        stringResource(R.string.add), enabled = valid,
                        onClick = {
                            val chosen = groups.flatMap { g -> g.options.filter { it.id in selected } }
                            onConfirm(chosen.map { it.id }, chosen.joinToString(", ") { it.name })
                        },
                    )
                }
            }
        }
    }
}
