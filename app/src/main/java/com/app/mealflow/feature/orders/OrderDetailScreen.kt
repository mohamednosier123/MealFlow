package com.app.mealflow.feature.orders

import com.app.mealflow.core.ui.tx
import com.app.mealflow.core.ui.localizedName
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import com.app.mealflow.core.ui.UiState
import androidx.compose.runtime.saveable.rememberSaveable
import com.app.mealflow.core.ui.extra
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.app.mealflow.core.network.userMessage
import com.app.mealflow.core.ui.Divider
import com.app.mealflow.core.ui.LabeledRow
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.label
import com.app.mealflow.core.ui.egp
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.toastOf
import kotlinx.coroutines.delay
import com.app.mealflow.core.ui.t

private val STEPS = listOf("SUBMITTED", "ACCEPTED", "PREPARING", "READY", "DELIVERED")

@Composable
fun OrderDetailScreen(orderId: String, container: AppContainer, onBack: () -> Unit, onOpenGroup: (String) -> Unit) {
    val vm = rememberLoader("order-$orderId") { container.orders.order(orderId) }
    val paymentBalanceVm = rememberLoader("payment-balance-$orderId") { container.payments.balance(orderId) }
    // What happened to the money on this order: a refund carries the provider's own reference, or says it has none.
    val paymentsVm = rememberLoader("order-payments-$orderId") { container.payments.orderPayments(orderId) }
    val paymentsState by paymentsVm.state.collectAsStateWithLifecycle()
    val refundedPayment = when (val st = paymentsState) {
        is UiState.Success -> st.data.firstOrNull { it.status.equals("REFUNDED", true) }
        else -> null
    }
    LaunchedEffect(orderId) { while (true) { delay(15_000); vm.load(); paymentBalanceVm.load() } }   // live tracking
    val actions = rememberActions()
    val toast = toastOf()
    val cancelledText = stringResource(R.string.order_cancelled)

    ScreenScaffold(title = stringResource(R.string.order_details), onBack = onBack) { padding ->
        StateContent(vm, Modifier.padding(padding)) { order ->
            var editing by remember(order.id) { mutableStateOf(false) }
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    SectionCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(order.vendorName.localizedName(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            StatusChip(statusLabel(order.status), statusColor(order.status))
                        }
                        Text(formatInstant(order.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        // A cancelled or refused order owes nothing: the chip would have to say "unpaid" about money
                        // nobody will ever pay, so it is not shown at all and the status chip carries the truth.
                        if (order.status !in listOf("CANCELLED", "REJECTED")) {
                            Row(Modifier.padding(top = 8.dp)) { StatusChip(paymentLabel(order.paymentStatus), MaterialTheme.colorScheme.tertiary) }
                        }
                    }
                }
                refundedPayment?.let { refunded ->
                    item {
                        SectionCard {
                            Text(t("The money was refunded", "الفلوس اتردّت"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            LabeledRow(t("Refund", "الاسترداد"), egp(refunded.amount.toString()))
                            // A refund the provider left without a reference is said in words: an empty line reads as a bug.
                            LabeledRow(t("Refund reference", "مرجع الاسترداد"),
                                refunded.refundReference?.takeIf { it.isNotBlank() } ?: t("No reference", "من غير مرجع"))
                        }
                    }
                }
                // Why it ended, in the restaurant's own words. A closed order with no reason reads as an arbitrary one.
                order.cancellationReason?.takeIf { it.isNotBlank() }?.let { why ->
                    item {
                        SectionCard {
                            Text(
                                if (order.status == "REJECTED") t("The restaurant refused this order", "المطعم رفض الطلب ده")
                                else t("The order was cancelled", "الطلب اتلغى"),
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            )
                            Text(why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                // Tracking first: while an order is moving, "where is it" is the question the screen exists to answer.
                if (order.status in listOf("ACCEPTED", "PREPARING", "READY", "DELIVERED")) {
                    item { com.app.mealflow.feature.delivery.DeliverySection(container, order.id, order.status) }
                }
                item { Timeline(order) }
                // Where the order is and what happens next, in one line: a status chip alone leaves the person guessing.
                item {
                    SectionCard {
                        Text(nextStepTitle(order.status), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(nextStepBody(order.status, order.vendorName.localizedName()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (order.status == "DELIVERED") {
                    item { RatingCard(container, order.id) }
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
                        order.lines.forEach { LabeledRow("${it.quantity} x ${it.name.localizedName()}" + (it.options?.let { o -> " ($o)" } ?: ""), it.total.label()) }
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
                                Text(t("Your payment", "دفعتك"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                Text(t("Remaining: ", "الباقي: ") + com.app.mealflow.core.ui.egp(balance.remaining.toString()))
                                if(balance.remaining>0.0) {
                                    // The order was placed one way, so it is paid that way: offering both put a cash
                                    // button on a salary order and a salary button on a cash one.
                                    val cash = order.paymentMode == null || order.paymentMode == "CASH"
                                    if (cash) Button(onClick={
                                        actions.run(onSuccess={toast(tx("Cash collection requested", "تم طلب تحصيل كاش"));paymentBalanceVm.load();vm.load()}) {
                                            container.payments.create("CASH",balance.remaining,order.id)
                                        }
                                    },modifier=Modifier.fillMaxWidth()){Text(t("Pay by cash", "الدفع كاش"))}
                                    else OutlinedButton(onClick={
                                        actions.run(onSuccess={toast(tx("Payroll deduction requested", "تم طلب خصم من الراتب"));paymentBalanceVm.load();vm.load()}) {
                                            container.payments.create("PAYROLL",balance.remaining,order.id)
                                        }
                                    },modifier=Modifier.fillMaxWidth()){Text(t("Deduct from payroll", "خصم من الراتب"))}
                                } else {
                                    Text(t("A payment is already pending confirmation or the order is fully settled.", "في دفعة مستنية التأكيد أو الطلب متسدد بالكامل."),style=MaterialTheme.typography.bodySmall)
                                    if(order.paymentStatus!="PAID") TextButton(onClick={
                                        actions.run(onSuccess={paymentBalanceVm.load();toast(tx("Pending payment request cancelled", "تم إلغاء طلب الدفع المعلق"))}) {
                                            container.payments.cancelPending(order.id)
                                        }
                                    }){Text(t("Cancel pending payment request", "إلغاء طلب الدفع المعلق"))}
                                }
                            }
                        }
                    }
                }
                order.note?.let { note -> item { SectionCard { Text(note, style = MaterialTheme.typography.bodyMedium) } } }
                // The record of what happened to this order, including who closed it and why. Nothing is ever dropped.
                if (order.history.isNotEmpty()) {
                    item {
                        SectionCard {
                            Text(t("Order history", "سجل الطلب"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            order.history.forEach { event ->
                                Column(Modifier.padding(vertical = 4.dp)) {
                                    Text(
                                        statusLabel(event.status) + (event.by?.takeIf { it.isNotBlank() }?.let { " · " + it } ?: ""),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        formatInstant(event.at) + (event.reason?.takeIf { it.isNotBlank() }?.let { " · " + it } ?: ""),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                // Once the kitchen has started, cancelling is no longer the person's own: he asks, and the restaurant
                // answers. The order carries on until it does, so the screen says which of the three it is.
                if (order.status == "PREPARING" || order.status == "READY") {
                    item {
                        val pending = order.cancelRequestStatus == "PENDING"
                        SectionCard {
                            Text(
                                when {
                                    pending -> t("You asked the restaurant to cancel this order. It has not answered yet.", "طلبت من المطعم يلغي الطلب. لسه مردش.")
                                    order.cancelRequestStatus == "REJECTED" -> t("The restaurant refused the cancellation, so the order is going ahead.", "المطعم رفض الإلغاء، فالطلب ماشي عادي.")
                                    else -> t("The kitchen has started preparing, so cancelling is the restaurant's decision now. You can ask it.", "المطبخ بدأ يحضّر، فالإلغاء قرار المطعم دلوقتي. تقدر تطلب منه.")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!pending) OutlinedButton(
                                onClick = { actions.run(onSuccess = { vm.load() }) { container.orders.cancel(order.id) } },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            ) { Text(t("Ask to cancel", "طلب إلغاء")) }
                        }
                    }
                }
                // Cancelling stays open until the cutoff (pickup minus preparation) even if the kitchen started
                // early, and the person is told the exact moment rather than finding a dead button.
                if (OrderTiming.isOpen(order)) {
                    item {
                        val cutoff = OrderTiming.cutoff(order)
                        val open = OrderTiming.canCancel(order)
                        SectionCard {
                            Text(
                                when {
                                    !open -> t("The cancellation time for this order has passed.", "وقت إلغاء الطلب ده عدّى.")
                                    cutoff != null -> t("You can cancel or change it until ", "تقدر تلغي أو تعدّل لحد ") + formatInstant(cutoff.toString())
                                    else -> t("You can cancel or change it until the kitchen starts preparing.", "تقدر تلغي أو تعدّل لحد ما المطبخ يبدأ التحضير.")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (open) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            )
                            if (open) OutlinedButton(
                                onClick = { actions.run(onSuccess = { toast(cancelledText); vm.load() }) { container.orders.cancel(order.id) } },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            ) { Text(stringResource(R.string.cancel_order)) }
                            // Editing follows the same cutoff as cancelling, and the server has the last word.
                            if (OrderTiming.canEdit(order)) {
                                OutlinedButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                    Text(t("Change the order", "عدّل الطلب"))
                                }
                            }
                        }
                    }
                }
            }
            if (editing) {
                OrderEditDialog(
                    order = order,
                    onDismiss = { editing = false },
                    onSave = { lines ->
                        actions.run(onSuccess = { editing = false; vm.load() }) {
                            container.orders.updateLines(order.id, lines, order.note)
                        }
                    },
                )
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




/** Shown once the order is delivered: the only place that records whether the food was actually good. */
@Composable
private fun RatingCard(container: AppContainer, orderId: String) {
    val vm = rememberLoader("rating-$orderId") { container.ratings.forOrder(orderId) }
    val actions = rememberActions()
    val toast = toastOf()
    var food by rememberSaveable { mutableStateOf(0) }
    var delivery by rememberSaveable { mutableStateOf(0) }
    var comment by rememberSaveable { mutableStateOf("") }

    SectionCard {
        Text(t("How was it?", "كان إيه رأيك؟"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        when (val state = vm.state.collectAsStateWithLifecycle().value) {
            is UiState.Success -> {
                val existing = state.data
                if (existing != null) {
                    Text(tx("You rated the food ", "أنت قيّمت الأكل ") + "${existing.foodStars}/5" + (existing.deliveryStars?.let { tx(" and the delivery ", " والتوصيل ") + "$it/5" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium)
                    existing.comment?.let { Text("\u201c$it\u201d", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    Text(t("Food", "الأكل"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { star ->
                            FilterChip(selected = food == star, onClick = { food = star }, label = { Text("$star") })
                        }
                    }
                    Text(t("Delivery", "التوصيل"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { star ->
                            FilterChip(selected = delivery == star, onClick = { delivery = star }, label = { Text("$star") })
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { if (it.length <= 500) comment = it },
                        label = { Text(t("Anything to add? (optional)", "حاجة تحب تضيفها؟ (اختياري)")) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    Button(
                        onClick = {
                            actions.run(onSuccess = { toast(tx("Thanks for rating", "شكرًا على التقييم")); vm.load() }) {
                                container.ratings.rate(orderId, food.coerceAtLeast(1), delivery.takeIf { it > 0 }, comment)
                            }
                        },
                        enabled = food in 1..5,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(com.app.mealflow.core.ui.Dimens.minTouch),
                    ) { Text(t("Send rating", "ابعت التقييم")) }
                }
            }
            is UiState.Error -> Text(state.error.userMessage(androidx.compose.ui.platform.LocalContext.current), color = MaterialTheme.colorScheme.error)
            else -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
    }
}

/** The one sentence that answers "what now?" for every state an order can be in. */
@androidx.compose.runtime.Composable
private fun nextStepTitle(status: String): String = when (status) {
    "SUBMITTED" -> t("Waiting for the restaurant", "مستنيين المطعم يرد")
    "ACCEPTED" -> t("The restaurant accepted your order", "المطعم قبل طلبك")
    "PREPARING" -> t("Being prepared", "بيتحضّر دلوقتي")
    "READY" -> t("Ready, waiting for a driver", "جاهز، مستني السواق")
    "OUT_FOR_DELIVERY" -> t("On the way to you", "في الطريق إليك")
    "DELIVERED" -> t("Delivered", "تم التسليم")
    "REJECTED" -> t("The restaurant could not take it", "المطعم ماقدرش ينفذ الطلب")
    "CANCELLED" -> t("Cancelled", "الطلب ملغي")
    else -> t("Order status", "حالة الطلب")
}

@androidx.compose.runtime.Composable
private fun nextStepBody(status: String, vendor: String): String = when (status) {
    "SUBMITTED" -> t("$vendor has a few minutes to accept. This screen updates on its own.",
                     "$vendor عنده كام دقيقة يقبل الطلب. الشاشة بتتحدث لوحدها.")
    "ACCEPTED" -> t("Next: the kitchen starts preparing it.", "الخطوة الجاية: المطبخ يبدأ التحضير.")
    "PREPARING" -> t("Next: it is packed and handed to a driver.", "الخطوة الجاية: يتجهز ويتسلم لسواق.")
    "READY" -> t("Next: a driver picks it up and heads to you.", "الخطوة الجاية: السواق يستلمه ويطلع لك.")
    "OUT_FOR_DELIVERY" -> t("The driver is on the way. You can follow the location above.",
                            "السواق في الطريق. تقدر تتابع الموقع فوق.")
    "DELIVERED" -> t("Enjoy it. You can rate it below.", "بالهنا والشفا. تقدر تقيّمه تحت.")
    "REJECTED" -> t("Nothing was charged. Order from another restaurant?",
                    "مفيش أي مبلغ اتخصم. تحب تطلب من مطعم تاني؟")
    "CANCELLED" -> t("This order is closed. You can order again any time.", "الطلب ده اتقفل. تقدر تطلب تاني في أي وقت.")
    else -> ""
}
