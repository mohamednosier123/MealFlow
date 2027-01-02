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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.app.mealflow.AppContainer
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader

/**
 * The cash list the office boy carries: what he still has to collect, and what he already has in his hand.
 *
 * <p>One line, one number, one button. He presses «قبضت الكاش» when the money is in his hand and the order remembers
 * who said it and when - which is what decides whether a cancelled order owes the employee a refund.
 */
@Composable
internal fun ProviderCashTab(container: AppContainer) {
    val vm = rememberLoader("office-cash") { container.payments.cashQueue() }
    val actions = rememberActions()
    StateContent(vm) { list ->
        if (list.isEmpty()) EmptyView(t("No cash to collect right now.", "مفيش كاش مطلوب تحصيله دلوقتي."))
        else LazyColumn(contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            items(list, key = { it.id }) { row ->
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(row.employeeName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(egp(row.amount), style = MaterialTheme.typography.titleMedium)
                    }
                    if (row.cashCollectedAt == null) {
                        Button(
                            onClick = { actions.run({ vm.load() }) { container.payments.cashCollected(row.id) } },
                            modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs)
                        ) { Text(t("I took the cash", "قبضت الكاش")) }
                    } else {
                        Text(
                            t("Cash collected - give it back if the order is cancelled", "الكاش اتقبض - بيرجع للموظف لو الطلب اتلغى"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
