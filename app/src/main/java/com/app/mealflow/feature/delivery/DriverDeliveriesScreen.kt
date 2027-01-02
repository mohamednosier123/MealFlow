package com.app.mealflow.feature.delivery

import com.app.mealflow.core.ui.tx
import androidx.compose.ui.res.stringResource
import com.app.mealflow.R
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.content.ContextCompat.startForegroundService
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.*
import com.app.mealflow.core.ui.*
import com.app.mealflow.core.ui.t

@Composable
fun DriverDeliveriesScreen(container: AppContainer) {
    val context=LocalContext.current
    var liveLocation by rememberSaveable { mutableStateOf(false) }
    val locationPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if(grants[Manifest.permission.ACCESS_FINE_LOCATION]==true || grants[Manifest.permission.ACCESS_COARSE_LOCATION]==true){
            val intent=Intent(context,DriverLocationService::class.java).setAction(DriverLocationService.ACTION_START)
            startForegroundService(context,intent)
            liveLocation=true
        }
    }
    val vm=rememberLoader("driver-deliveries") { container.delivery.myDeliveries() }
    // The pool of ready orders nobody has taken. It is the driver's first stop: take one, then deliver it.
    val poolVm=rememberLoader("driver-pool") { container.delivery.availableDeliveries() }
    // The cash on the order he is carrying: the driver is the one who takes it, so the driver is the one who says he has
    // it. The office boy has nothing to do with restaurant orders.
    val cashVm=rememberLoader("driver-cash") { container.payments.cashQueue() }
    val cashRows=(cashVm.state.collectAsStateWithLifecycle().value as? UiState.Success<List<CashToCollectDto>>)?.data.orEmpty()
    val actions=rememberActions()
    val toast=toastOf()
    ScreenScaffold(title=t("My deliveries", "توصيلاتي"),actions={
        TextButton(onClick={
            if(liveLocation){
                context.startService(Intent(context,DriverLocationService::class.java).setAction(DriverLocationService.ACTION_STOP))
                liveLocation=false
            }else{
                val fine=ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
                val coarse=ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
                if(fine||coarse){
                    startForegroundService(context,Intent(context,DriverLocationService::class.java).setAction(DriverLocationService.ACTION_START))
                    liveLocation=true
                }else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        }){Text(if(liveLocation) t("Stop live GPS", "وقّف الموقع المباشر") else t("Start live GPS", "شغّل الموقع المباشر"))}
    }) { padding ->
        StateContent(vm,Modifier.padding(padding)) { deliveries ->
            // One list, with the pool on top of it: two lists side by side in the same screen meant the second one
            // drew over the first and the pool was invisible.
            LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                item { PoolSection(poolVm, container, onTaken = { poolVm.load(); vm.load() }) }
                if (deliveries.isEmpty()) item { Text(t("No deliveries assigned to you yet.", "مفيش توصيلات متعيّنة لك لسه."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(deliveries.sortedBy { it.status in setOf("DELIVERED", "FAILED", "CANCELLED") },key={it.id}) { delivery ->
                    // What the driver needs to recognise the job: the restaurant it comes from and where it goes. The
                    // order's own id sat on this line before, and an id tells a driver nothing.
                    val orderVm = rememberLoader("driver-order-${delivery.id}") { container.orders.order(delivery.orderId) }
                    val order = (orderVm.state.collectAsStateWithLifecycle().value as? UiState.Success)?.data
                    SectionCard {
                        Text(order?.vendorName ?: t("Delivery", "توصيلة"),style=MaterialTheme.typography.titleMedium)
                        order?.deliveryLabel?.takeIf { it.isNotBlank() }?.let { place ->
                            Text(t("To ", "إلى ") + place, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(t("Status: ", "الحالة: ") + deliveryStatusLabel(delivery.status))
                        // A finished delivery has nothing left to do, so it says so and keeps no controls.
                        val finished = delivery.status in setOf("DELIVERED", "FAILED", "CANCELLED")
                        if (finished) {
                            Text(
                                when (delivery.status) {
                                    "DELIVERED" -> t("Done. Nothing else to do here.", "خلصت. مفيش حاجة تانية عليك هنا.")
                                    "FAILED" -> t("Recorded as failed. The office will call you.", "اتسجلت كفاشلة. المكتب هيكلمك.")
                                    else -> t("Cancelled before pickup.", "اتلغت قبل الاستلام.")
                                },
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                delivery.estimatedAt?.let { t("ETA: $it", "الوصول المتوقع: $it") } ?: t("The kitchen has not set a time yet.", "المطبخ لسه ما حدّدش وقت الوصول."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val nextStatus=when(delivery.status){
                            "ASSIGNED" -> "PICKED_UP"
                            "PICKED_UP" -> "EN_ROUTE"
                            "EN_ROUTE" -> "ARRIVED"
                            "ARRIVED" -> "DELIVERED"
                            else -> null
                        }
                        if(nextStatus!=null) Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick={
                                actions.run(onSuccess={vm.load();toast(tx("Status updated", "تم تحديث الحالة"))}) {
                                    container.delivery.updateStatus(delivery.id,nextStatus)
                                }
                            }) { Text(nextStatusLabel(nextStatus)) }
                            TextButton(onClick={
                                actions.run(onSuccess={vm.load();toast(tx("Delivery marked failed", "تم تسجيل التوصيل كفاشل"))}) {
                                    container.delivery.updateStatus(delivery.id,"FAILED")
                                }
                            }) { Text(t("Failed", "فشل")) }
                        }
                        val cashToTake=cashRows.firstOrNull { it.orderId==delivery.orderId && it.cashCollectedAt==null }
                        if(!finished && cashToTake!=null) {
                            Button(
                                onClick={ actions.run(onSuccess={ cashVm.load(); toast(tx("Cash recorded", "تم تسجيل استلام الكاش")) }) {
                                    container.payments.cashCollected(cashToTake.id)
                                } },
                                modifier=Modifier.fillMaxWidth().padding(top=4.dp)
                            ) { Text(t("I took the cash", "استلمت الكاش")) }
                        }
                    }
                }
            }
        }
    }
}

/** The server's delivery states in the reader's language; the code itself means nothing to a driver. */
@androidx.compose.runtime.Composable
private fun deliveryStatusLabel(status: String): String = when (status.uppercase()) {
    "ASSIGNED" -> t("assigned", "مُسند")
    "PICKED_UP" -> t("picked up", "تم الاستلام")
    "EN_ROUTE" -> t("on the way", "في الطريق")
    "ARRIVED" -> t("arrived", "وصل")
    "DELIVERED" -> t("delivered", "تم التسليم")
    "FAILED" -> t("failed", "فشل")
    else -> com.app.mealflow.core.ui.unknownCodeLabel(status)
}

/** The next step as an action a driver would say out loud. */
@androidx.compose.runtime.Composable
private fun nextStatusLabel(next: String): String = when (next) {
    "PICKED_UP" -> t("Mark picked up", "علّم: استلمت الطلب")
    "EN_ROUTE" -> t("Mark on the way", "علّم: في الطريق")
    "ARRIVED" -> t("Mark arrived", "علّم: وصلت")
    "DELIVERED" -> t("Mark delivered", "علّم: سلّمت")
    else -> t("Mark ", "علّم ") + next.replace('_', ' ').lowercase()
}

/**
 * Orders that are ready and waiting: the driver sees what he can take, and takes one. Nothing is assigned to him
 * behind his back, and an order another driver took a second earlier simply disappears from the list.
 */
@Composable
private fun PoolSection(
    vm: com.app.mealflow.core.ui.LoadViewModel<List<AvailableDeliveryDto>>,
    container: AppContainer,
    onTaken: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = rememberActions()
    val toast = toastOf()
    val list = (state as? UiState.Success)?.data.orEmpty()
    if (list.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t("Available for delivery", "متاح للتوصيل"), style = MaterialTheme.typography.titleMedium)
        list.forEach { item ->
            SectionCard {
                Text(item.vendorName, style = MaterialTheme.typography.titleMedium)
                Text(t("For ", "لـ ") + item.employeeName, style = MaterialTheme.typography.bodySmall)
                Text(t("Delivery fee ", "أجر التوصيل ") + egp(item.deliveryFee.toString()), style = MaterialTheme.typography.bodySmall)
                item.readySince?.let {
                    Text(
                        t("Ready since ", "جاهز من ") + formatInstant(it),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { actions.run(onSuccess = { toast(tx("Taken", "الطلب بقى معاك")); onTaken() }) { container.delivery.claim(item.orderId) } },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) { Text(t("Take this delivery", "استلم التوصيلة")) }
            }
        }
    }
}
