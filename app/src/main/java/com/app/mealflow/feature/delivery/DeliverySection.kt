package com.app.mealflow.feature.delivery

import com.app.mealflow.core.ui.tx
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.DeliveryTrackingDto
import com.app.mealflow.core.network.userMessage
import com.app.mealflow.core.network.EmployeeDto
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.UiState
import com.app.mealflow.core.ui.extra
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf
import kotlinx.coroutines.delay

private val STEPS = listOf("ASSIGNED", "PICKED_UP", "EN_ROUTE", "ARRIVED", "DELIVERED")

private fun statusRes(status: String): Int = when (status) {
    "ASSIGNED" -> R.string.delivery_status_ASSIGNED
    "PICKED_UP" -> R.string.delivery_status_PICKED_UP
    "EN_ROUTE" -> R.string.delivery_status_EN_ROUTE
    "ARRIVED" -> R.string.delivery_status_ARRIVED
    "DELIVERED" -> R.string.delivery_status_DELIVERED
    else -> R.string.delivery_status_FAILED
}

/**
 * Everything about getting the order to the employee: who drives, each step with its time, when it was handed over, the route driven
 * on a map and the estimated arrival. Before a driver is assigned it says so; the manager can assign one right here.
 */
@Composable
fun DeliverySection(container: AppContainer, orderId: String, orderStatus: String) {
    val vm = rememberLoader("delivery-$orderId") { container.delivery.trackingOrNull(orderId) }
    LaunchedEffect(orderId) { while (true) { delay(15_000); vm.load() } }        // live: the driver's position moves
    val state by vm.state.collectAsStateWithLifecycle()
    val session by container.sessionStore.session.collectAsStateWithLifecycle(initialValue = null)
    var assigning by remember { mutableStateOf(false) }

    SectionCard {
        Text(stringResource(R.string.delivery_title), style = MaterialTheme.typography.titleMedium)
        when (val st = state) {
            UiState.Loading -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            is UiState.Error -> Text(st.error.userMessage(androidx.compose.ui.platform.LocalContext.current), color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                val d = st.data
                if (d == null) {
                    // The line has to match where the order actually is. Telling someone a driver is assigned "when the
                    // order is ready" while the card underneath already says it is ready reads like a mistake.
                    val noDriver = when (orderStatus) {
                        "READY" -> stringResource(R.string.delivery_waiting_driver)
                        "SUBMITTED", "ACCEPTED", "PREPARING" -> stringResource(R.string.delivery_none_yet)
                        else -> stringResource(R.string.delivery_no_driver)
                    }
                    Text(noDriver, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (session?.isStaff == true && orderStatus == "READY") {
                        Button(onClick = { assigning = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.delivery_assign)) }
                    }
                } else DeliveryDetails(d)
            }
        }
    }
    if (assigning) AssignDriverDialog(container, orderId, onDismiss = { assigning = false }, onDone = { assigning = false; vm.load() })
}

@Composable
private fun DeliveryDetails(d: DeliveryTrackingDto) {
    val context = LocalContext.current
    val finished = d.status == "DELIVERED" || d.status == "FAILED"
    val statusColor = when (d.status) { "DELIVERED" -> MaterialTheme.extra.success; "FAILED" -> MaterialTheme.colorScheme.error; else -> MaterialTheme.extra.info }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(d.driverName?.let { stringResource(R.string.delivery_driver, it) }.orEmpty(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        StatusChip(stringResource(statusRes(d.status)), statusColor)
    }

    val deliveredAt = d.events.lastOrNull { it.status == "DELIVERED" }?.at
    if (deliveredAt != null) {
        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.extra.successContainer) {
            Text(stringResource(R.string.delivery_delivered_at, formatInstant(deliveredAt)), Modifier.fillMaxWidth().padding(Spacing.sm),
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.extra.onSuccessContainer)
        }
    } else if (d.etaMinutes != null && !finished) {
        Text(stringResource(R.string.eta_about_minutes, d.etaMinutes, "%.1f km".format((d.distanceMeters ?: 0) / 1000.0)),
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }

    // each step with the time it happened; steps not reached yet are greyed out
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.padding(top = Spacing.xs)) {
        STEPS.forEach { step ->
            val at = d.events.firstOrNull { it.status == step }?.at
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Box(Modifier.size(14.dp).clip(CircleShape).let { it }.then(Modifier), contentAlignment = Alignment.Center) {
                    Surface(Modifier.size(14.dp), shape = CircleShape, color = if (at != null) MaterialTheme.extra.success else MaterialTheme.colorScheme.outlineVariant) {}
                }
                Text(stringResource(statusRes(step)), style = MaterialTheme.typography.bodyMedium,
                    color = if (at != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (at != null) Text(formatInstant(at), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        d.events.firstOrNull { it.status == "FAILED" }?.let { failed ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Surface(Modifier.size(14.dp), shape = CircleShape, color = MaterialTheme.colorScheme.error) {}
                Text(stringResource(R.string.delivery_status_FAILED), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                Text(formatInstant(failed.at), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    val driver = if (d.latitude != null && d.longitude != null) LatLng(d.latitude, d.longitude) else null
    val destination = d.destination?.let { LatLng(it.latitude, it.longitude) }
    if (driver != null || destination != null) {
        DeliveryMap(driver = if (finished) null else driver, destination = destination, path = d.path.map { LatLng(it.latitude, it.longitude) },
            driverLabel = stringResource(R.string.map_driver), destinationLabel = d.destination?.label?.takeIf { it.isNotBlank() } ?: stringResource(R.string.map_destination),
            modifier = Modifier.padding(top = Spacing.xs))
    }
    if (driver == null && !finished) Text(stringResource(R.string.delivery_waiting_location), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (driver != null && !finished) {
        OutlinedButton(onClick = {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${driver.latitude},${driver.longitude}?q=${driver.latitude},${driver.longitude}(MealFlow)")))
        }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.delivery_open_maps)) }
    }
}

@Composable
private fun AssignDriverDialog(container: AppContainer, orderId: String, onDismiss: () -> Unit, onDone: () -> Unit) {
    val actions = rememberActions()
    val toast = toastOf()
    var drivers by remember { mutableStateOf<List<EmployeeDto>?>(null) }
    var chosen by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { drivers = runCatching { container.admin.drivers() }.getOrDefault(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delivery_pick_driver)) },
        text = {
            val list = drivers
            when {
                list == null -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                list.isEmpty() -> Text(stringResource(R.string.delivery_no_drivers))
                else -> Column {
                    list.forEach { e ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = chosen == e.userId, onClick = { chosen = e.userId })
                            Text(e.fullName)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = chosen != null, onClick = {
                actions.run(onSuccess = { toast(tx("Done", "تم")); onDone() }) { container.delivery.assign(orderId, chosen!!) }
            }) { Text(stringResource(R.string.delivery_assign)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
