package com.app.mealflow.feature.payments

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.CashLineDto
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.core.ui.egp
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import kotlinx.coroutines.launch

/**
 * Cash is confirmed by whoever takes it: the restaurant or the driver. The card stays away when there is nothing to
 * take or give back. Each press is confirmed, because it says money changed hands.
 */
@Composable
fun CashDeskCard(container: AppContainer) {
    val vm = rememberLoader("cash-desk") { container.payments.cashDesk() }
    val state by vm.state.collectAsStateWithLifecycle()
    val lines = (state as? UiState.Success)?.data.orEmpty()
    if (lines.isEmpty()) return
    val actions = rememberActions()
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf<CashLineDto?>(null) }
    var busy by remember { mutableStateOf(false) }
    var refusal by remember { mutableStateOf<String?>(null) }

    SectionCard {
        Text(t("Cash", "الكاش"), style = MaterialTheme.typography.titleMedium)
        lines.forEach { line ->
            LabeledRow(line.employeeName, egp(line.amount.toString()))
            Button(onClick = { asking = line }, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Text(if (line.toGiveBack) t("I gave it back", "رجّعت الكاش") else t("I received the cash", "استلمت الكاش"))
            }
        }
        refusal?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }

    asking?.let { line ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(if (line.toGiveBack) t("Hand the money back?", "رجّعت الفلوس؟") else t("Cash in hand?", "الكاش في إيدك؟")) },
            text = { Text(line.employeeName + " · " + egp(line.amount.toString())) },
            confirmButton = {
                TextButton(onClick = {
                    asking = null
                    busy = true
                    scope.launch {
                        refusal = actions.attempt {
                            if (line.toGiveBack) container.payments.cashReturned(line.orderId) else container.payments.cashReceived(line.orderId)
                        }
                        busy = false
                        vm.load()
                    }
                }) { Text(t("Yes", "أيوه")) }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text(t("Cancel", "إلغاء")) } },
        )
    }
}
