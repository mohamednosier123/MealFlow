package com.app.mealflow.feature.wallet

import com.app.mealflow.core.ui.t
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.LedgerEntryDto
import com.app.mealflow.core.network.userMessage
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.feature.home.WalletSummary

private const val PAGE_SIZE = 20

@Composable
fun WalletScreen(container: AppContainer, onBack: () -> Unit) {
    val summary = rememberLoader("wallet") { container.wallet.wallet() }
    var entries by remember { mutableStateOf<List<LedgerEntryDto>>(emptyList()) }
    var page by remember { mutableStateOf(0) }
    var hasMore by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // The wallet is the account screen; the restaurant orders it pays for get their own statement next to it.
    var statement by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(page) {
        try {
            val next = container.wallet.ledger(page, PAGE_SIZE)
            entries = if (page == 0) next else entries + next
            hasMore = next.size == PAGE_SIZE
            error = null
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.userMessage(context)
        }
        loaded = true
    }

    if (statement) {
        com.app.mealflow.feature.orders.OrderStatementDialog(container, onDismiss = { statement = false })
    }
    ScreenScaffold(title = stringResource(R.string.wallet_title), onBack = onBack) { padding ->
        StateContent(summary, Modifier.padding(padding)) { wallet ->
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item { WalletSummary(wallet) }
                // Money the company still owes him for a group order he paid for: it is his, and it is not part of the
                // balance above, so it gets its own line instead of being folded into what he owes.
                if (wallet.companyContributions.amount.toDoubleOrNull()?.let { it > 0.0 } == true) {
                    item { CompanyOwedCard(wallet.companyContributions) }
                }
                item {
                    com.app.mealflow.core.ui.SecondaryPill(
                        t("Statement of my orders", "كشف حساب طلباتي"),
                        onClick = { statement = true },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                item { SectionTitle(stringResource(R.string.history_title)) }
                if (loaded && entries.isEmpty() && error == null) item { EmptyView(stringResource(R.string.no_history), Modifier.padding(24.dp)) }
                error?.let { msg -> item { Text(msg, color = MaterialTheme.colorScheme.error) } }
                items(entries, key = { it.transactionId + it.type + it.amount.amount + it.createdAt }) { EntryRow(it) }
                if (hasMore) item { OutlinedButton(onClick = { page += 1 }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.load_more)) } }
            }
        }
    }
}

@Composable
private fun EntryRow(e: LedgerEntryDto) {
    val res = when (e.type) {
            "ORDER_CHARGE" -> R.string.tx_ORDER_CHARGE
            "EMPLOYEE_PAYMENT" -> R.string.tx_EMPLOYEE_PAYMENT
            "CASH_COLLECTION" -> R.string.tx_CASH_COLLECTION
            "REFUND" -> R.string.tx_REFUND
            "CANCELLATION_ADJUSTMENT" -> R.string.tx_CANCELLATION_ADJUSTMENT
            "CORRECTION" -> R.string.tx_CORRECTION
            "VENDOR_SETTLEMENT" -> R.string.tx_VENDOR_SETTLEMENT
            "COMPANY_SUBSIDY_EXPENSE", "ALLOWANCE_APPLIED" -> R.string.tx_ALLOWANCE_APPLIED
        else -> null
    }
    // A movement type this build has never met still gets a readable name instead of an error in the reader's face:
    // the server keeps adding types, and a statement line is not a crash.
    val label = if (res == null) humanizeType(e.type) else stringResource(res)
    val credit = e.amount.amount.startsWith("-")   // money coming off what I owe
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(formatInstant(e.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            com.app.mealflow.core.ui.bidi(e.amount.label()), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold, maxLines = 1,
            color = if (credit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/**
 * What the company still owes him: its share of a group order he paid for out of his own pocket. It is not part of the
 * balance above, and it is not a discount, so it says both what it is and when it turns into money.
 */
@Composable
internal fun CompanyOwedCard(money: com.app.mealflow.core.network.MoneyDto) {
    androidx.compose.material3.Surface(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(stringResource(R.string.wallet_owed_by_company), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(
                    com.app.mealflow.core.ui.bidi(stringResource(R.string.price_egp, com.app.mealflow.core.ui.moneyShort(money.amount))),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            Text(stringResource(R.string.wallet_owed_by_company_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Turns a movement code the server added after this build into words: VENDOR_REFUND becomes "Vendor refund". */
internal fun humanizeType(type: String): String {
    val words = type.trim().replace('_', ' ').lowercase().split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return "—"
    return words.mapIndexed { i, w -> if (i == 0) w.replaceFirstChar { it.uppercase() } else w }.joinToString(" ")
}
