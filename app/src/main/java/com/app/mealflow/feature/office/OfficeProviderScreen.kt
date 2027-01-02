package com.app.mealflow.feature.office

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.app.mealflow.AppContainer
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.Stat
import com.app.mealflow.core.ui.numberText
import com.app.mealflow.core.ui.rememberLoader

@Composable
fun OfficeProviderScreen(container: AppContainer, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val me = container.sessionStore.session.collectAsStateWithLifecycle(initialValue = null).value
    // Stock, accounts and credit are the office staff's own books: the server answers "office staff only" to anyone
    // else, so those tabs are not offered where the only possible answer is a refusal.
    val ownBooks = me != null && (me.isOfficeProvider || me.isCompanyAdmin || me.isPlatformAdmin)
    // The numbers on top are those same books. A coordinator reads the queue and nothing else, so asking for them would
    // put a permission error above a screen that is working: a section that has nothing to show shows nothing.
    val perf = rememberLoader("office-performance-$ownBooks") { if (ownBooks) container.office.performance() else com.app.mealflow.core.network.OfficePerformanceDto() }
    // One row of numbers for his own money: cash, the week, the salary tab, in his hand, given back.
    val summary = rememberLoader("office-provider-summary-$ownBooks") { if (ownBooks) container.office.providerSummary() else com.app.mealflow.core.network.OfficeProviderSummaryDto() }
    val tabs = buildList {
        add(t("Orders", "الطلبات"))
        add(t("Requests", "طلبات المنتجات"))
        if (ownBooks) {
            add(t("Stock", "المخزون"))
            add(t("Accounts", "الحسابات"))
            add(t("Credit", "الآجل"))
            add(t("My suppliers", "مورديني"))
        }
    }
    val current = tab.coerceIn(0, tabs.lastIndex)
    ScreenScaffold(title = t("Office dashboard", "لوحة المكتب"), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (ownBooks) StateContentInline(summary) { m ->
                // His money in one place, each part named: the same numbers every other screen reads, never a second
                // version of them. Cash and the week are what is still owed to him, split by how it is collected; the
                // salary tab is the company's, collected through him; the last two are money already settled.
                Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(t("Owed to me", "عليهم لك"), style = MaterialTheme.typography.labelLarge)
                    Text(egp(m.owedTotal), style = MaterialTheme.typography.headlineMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Stat(t("Cash", "كاش"), egp(m.cash), Modifier.weight(1f), labelLines = 2)
                        Stat(t("The week", "الأسبوع"), egp(m.week), Modifier.weight(1f), labelLines = 2)
                        Stat(t("Salary tab", "آجل المرتب"), egp(m.salaryDeferred), Modifier.weight(1f), labelLines = 2)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Stat(t("In my hand", "في إيدي"), egp(m.inHand), Modifier.weight(1f), labelLines = 2)
                        Stat(t("Given back", "رجّعت للموظفين"), egp(m.givenBack), Modifier.weight(1f), labelLines = 2)
                    }
                }
            }
            if (ownBooks) StateContentInline(perf) { p ->
                // The company's work, not his money: how much he got through and how fast.
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Stat(t("Completed", "المكتمل"), numberText(p.completed.toString()), Modifier.weight(1f), labelLines = 2)
                    Stat(t("Avg. prep", "متوسط التجهيز"), p.avgPrepMinutes?.let { numberText("%.0f".format(it)) + " " + t("min", "د") } ?: "—", Modifier.weight(1f), labelLines = 2)
                    Stat(t("Company items handed over", "حاجات الشركة اللي سلمتها"), numberText(p.companyFreeItems.toString()), Modifier.weight(1f), labelLines = 2)
                }
            }
            ScrollableTabRow(selectedTabIndex = current, edgePadding = Spacing.xs) {
                tabs.forEachIndexed { i, label ->
                    Tab(selected = current == i, onClick = { tab = i }, text = { Text(label) })
                }
            }
            when (current) {
                0 -> ProviderOrdersTab(container, readOnly = !ownBooks)
                1 -> ProviderRequestsTab(container, readOnly = !ownBooks)
                2 -> ProviderStockTab(container)
                3 -> ProviderAccountsTab(container)
                4 -> ProviderCreditTab(container)
                else -> ProviderSuppliersTab(container)
            }
        }
    }
}

@Composable
internal fun ActionButton(label: String, primary: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    if (primary) Button(onClick = onClick, enabled = enabled) { Text(label) } else OutlinedButton(onClick = onClick, enabled = enabled) { Text(label) }
}
