package com.app.mealflow.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.MoneyDto
import com.app.mealflow.core.network.Session
import com.app.mealflow.core.network.WalletDto
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.feature.orders.OrderRow

@Composable
fun HomeScreen(
    container: AppContainer,
    session: Session,
    onOrderNow: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenOrder: (String) -> Unit,
    onOpenNotifications: () -> Unit,
) {
    val vm = rememberLoader("home") { container.auth.home() }
    val recommendationsVm = rememberLoader("home-recommendations") { container.nutrition.recommendations(5) }
    val dailyNutritionVm = rememberLoader("home-daily-nutrition") { container.nutrition.daily() }
    ScreenScaffold(
        title = stringResource(R.string.app_name),
        actions = {
            if (!session.isPlatformAdmin) com.app.mealflow.feature.notifications.NotificationBell(container, onOpenNotifications)
            IconButton(onClick = vm::load) { Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.refresh)) }
        },
    ) { padding ->
        StateContent(vm, Modifier.padding(padding)) { data ->
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (data.me == null) {
                    item {
                        SectionCard {
                            Text(
                                stringResource(if (session.isPlatformAdmin) R.string.home_platform_admin else R.string.home_no_profile),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                } else {
                    item { Text(stringResource(R.string.home_greeting, data.me.fullName), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
                    data.wallet?.let { w -> item { WalletSummary(w, onOpenWallet) } }
                    item { Button(onClick = onOrderNow, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.order_now)) } }
                    item {
                        StateContent(dailyNutritionVm) { nutrition ->
                            SectionCard {
                                Text("Today's nutrition",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                Text("${nutrition.caloriesKcal} / ${nutrition.calorieTarget?.let { "$it" } ?: "—"} kcal")
                                if(nutrition.calorieTarget!=null) {
                                    val progress=(nutrition.caloriesKcal.toFloat()/nutrition.calorieTarget.coerceAtLeast(1)).coerceIn(0f,1f)
                                    LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth())
                                }
                                Text("Protein ${nutrition.proteinG}g · Carbs ${nutrition.carbohydratesG}g · Fat ${nutrition.fatG}g",style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    item {
                        Text("Recommended for you",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                        StateContent(recommendationsVm) { suggestions ->
                            if(suggestions.isEmpty()) Text("Add food preferences or browse the menu to get suggestions.",color=MaterialTheme.colorScheme.onSurfaceVariant)
                            else Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                suggestions.forEach { item ->
                                    SectionCard {
                                        Text(item.itemName,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                        Text(item.vendorName,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                            if(item.caloriesKcal!=null) Text("${item.caloriesKcal} kcal")
                                            Text("${item.price} EGP")
                                            if(item.proteinG!=null) Text("${item.proteinG}g protein")
                                        }
                                        Text(item.reason,style=MaterialTheme.typography.bodySmall)
                                        if(item.dietaryTags.isNotEmpty()) Text(item.dietaryTags.joinToString(" · "),style=MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SectionTitle(stringResource(R.string.recent_orders))
                            TextButton(onClick = onOpenOrders) { Text(stringResource(R.string.see_all)) }
                        }
                    }
                    if (data.recentOrders.isEmpty()) {
                        item { Text(stringResource(R.string.no_orders), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(data.recentOrders, key = { it.id }) { OrderRow(it, onClick = { onOpenOrder(it.id) }) }
                    }
                }
            }
        }
    }
}

/** Shared by Home and Wallet: what I owe, what the company paid, and how much allowance is left. */
@Composable
fun WalletSummary(w: WalletDto, onClick: (() -> Unit)? = null) {
    val credit = w.outstanding.amount.startsWith("-")
    SectionCard(if (onClick != null) Modifier.padding(0.dp) else Modifier) {
        Text(stringResource(if (credit) R.string.outstanding_credit else R.string.outstanding), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(w.outstanding.label().removePrefix("-"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            color = if (credit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        LabeledRow(stringResource(R.string.spending), w.totalSpending.label())
        LabeledRow(stringResource(R.string.paid), w.amountPaid.label())
        LabeledRow(stringResource(R.string.company_pays), w.companyContributions.label())
        AllowanceBar(R.string.allowance_month_left, w.remainingMonthlyAllowance, w.monthlyAllowance)
        if (w.remainingDailyAllowance != null) LabeledRow(stringResource(R.string.allowance_day_left), w.remainingDailyAllowance.label())
        if (onClick != null) TextButton(onClick = onClick) { Text(stringResource(R.string.history_title)) }
    }
}

@Composable
private fun AllowanceBar(labelRes: Int, remaining: MoneyDto?, total: MoneyDto?) {
    if (remaining == null || total == null) return
    val left = remaining.amount.toBigDecimalOrNull()
    val all = total.amount.toBigDecimalOrNull()
    val progress = if (left != null && all != null && all.signum() > 0) left.divide(all, 4, java.math.RoundingMode.HALF_EVEN).toFloat().coerceIn(0f, 1f) else 0f
    Column(Modifier.padding(top = 8.dp)) {
        LabeledRow(stringResource(labelRes), "${remaining.label()} / ${total.label()}")
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    }
}
