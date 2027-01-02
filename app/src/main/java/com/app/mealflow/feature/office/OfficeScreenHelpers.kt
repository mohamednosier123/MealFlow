package com.app.mealflow.feature.office

import com.app.mealflow.core.network.userMessage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent

@Composable
fun entryLabel(kind: String): String = when (kind) {
    "CHARGE" -> t("Purchase", "مشتريات"); "PAYMENT" -> t("Payment", "دفعة"); "REFUND" -> t("Refund", "استرداد"); else -> t("Adjustment", "تسوية")
}

/** Like StateContent but sized to its content so it can sit inside a list. */

@Composable
fun <T> StateContentInline(vm: com.app.mealflow.core.ui.LoadViewModel<T>, content: @Composable (T) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    when (val st = state) {
        com.app.mealflow.core.ui.UiState.Loading -> androidx.compose.material3.CircularProgressIndicator()
        is com.app.mealflow.core.ui.UiState.Error -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(st.error.userMessage(androidx.compose.ui.platform.LocalContext.current), color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
            TextButton(onClick = vm::load) { Text(t("Retry", "إعادة المحاولة")) }
        }
        is com.app.mealflow.core.ui.UiState.Success<*> -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { content(st.data as T) }
    }
}

/** A period the server sends as yyyy-mm-dd, said the way a person reads it. */

internal fun officeDay(iso: String): String = try {
    com.app.mealflow.core.ui.formatDay(java.time.LocalDate.parse(iso.take(10)))
} catch (e: Exception) {
    iso.take(10)
}
