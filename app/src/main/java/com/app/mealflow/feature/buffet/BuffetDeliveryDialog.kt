package com.app.mealflow.feature.buffet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.BuffetReservationDto
import com.app.mealflow.core.ui.SoftPill
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatePanel
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.latin
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t

/**
 * Handing the meals over, which is what actually counts as consumption: a list of the session's reservations with the
 * person, how many, and a button that records the hand-over. Nothing here is attendance and nothing is a QR code - the
 * person at the counter taps once when the meal leaves the counter, and the timestamp is the consumption record.
 *
 * A reservation already handed over shows when, and cannot be handed over twice; the server is idempotent as well.
 */
@Composable
fun BuffetDeliveryDialog(sessionId: String, sessionName: String, container: AppContainer, onDismiss: () -> Unit) {
    val vm = rememberLoader("buffet-reservations-$sessionId") { container.buffets.reservations(sessionId) }
    val actions = rememberActions()
    val state by vm.state.collectAsStateWithLifecycle()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxWidth(0.94f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column {
                Text(
                    t("Hand over meals · ", "تسليم الوجبات · ") + sessionName,
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                )
                StateContent(vm, Modifier.padding(horizontal = 14.dp)) { reservations ->
                    if (reservations.isEmpty()) {
                        StatePanel(
                            icon = Icons.Outlined.Inbox,
                            title = t("No reservations yet", "مفيش حجوزات لسه"),
                            body = t("They show up here as soon as people place a buffet order.", "هتظهر هنا أول ما الناس تطلب بوفيه."),
                        )
                    } else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val delivered = reservations.count { it.deliveredAt != null }
                        Text(
                            t("Handed over ", "اتسلّم ") + latin(delivered) + t(" of ", " من ") + latin(reservations.size),
                            Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End,
                        )
                        reservations.forEach { reservation -> ReservationRow(reservation) { actions.run(onSuccess = { vm.load() }) { container.buffets.deliver(sessionId, reservation.id) } } }
                    }
                }
                Column(Modifier.padding(14.dp)) { com.app.mealflow.core.ui.SecondaryPill(t("Close", "إغلاق"), onDismiss) }
            }
        }
    }
}

@Composable
private fun ReservationRow(reservation: BuffetReservationDto, onDeliver: () -> Unit) {
    val done = reservation.deliveredAt != null
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (done) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    reservation.employeeName.ifBlank { t("Employee", "موظف") },
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                )
                Text(t(" × ", " × ") + latin(reservation.headCount), style = MaterialTheme.typography.bodyMedium)
            }
            if (done) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SoftPill(t("Handed over", "اتسلّم"), MaterialTheme.colorScheme.primary)
                    Text(
                        " · " + formatInstant(reservation.deliveredAt!!),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                com.app.mealflow.core.ui.PrimaryPill(t("Confirm hand-over", "تأكيد الاستلام"), onDeliver)
            }
        }
    }
}
