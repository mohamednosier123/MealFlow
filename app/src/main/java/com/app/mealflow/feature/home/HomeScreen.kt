package com.app.mealflow.feature.home

import com.app.mealflow.core.ui.localizedName
import com.app.mealflow.feature.restaurants.dietTagLabel
import com.app.mealflow.core.ui.latin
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
import androidx.compose.material3.HorizontalDivider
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
import com.app.mealflow.core.ui.Stat
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.height
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.SoftProgress
import com.app.mealflow.core.ui.HeroCard
import com.app.mealflow.core.ui.Dimens
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.feature.orders.OrderRow
import com.app.mealflow.feature.orders.statusLabel
import com.app.mealflow.core.network.OrderDto
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.t
import com.app.mealflow.feature.supplies.SupplierSuppliesCard
import com.app.mealflow.feature.payments.CashDeskCard

@Composable
fun HomeScreen(
    container: AppContainer,
    session: Session,
    onOrderNow: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenOffice: () -> Unit = {},
    onOpenBuffets: () -> Unit = {},
    onOpenWork: () -> Unit = {},
    onOpenQuickOrder: () -> Unit = {},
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
                    item { Text(stringResource(R.string.home_greeting, data.me.fullName), style = MaterialTheme.typography.headlineSmall) }
                    // A supplier of office stock records what he delivered from here: his bills, and one button to add one.
                    if (session.isVendorManager) item { CashDeskCard(container) }
                    if (session.isVendorManager) item { SupplierSuppliesCard(container) }
                    // The office boy opens this app to do the office job: that door comes before anything else.
                    if (session.isOfficeProvider) {
                        item { Button(onClick = onOpenOffice, modifier = Modifier.fillMaxWidth().height(Dimens.minTouch + Spacing.xxs)) { Text(t("Office requests", "طلبات المكتب"), style = MaterialTheme.typography.titleMedium) } }
                    }
                    // A vendor, a finance officer or an office provider works here: their own work comes first.
                    val worksHere = session.canManage || session.isOfficeProvider
                    // The management tab is already one press away at the bottom of the screen, so a second door to it at
                    // the top only made the home screen longer without taking anyone anywhere new.
                    // Whether this account can order is a fact about the account, not a guess: ordering only makes
                    // sense when there is an allowance to spend or a bill the company settles. A screen that offers
                    // "order now" and then has nothing to pay from is the worst kind of dead end.
                    val allowance = data.wallet?.monthlyAllowance?.amount?.toDoubleOrNull() ?: 0.0
                    val canOrder = !worksHere || allowance > 0.0
                    if (data.wallet != null && canOrder) data.wallet.let { w -> item { WalletSummary(w, onOpenWallet) } }
                    // An order still on its way is the first thing on this screen, above everything else: the person
                    // came to see where their food is, not to browse the menu again.
                    val activeOrder = openOrder(data.recentOrders)
                    activeOrder?.let { order -> item { OpenOrderCard(order, onOpenOrder) } }
                    if (canOrder) {
                        // One obvious action, then the three side doors as a smaller row: a first-timer should not have
                        // to choose between four buttons that all look equally like the way in.
                        item { Button(onClick = onOrderNow, modifier = Modifier.fillMaxWidth().height(Dimens.minTouch + Spacing.xxs)) { Text(stringResource(R.string.order_now), style = MaterialTheme.typography.titleMedium) } }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                // The office boy already has the big door above; a second one beside it went to the same
                                // screen. The side door stays for an administrator, who has no other way in from here.
                                if (!session.isOfficeProvider && (session.isCompanyAdmin || session.isPlatformAdmin))
                                    SideDoor(t("Office", "المكتب"), onOpenOffice, Modifier.weight(1f))
                                // Booking a buffet is an employee action, so the door is there for everyone who can order.
                                SideDoor(t("Buffets", "البوفيهات"), onOpenBuffets, Modifier.weight(1f))
                                SideDoor(t("Again", "اطلب تاني"), onOpenQuickOrder, Modifier.weight(1f))
                            }
                        }
                    }
                    if (canOrder) item {
                        StateContent(dailyNutritionVm) { nutrition ->
                            SectionCard {
                                Text(stringResource(R.string.nutrition_today), style = MaterialTheme.typography.titleMedium)
                                // A dash inside a fraction reads as a broken number. With no target, say so in words.
                                Text(
                                    nutrition.calorieTarget?.let { "${latin(nutrition.caloriesKcal)} / ${latin(it)} kcal" }
                                        ?: (latin(nutrition.caloriesKcal) + " kcal"),
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                if (nutrition.calorieTarget == null) {
                                    Text(t("No daily target set", "مفيش هدف يومي متسجل"),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (nutrition.calorieTarget != null) {
                                    SoftProgress(nutrition.caloriesKcal.toFloat() / nutrition.calorieTarget.coerceAtLeast(1))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                                    Stat(stringResource(R.string.macro_protein), "${nutrition.proteinG} g", Modifier.weight(1f))
                                    Stat(stringResource(R.string.macro_carbs), "${nutrition.carbohydratesG} g", Modifier.weight(1f))
                                    Stat(stringResource(R.string.macro_fat), "${nutrition.fatG} g", Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    item {
                        Text(stringResource(R.string.recommended_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = Spacing.xs))
                        StateContent(recommendationsVm) { suggestions ->
                            if (suggestions.isEmpty()) Text(stringResource(R.string.recommended_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                suggestions.forEach { item ->
                                    SectionCard {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(item.itemName.localizedName(), style = MaterialTheme.typography.titleMedium)
                                                Text(item.vendorName.localizedName(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            StatusChip("${com.app.mealflow.core.ui.money(item.price.toString())} " + stringResource(R.string.currency_egp), MaterialTheme.colorScheme.primary)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                                            if (item.caloriesKcal != null) Text(stringResource(R.string.kcal, latin(item.caloriesKcal)), style = MaterialTheme.typography.bodySmall)
                                            if (item.proteinG != null) Text(stringResource(R.string.grams, latin(item.proteinG.toInt())) + " " + stringResource(R.string.macro_protein), style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(reasonLabel(item.reason), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (item.dietaryTags.isNotEmpty()) {
                                            val tagLabels = item.dietaryTags.map { dietTagLabel(it) }
                                            Text(tagLabels.joinToString("، "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // The order at the top of the screen is already the one being followed, so it is not repeated down
                    // here as well. With nothing earlier to show, the section does not appear at all.
                    val earlierOrders = data.recentOrders.filter { it.id != activeOrder?.id }
                    if (earlierOrders.isNotEmpty() || activeOrder == null) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SectionTitle(stringResource(R.string.recent_orders))
                            TextButton(onClick = onOpenOrders) { Text(stringResource(R.string.see_all)) }
                        }
                    }
                    if (earlierOrders.isEmpty()) {
                        item { Text(stringResource(R.string.no_orders), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(earlierOrders, key = { it.id }) { OrderRow(it, onClick = { onOpenOrder(it.id) }) }
                    }
                    }
                }
            }
        }
    }
}

/** The order that has not finished yet: closed ones live in the list below, not on the front of the screen. */
private fun openOrder(orders: List<OrderDto>): OrderDto? = orders.firstOrNull {
    it.status.trim().uppercase() !in setOf("DELIVERED", "COMPLETED", "CANCELLED", "REJECTED", "FAILED")
}

/**
 * Where my food is: the state it is in, when it is meant to arrive, and one way to follow it. The state is the title,
 * so the card never needs a new word for something the app already names.
 */
@Composable
private fun OpenOrderCard(order: OrderDto, onOpenOrder: (String) -> Unit) {
    HeroCard {
        Text(statusLabel(order.status), style = MaterialTheme.typography.titleMedium)
        Text(order.vendorName.localizedName(), style = MaterialTheme.typography.bodyMedium)
        Text(
            order.scheduledFor?.let { t("Arrives ", "الوصول ") + formatInstant(it) }
                ?: t("As soon as it is ready", "أول ما يبقى جاهز"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = { onOpenOrder(order.id) }, modifier = Modifier.fillMaxWidth()) { Text(t("Follow", "تابع")) }
    }
}

/** Shared by Home and Wallet: what I owe, what the company paid, and how much allowance is left. */
@Composable
fun WalletSummary(w: WalletDto, onClick: (() -> Unit)? = null) {
    val credit = w.outstanding.amount.startsWith("-")
    HeroCard {
        Text(stringResource(if (credit) R.string.outstanding_credit else R.string.outstanding), style = MaterialTheme.typography.labelLarge)
        Text(w.outstanding.label().removePrefix("-"), style = MaterialTheme.typography.displaySmall)
        // The card answers two questions on the home screen: how much is owed, and how much allowance is left today.
        // The full breakdown lives one tap away in the wallet, so the button a person came for is not pushed off screen.
        // Where the number above comes from: every part of the account, each under its own name, so the parts add up to
        // the whole. A negative part is money the company owes the person, and it is said as that, never as minus.
        listOf(
            t("Orders", "طلبات") to w.ordersOwed,
            t("Buffet", "بوفيه") to w.buffetOwed,
            t("Group orders", "طلبات جماعية") to w.groupOwed,
            t("Office pantry", "الأوفيس") to w.officeOwed,
            t("Adjustments", "تسويات") to w.otherOwed,
        ).forEach { (label, amount) ->
            val value = amount?.amount?.toDoubleOrNull() ?: 0.0
            if (value != 0.0) LabeledRow(label, owedText(amount))
        }
        // A part that is negative is money the company owes back, and it lowers the total. Said in one line, because a
        // "credit" line among debts otherwise reads as a mistake.
        val anyCredit = listOf(w.ordersOwed, w.buffetOwed, w.groupOwed, w.officeOwed, w.otherOwed)
            .any { (it?.amount?.toDoubleOrNull() ?: 0.0) < 0 }
        if (anyCredit) {
            Text(
                t("A line saying \"owes you\" is money paid for others that is owed back to you, and it lowers the total.",
                  "السطر اللي مكتوب فيه «ليه» فلوس دفعتها عن حد ولسه هترجعلك، وبتقلل الإجمالي."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        // How the orders line is reached: what was spent on orders less what was paid on it. Kept apart from the parts of
        // the total, because neither figure is one of them.
        val paidCash = w.ordersPaidCash?.takeIf { (it.amount.toDoubleOrNull() ?: 0.0) != 0.0 }
        if (paidCash != null || w.ordersLedgerTotal != null) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(
                t("Orders: spent less paid", "الطلبات = كشف الطلبات ناقص المدفوع منها"),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            w.ordersLedgerTotal?.let { LabeledRow(t("Orders statement", "كشف الطلبات"), it.label()) }
            paidCash?.let { LabeledRow(t("Paid on them", "المدفوع منها"), it.label()) }
        }
        AllowanceBar(R.string.allowance_month_left, w.remainingMonthlyAllowance, w.monthlyAllowance)
        if (w.remainingDailyAllowance != null) LabeledRow(stringResource(R.string.allowance_day_left), w.remainingDailyAllowance.label())
        if (onClick != null) TextButton(onClick = onClick) { Text(stringResource(R.string.history_title)) }
    }
}

/** An owed amount as a person reads it: what they owe, or what is owed back to them. Never a minus sign. */
@Composable
fun owedText(amount: com.app.mealflow.core.network.MoneyDto?): String {
    val value = amount?.amount?.toDoubleOrNull() ?: 0.0
    val shown = com.app.mealflow.core.ui.egp(kotlin.math.abs(value).toString())
    return if (value < 0) t("owes you ", "ليه ") + shown else shown
}

@Composable
private fun AllowanceBar(labelRes: Int, remaining: MoneyDto?, total: MoneyDto?) {
    if (remaining == null || total == null) return
    val left = remaining.amount.toBigDecimalOrNull()
    val all = total.amount.toBigDecimalOrNull()
    val progress = if (left != null && all != null && all.signum() > 0) left.divide(all, 4, java.math.RoundingMode.HALF_EVEN).toFloat().coerceIn(0f, 1f) else 0f
    Column(Modifier.padding(top = 8.dp)) {
        LabeledRow(stringResource(labelRes), "${remaining.label()} / ${total.label()}")
        SoftProgress(progress)
    }
}

/**
 * The recommendation reason arrives as a code from newer servers and as English text from older ones, so both are mapped
 * to the reader's language here rather than shown as they come.
 */
@Composable
private fun reasonLabel(reason: String): String = when (reason) {
    "REPEAT", "You ordered this before" -> stringResource(R.string.reason_repeat)
    "POPULAR", "Popular with your company" -> stringResource(R.string.reason_popular)
    "SUGGESTED", "Suggested menu item" -> stringResource(R.string.reason_suggested)
    else -> reason
}

/** A smaller way in, next to the main action, so the main action stays the obvious one. */
@Composable
private fun SideDoor(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.material3.OutlinedButton(onClick = onClick, modifier = modifier.height(Dimens.minTouch), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.xs)) {
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}
