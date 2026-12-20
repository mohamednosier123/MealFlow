package com.app.mealflow.feature.orders

import com.app.mealflow.core.ui.extra
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.OrderDto
import com.app.mealflow.core.ui.Divider
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf
import kotlinx.coroutines.delay

private val STEPS = listOf("SUBMITTED", "ACCEPTED", "PREPARING", "READY", "DELIVERED")

@Composable
fun OrderDetailScreen(orderId: String, container: AppContainer, onBack: () -> Unit, onOpenGroup: (String) -> Unit) {
    val vm = rememberLoader("order-$orderId") { container.orders.order(orderId) }
    val paymentBalanceVm = rememberLoader("payment-balance-$orderId") { container.payments.balance(orderId) }
    LaunchedEffect(orderId) { while (true) { delay(15_000); vm.load(); paymentBalanceVm.load() } }   // live tracking
    val actions = rememberActions()
    val toast = toastOf()
    val cancelledText = stringResource(R.string.order_cancelled)

    ScreenScaffold(title = stringResource(R.string.order_details), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { order ->
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    SectionCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(order.vendorName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            StatusChip(statusLabel(order.status), statusColor(order.status))
                        }
                        Text(formatInstant(order.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.padding(top = 8.dp)) { StatusChip(paymentLabel(order.paymentStatus), MaterialTheme.colorScheme.tertiary) }
                    }
                }
                item { Timeline(order) }
                if (order.status in listOf("READY", "DELIVERED")) {
                    item { DeliveryTrackingCard(container, order.id) }
                }
                if (order.status in listOf("SUBMITTED", "ACCEPTED", "PREPARING", "READY")) {
                    item { ContactVendorCard(container, "ORDER", order.id, order.vendorName, active = true) }
                }
                if (order.status in listOf("SUBMITTED", "ACCEPTED", "PREPARING")) {
                    item {
                        SectionCard {
                            Text(stringResource(R.string.share_order), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.share_order_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(
                                onClick = { actions.run { onOpenGroup(container.orders.share(order.id).id) } },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            ) { Text(stringResource(R.string.share_order)) }
                        }
                    }
                }
                item {
                    SectionCard {
                        order.lines.forEach { LabeledRow("${it.quantity} x ${it.name}" + (it.options?.let { o -> " ($o)" } ?: ""), it.total.label()) }
                        Divider()
                        LabeledRow(stringResource(R.string.items_total), order.itemsTotal.label())
                        LabeledRow(stringResource(R.string.delivery_fee), order.deliveryFee.label())
                        LabeledRow(stringResource(R.string.company_subsidy), "- " + order.companySubsidy.label())
                        Divider()
                        LabeledRow(stringResource(R.string.you_pay), order.employeePays.label(), emphasized = true)
                    }
                }
                if(order.paymentStatus!="PAID" && order.status !in listOf("CANCELLED","REJECTED")) {
                    item {
                        StateContent(paymentBalanceVm) { balance ->
                            SectionCard {
                                Text("Settle your contribution",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                Text("Remaining: ${"%.2f".format(balance.remaining)} EGP")
                                if(balance.remaining>0.0) {
                                    Button(onClick={
                                        actions.run(onSuccess={toast("Cash collection requested");paymentBalanceVm.load();vm.load()}) {
                                            container.payments.create("CASH",balance.remaining,order.id)
                                        }
                                    },modifier=Modifier.fillMaxWidth()){Text("Pay by cash")}
                                    OutlinedButton(onClick={
                                        actions.run(onSuccess={toast("Payroll deduction requested");paymentBalanceVm.load();vm.load()}) {
                                            container.payments.create("PAYROLL",balance.remaining,order.id)
                                        }
                                    },modifier=Modifier.fillMaxWidth()){Text("Deduct from payroll")}
                                } else {
                                    Text("A payment is already pending confirmation or the order is fully settled.",style=MaterialTheme.typography.bodySmall)
                                    if(order.paymentStatus!="PAID") TextButton(onClick={
                                        actions.run(onSuccess={paymentBalanceVm.load();toast("Pending payment request cancelled")}) {
                                            container.payments.cancelPending(order.id)
                                        }
                                    }){Text("Cancel pending payment request")}
                                }
                            }
                        }
                    }
                }
                order.note?.let { note -> item { SectionCard { Text(note, style = MaterialTheme.typography.bodyMedium) } } }
                if (order.status == "SUBMITTED") {
                    item {
                        OutlinedButton(
                            onClick = { actions.run(onSuccess = { toast(cancelledText); vm.load() }) { container.orders.cancel(order.id) } },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.cancel_order)) }
                    }
                }
            }
        }
    }
}

/** The five steps of a delivery, top to bottom; reached steps are highlighted. Rejected and cancelled orders show no timeline. */
@Composable
private fun Timeline(order: OrderDto) {
    if (order.status == "REJECTED" || order.status == "CANCELLED" || order.status == "SHARED") return
    val reached = STEPS.indexOf(order.status)
    SectionCard {
        STEPS.forEachIndexed { index, step ->
            val on = index <= reached
            val color = if (on) statusColor(step) else MaterialTheme.colorScheme.outlineVariant
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(14.dp).background(color, androidx.compose.foundation.shape.CircleShape),
                )
                Text(
                    statusLabel(step), Modifier.padding(start = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (index == reached) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}


@Composable
private fun DeliveryTrackingCard(container: AppContainer, orderId: String) {
    val context=LocalContext.current
    val tracking=rememberLoader("delivery-tracking-$orderId") { container.delivery.tracking(orderId) }
    LaunchedEffect(orderId) { while(true) { kotlinx.coroutines.delay(15_000); tracking.load() } }
    StateContent(tracking) { delivery ->
        SectionCard {
            Text("Delivery tracking",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
            Text("Status: ${delivery.status}")
            if (delivery.etaMinutes != null) {
                Text(stringResource(R.string.eta_about_minutes, delivery.etaMinutes, "%.1f km".format((delivery.distanceMeters ?: 0) / 1000.0)), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            } else Text("ETA: ${delivery.estimatedAt ?: "Not available"}")
            if(delivery.latitude!=null&&delivery.longitude!=null) {
                Text("Last location: ${delivery.latitude}, ${delivery.longitude}",style=MaterialTheme.typography.bodySmall)
                Text("Updated: ${delivery.lastLocationAt ?: "Unknown"}",style=MaterialTheme.typography.bodySmall)
                TextButton(onClick={
                    val uri=Uri.parse("geo:${delivery.latitude},${delivery.longitude}?q=${delivery.latitude},${delivery.longitude}(MealFlow%20driver)")
                    context.startActivity(Intent(Intent.ACTION_VIEW,uri))
                }) { Text("Open driver location in Maps") }
            } else Text("Waiting for the driver to share a location",style=MaterialTheme.typography.bodySmall)
        }
    }
}
