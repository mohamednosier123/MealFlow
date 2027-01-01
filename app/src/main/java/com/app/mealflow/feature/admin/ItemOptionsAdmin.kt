package com.app.mealflow.feature.admin

import com.app.mealflow.core.ui.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.MenuItemDto
import com.app.mealflow.core.network.OptionGroupDto
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberActions

/** Managers define sizes, add-ons and choices for one item. A size is a required single-choice group whose options carry a price difference. */
@Composable
fun ItemOptionsAdminDialog(item: MenuItemDto, container: AppContainer, onDismiss: () -> Unit) {
    val actions = rememberActions()
    var groups by remember { mutableStateOf<List<OptionGroupDto>>(emptyList()) }
    var refresh by remember { mutableStateOf(0) }
    LaunchedEffect(refresh) { groups = runCatching { container.catalog.itemOptions(item.id) }.getOrDefault(groups) }

    var groupName by remember { mutableStateOf("") }
    var multi by remember { mutableStateOf(false) }
    var required by remember { mutableStateOf(false) }
    var maxChoices by remember { mutableStateOf("2") }
    val optionNames = remember { mutableStateOf(mapOf<String, String>()) }
    val optionPrices = remember { mutableStateOf(mapOf<String, String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.displayName()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (groups.isEmpty()) Text(stringResource(R.string.option_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                groups.forEach { g ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${g.name}${if (g.required) " *" else ""}${if (g.multi) " (≤${g.maxSelect})" else ""}", fontWeight = FontWeight.SemiBold)
                        g.options.forEach { o -> Text("• ${o.name}  +${o.priceDelta.label()}", style = MaterialTheme.typography.bodyMedium) }
                        FormField(optionNames.value[g.id].orEmpty(), { optionNames.value = optionNames.value + (g.id to it) }, stringResource(R.string.option_name))
                        FormField(optionPrices.value[g.id] ?: "0", { optionPrices.value = optionPrices.value + (g.id to it) }, stringResource(R.string.option_price), keyboard = KeyboardType.Decimal)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                enabled = optionNames.value[g.id].orEmpty().isNotBlank() && (optionPrices.value[g.id] ?: "0").toBigDecimalOrNull() != null,
                                onClick = {
                                    actions.run(onSuccess = { optionNames.value = optionNames.value - g.id; refresh++ }) {
                                        container.admin.createOption(g.id, optionNames.value[g.id].orEmpty().trim(), optionPrices.value[g.id] ?: "0")
                                    }
                                },
                            ) { Text(stringResource(R.string.option_add_option)) }
                            TextButton(onClick = { actions.run(onSuccess = { refresh++ }) { container.admin.deleteOptionGroup(g.id) } }) { Text(stringResource(R.string.option_delete_group)) }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                FormField(groupName, { groupName = it }, stringResource(R.string.option_group_name))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(multi, { multi = it }); Text(stringResource(R.string.option_multi))
                }
                if (multi) FormField(maxChoices, { maxChoices = it }, stringResource(R.string.option_max), keyboard = KeyboardType.Number)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(required, { required = it }); Text(stringResource(R.string.option_required_flag))
                }
                OutlinedButton(
                    enabled = groupName.isNotBlank() && (!multi || maxChoices.toIntOrNull() in 1..20),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        actions.run(onSuccess = { groupName = ""; refresh++ }) {
                            container.admin.createOptionGroup(item.id, groupName.trim(), multi, required, maxChoices.toIntOrNull() ?: 1)
                        }
                    },
                ) { Text(stringResource(R.string.option_add_group)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
