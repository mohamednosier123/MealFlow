package com.app.mealflow.feature.buffet

import com.app.mealflow.core.ui.tx
import androidx.compose.ui.res.stringResource
import com.app.mealflow.R
import com.app.mealflow.core.ui.formatInstant

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.core.ui.*
import com.app.mealflow.core.ui.Dimens
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.t
import com.app.mealflow.core.ui.money
import com.app.mealflow.core.network.BuffetLineRequest
import com.app.mealflow.core.network.BuffetPriceDto
import com.app.mealflow.feature.gifts.friendly

/**
 * Employee side of buffet booking. The backend has supported sessions, items, reservations and cancellation since the buffet
 * module landed, but the app only ever exposed the management screen, so an employee could not book anything.
 */
@Composable
fun BuffetSessionsScreen(container: AppContainer, onBack: () -> Unit, onOpenSession: (String) -> Unit) {
    val sessionsVm = rememberLoader("buffet-sessions") { container.buffets.list() }
    val mineVm = rememberLoader("buffet-my-reservations") { container.buffets.myReservations() }
    val actions = rememberActions()
    val toast = toastOf()

    ScreenScaffold(title = t("Buffets", "البوفيهات"), onBack = onBack, actions = {
        TextButton(onClick = { sessionsVm.load(); mineVm.load() }) { Text(t("Refresh", "تحديث")) }
    }) { padding ->
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.padding(padding)) {
            item { SectionTitle(stringResource(R.string.buffet_my_bookings)) }
            item {
                StateContent(mineVm) { reservations ->
                    if (reservations.isEmpty()) Text(t("No buffet orders yet.", "مفيش طلبات بوفيه لسه."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        reservations.forEach { r ->
                            SectionCard {
                                Text(localized(r.sessionName, r.sessionNameEn, r.sessionName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(t("${peopleCount(r.headCount)} · ${statusLabel(r.status)}", "${peopleLabel(r.headCount)} · ${statusLabel(r.status)}"), style = MaterialTheme.typography.bodyMedium)
                                // When to turn up, not just what was booked.
                                Text("${formatInstant(r.startsAt)} – ${formatInstant(r.endsAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                // What this person pays, not what the whole order costs: the charge is the session's
                                // total and the subsidy is the company's part of it.
                                Text(t("Your share ${money(r.employeePays.toString())} EGP", "نصيبك ${money(r.employeePays.toString())} ج.م"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                // How it was paid, and when a week's cash is due: the person should not have to remember.
                                val how = r.paymentMode?.takeIf { it.isNotBlank() }?.let { com.app.mealflow.core.ui.paymentMethodLabel(it) }
                                if (how != null) {
                                    val due = r.cashDueAt?.takeIf { it.isNotBlank() }?.let { " · " + t("due ${formatInstant(it)}", "الاستحقاق ${formatInstant(it)}") } ?: ""
                                    val collected = if (r.cashCollected) " · " + t("collected", "اتحصّل") else ""
                                    Text(t("Payment: $how", "الدفع: $how") + due + collected, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (r.status == "CONFIRMED") {
                                    var confirmCancel by remember(r.id) { mutableStateOf(false) }
                                    TextButton(onClick = { confirmCancel = true }) { Text(t("Cancel the buffet order", "إلغاء طلب البوفيه")) }
                                    if (confirmCancel) {
                                        AlertDialog(
                                            onDismissRequest = { confirmCancel = false },
                                            title = { Text(t("Cancel this buffet order?", "تلغي طلب البوفيه ده؟")) },
                                            text = { Text(t("The seat goes back to the buffet. You can order again while it is open.",
                                                             "المكان هيرجع للبوفيه. تقدر تطلب تاني طول ما الجلسة مفتوحة.")) },
                                            confirmButton = { TextButton(onClick = {
                                                confirmCancel = false
                                                actions.run(onSuccess = { toast(tx("Buffet order cancelled", "تم إلغاء طلب البوفيه")); mineVm.load() }) {
                                                    container.buffets.cancelReservation(r.sessionId, r.id)
                                                }
                                            }) { Text(t("Yes, cancel", "أيوة، الغِ الطلب")) } },
                                            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text(t("Keep it", "سيبه")) } },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.buffet_open_sessions)) }
            item {
                StateContent(sessionsVm) { sessions ->
                    val open = sessions.filter { it.status == "OPEN" }
                    if (open.isEmpty()) {
                        // A closed buffet is not the end of the story: say when the next one opens, or who to ask.
                        val next = sessions.filter { it.status != "CANCELLED" }.maxByOrNull { it.startsAt }
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(t("No buffet is open right now.", "مفيش بوفيه مفتوح دلوقتي."), style = MaterialTheme.typography.titleMedium)
                            Text(
                                next?.let { t("Next session: ${formatInstant(it.startsAt)}", "أقرب جلسة: ${formatInstant(it.startsAt)}") }
                                    ?: t("Nothing is scheduled yet. The buffet manager sets the next one.",
                                         "مفيش جلسة متجدولة لسه. مسؤول البوفيه هو اللي بيحدد الجلسة الجاية."),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        open.forEach { s ->
                            SectionCard(Modifier.clickable { onOpenSession(s.id) }) {
                                Text(localized(s.name, s.nameEn, s.name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                localized(s.description, s.descriptionEn, s.description)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                                Text("${formatInstant(s.startsAt)} – ${formatInstant(s.endsAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                // The room left, not the room built: what a person needs before deciding to book.
                                Text(t("${s.seatsLeft} seats left of ${s.capacity}", "فاضل ${s.seatsLeft} من ${s.capacity}"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One session: the person picks the dishes and the quantities, and the server prices the choice before they confirm.
 * The price on screen is the server's own calculation, not an estimate made in the app.
 */
@Composable
fun BuffetSessionScreen(sessionId: String, container: AppContainer, onBack: () -> Unit, onBooked: () -> Unit) {
    val itemsVm = rememberLoader("buffet-items-$sessionId") { container.buffets.items(sessionId) }
    val actions = rememberActions()
    val toast = toastOf()
    var people by rememberSaveable { mutableStateOf(1) }
    val chosen = remember { mutableStateMapOf<String, Int>() }
    var price by remember { mutableStateOf<BuffetPriceDto?>(null) }
    var priceError by remember { mutableStateOf<String?>(null) }
    // How the person pays, chosen here and sent as chosen: the server keeps the word instead of renaming it.
    var mode by rememberSaveable { mutableStateOf("CASH") }

    val lines = chosen.filter { it.value > 0 }.map { BuffetLineRequest(it.key, it.value) }
    LaunchedEffect(lines.map { it.buffetItemId to it.quantity }.toList(), people) {
        priceError = null
        if (lines.isEmpty()) { price = null; return@LaunchedEffect }
        try {
            price = container.buffets.quote(sessionId, people, lines)
        } catch (e: Exception) {
            price = null
            priceError = e.friendly()
        }
    }

    ScreenScaffold(title = t("Buffet", "البوفيه"), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StateContent(itemsVm) { items ->
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    item { Text(t("Pick what you want", "اختار اللي تحبه"), style = MaterialTheme.typography.titleMedium) }
                    items(items, key = { it.id }) { item ->
                        val count = chosen[item.id] ?: 0
                        SectionCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(localized(item.name, item.nameEn, item.name), style = MaterialTheme.typography.titleMedium)
                                    localized(item.description, item.descriptionEn, item.description)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    Text(t("${money(item.price.toString())} EGP · left ${item.quantity}", "${money(item.price.toString())} ج.م · متبقي ${item.quantity}"),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(onClick = { chosen[item.id] = maxOf(0, count - 1) }, enabled = count > 0) { Text("−") }
                                    Text(com.app.mealflow.core.ui.latin(count), Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
                                    OutlinedButton(onClick = { if (count < item.quantity) chosen[item.id] = count + 1 }, enabled = count < item.quantity) { Text("+") }
                                }
                            }
                        }
                    }
                }
            }
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(t("People", "عدد الأفراد"), style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { if (people > 1) people-- }) { Text("−") }
                        Text(com.app.mealflow.core.ui.latin(people), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { people++ }) { Text("+") }
                    }
                }
                if (lines.isEmpty()) {
                    Text(t("Choose at least one dish to see the price.", "اختار صنف واحد على الأقل علشان يظهر السعر."),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // The same three choices as everywhere else in the product, in the person's own words.
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    listOf("CASH", "CASH_IN_A_WEEK", "DEFERRED").forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(com.app.mealflow.core.ui.paymentMethodLabel(m)) })
                    }
                }
                priceError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                price?.let { p ->
                    HorizontalDivider()
                    PriceRow(t("Items", "الأصناف"), p.itemsTotal)
                    PriceRow(t("Company pays", "الشركة بتدعم"), p.companySubsidy)
                    PriceRow(t("You pay", "تدفع أنت"), p.employeePays, strong = true)
                }
                Button(
                    enabled = price != null && lines.isNotEmpty(),
                    onClick = {
                        actions.run(onSuccess = { toast(tx("Buffet order placed", "تم تسجيل طلب البوفيه")); onBooked() }) {
                            container.buffets.reserve(sessionId, people, lines, mode)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(Dimens.minTouch),
                ) { Text(t("Confirm", "أكد طلب البوفيه")) }
            }
        }
    }
}

@Composable
private fun PriceRow(label: String, amount: Double, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
        Text(money(amount.toString()) + " " + t("EGP", "ج.م"),
            style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
    }
}

/** English counts one person and two people differently; the number stays a digit. */
private fun peopleCount(count: Int): String = if (count == 1) "1 person" else "${com.app.mealflow.core.ui.latin(count)} people"

/** Arabic counts one person, two people and three people differently; the number stays a digit. */
private fun peopleLabel(count: Int): String = when (count) {
    1 -> "فرد واحد"
    2 -> "فردين"
    else -> "${com.app.mealflow.core.ui.latin(count)} أفراد"
}

/** Buffet states come from the server in English; show them in the reader's language. */
@androidx.compose.runtime.Composable
private fun statusLabel(status: String): String = when (status.uppercase()) {
    "OPEN" -> t("open", "مفتوح")
    "CLOSED" -> t("closed", "مقفول")
    "CANCELLED" -> t("cancelled", "ملغي")
    "CONFIRMED" -> t("confirmed", "مؤكد")
    "COMPLETED" -> t("completed", "مكتمل")
    else -> com.app.mealflow.core.ui.unknownCodeLabel(status)
}
