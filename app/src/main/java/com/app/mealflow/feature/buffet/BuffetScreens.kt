package com.app.mealflow.feature.buffet

import com.app.mealflow.core.ui.tx
import androidx.compose.ui.res.stringResource
import com.app.mealflow.R
import com.app.mealflow.core.ui.formatInstant

import androidx.compose.foundation.clickable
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
                    if (reservations.isEmpty()) Text(t("No bookings yet.", "مفيش حجوزات لسه."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        reservations.forEach { r ->
                            SectionCard {
                                Text(r.sessionName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(t("${r.headCount} people · ${r.status}", "${r.headCount} أفراد · ${statusLabel(r.status)}"), style = MaterialTheme.typography.bodyMedium)
                                Text(t("Charge ${r.chargeAmount} EGP", "الرسوم ${money(r.chargeAmount.toString())} ج.م"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (r.status == "CONFIRMED") {
                                    TextButton(onClick = {
                                        actions.run(onSuccess = { toast(tx("Booking cancelled", "تم إلغاء الحجز")); mineVm.load() }) {
                                            container.buffets.cancelReservation(r.sessionId, r.id)
                                        }
                                    }) { Text(t("Cancel booking", "إلغاء الحجز")) }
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
                    if (open.isEmpty()) EmptyView(t("No open buffet sessions right now.", "مفيش جلسات بوفيه مفتوحة دلوقتي."))
                    else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        open.forEach { s ->
                            SectionCard(Modifier.clickable { onOpenSession(s.id) }) {
                                Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                s.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                                Text("${formatInstant(s.startsAt)} – ${formatInstant(s.endsAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(t("capacity ${s.capacity}", "السعة ${s.capacity}"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One session: what is on the buffet, how many people, and the booking button. The server prices the charge. */
@Composable
fun BuffetSessionScreen(sessionId: String, container: AppContainer, onBack: () -> Unit, onBooked: () -> Unit) {
    val itemsVm = rememberLoader("buffet-items-$sessionId") { container.buffets.items(sessionId) }
    val actions = rememberActions()
    val toast = toastOf()
    var people by rememberSaveable { mutableStateOf(2) }

    ScreenScaffold(title = t("Buffet", "البوفيه"), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StateContent(itemsVm) { items ->
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    items(items, key = { it.id }) { item ->
                        SectionCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                                    item.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                                Text(money(item.price.toString()) + " ج.م", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(t("left ${item.quantity}", "متبقي ${item.quantity}"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(t("People", "عدد الأفراد"), style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { if (people > 1) people-- }) { Text("−") }
                        Text("$people", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { people++ }) { Text("+") }
                    }
                }
                Button(
                    onClick = {
                        actions.run(onSuccess = { toast(tx("Booked", "تم الحجز")); onBooked() }) { container.buffets.reserve(sessionId, people) }
                    },
                    modifier = Modifier.fillMaxWidth().height(Dimens.minTouch),
                ) { Text(t("Book for $people", "احجز لـ $people")) }
            }
        }
    }
}

/** Buffet states come from the server in English; show them in the reader's language. */
@androidx.compose.runtime.Composable
private fun statusLabel(status: String): String = when (status.uppercase()) {
    "OPEN" -> t("open", "مفتوح")
    "CLOSED" -> t("closed", "مقفول")
    "CANCELLED" -> t("cancelled", "ملغي")
    "CONFIRMED" -> t("confirmed", "مؤكد")
    else -> status.lowercase()
}
