package com.app.mealflow.feature.office

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.app.mealflow.core.network.OfficeLocationDto
import com.app.mealflow.core.network.OfficeSettingsDto
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.extra
import java.util.Locale
import com.app.mealflow.core.ui.money

/** Picks the Arabic or the English text for the language the app is showing, so each screen keeps both wordings side by side. */
@Composable
fun t(en: String, ar: String): String = if (LocalConfiguration.current.locales[0].language == "ar") ar else en

@androidx.compose.runtime.Composable
fun egp(v: Double?): String = if (v == null) "—" else money(v.toString()) + " " + androidx.compose.ui.res.stringResource(com.app.mealflow.R.string.currency_egp)

/**
 * A price as a person should read it: a zero price is free, not "0.00". The office gives some things away, and showing
 * a zero looks like a missing price or a mistake.
 */
@Composable
fun priceLabel(v: Double?): String = when {
    v == null -> "—"
    v.compareTo(0.0) == 0 -> t("Free", "مجاني")
    else -> egp(v)
}

@Composable
fun priceLabel(v: java.math.BigDecimal?): String = priceLabel(v?.toDouble())

@Composable
fun statusLabel(status: String): String = when (status) {
    "PENDING" -> t("Waiting for the office", "في انتظار المكتب")
    "ACCEPTED" -> t("Accepted", "تم القبول")
    "PREPARING" -> t("Being prepared", "جاري التجهيز")
    "READY_FOR_DELIVERY" -> t("Ready", "جاهز")
    "OUT_FOR_DELIVERY" -> t("On the way", "في الطريق")
    "DELIVERED" -> t("Delivered", "تم التسليم")
    "RECEIVED" -> t("Received by the employee", "استلمه الموظف")
    "CANCELLED" -> t("Cancelled", "ملغي")
    "REJECTED" -> t("Rejected", "مرفوض")
    "REQUESTED" -> t("Requested", "تم الطلب")
    "UNDER_REVIEW" -> t("Under review", "قيد المراجعة")
    "PRICE_PROPOSED" -> t("Price waiting for you", "سعر في انتظار موافقتك")
    "APPROVED" -> t("Price approved", "تمت الموافقة على السعر")
    "PURCHASING" -> t("Being bought", "جاري الشراء")
    "READY" -> t("Ready", "جاهز")
    "UNAVAILABLE" -> t("Not available", "غير متاح")
    "RETURNED" -> t("Returned", "مرتجع")
    // The office subscriptions and their invoices: their own words, not the raw code on a chip.
    "ACTIVE" -> t("Active", "نشط")
    "PAUSED" -> t("Paused", "موقوف")
    "ENDED" -> t("Ended", "منتهي")
    "ISSUED" -> t("Invoiced", "اتصدرت فاتورة")
    "PAID" -> t("Paid", "مدفوع")
    "VOID" -> t("Void", "ملغي")
    "PENDING" -> t("Waiting", "في الانتظار")
    "CONFIRMED" -> t("Confirmed", "متأكد")
    "SKIPPED" -> t("Skipped", "متخطي")
    else -> com.app.mealflow.core.ui.unknownCodeLabel(status)
}

@Composable
fun statusColor(status: String): Color = when (status) {
    "DELIVERED" -> MaterialTheme.extra.success
    "CANCELLED", "REJECTED", "UNAVAILABLE" -> MaterialTheme.colorScheme.error
    "RETURNED" -> MaterialTheme.extra.warning
    "PRICE_PROPOSED" -> MaterialTheme.extra.warning
    "PENDING", "REQUESTED", "UNDER_REVIEW" -> MaterialTheme.extra.info
    else -> MaterialTheme.colorScheme.primary
}

@Composable fun OfficeStatusChip(status: String) = StatusChip(statusLabel(status), statusColor(status))

/** Where one offered price stands, in the person's language: live, accepted, refused, or replaced. */
@Composable
fun quotationStatusLabel(status: String): String = when (status) {
    "PROPOSED" -> t("Waiting for you", "في انتظارك")
    "APPROVED" -> t("Approved", "موافق عليه")
    "DECLINED" -> t("Declined", "مرفوض")
    "SUPERSEDED" -> t("Replaced", "اتغيّر")
    else -> com.app.mealflow.core.ui.unknownCodeLabel(status)
}

@Composable
fun methodLabel(method: String): String = com.app.mealflow.core.ui.paymentMethodLabel(method)

/** A tappable card with an icon, a title and a line of explanation: the entry points of Office Services. */
@Composable
fun OfficeTile(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Where to deliver: the company's locations, indented by how deep they sit. */
@Composable
fun LocationPicker(locations: List<OfficeLocationDto>, selected: String?, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        locations.forEach { l ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selected == l.id, onClick = { onSelect(l.id) })
                Text(l.path.ifBlank { l.name }, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PaymentChooser(settings: OfficeSettingsDto, method: String, onChange: (String) -> Unit,
                    creditTerm: String, onTerm: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // Four ways to pay on one line would squeeze the last chip to a sliver; let them wrap instead.
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            // Three ways, in the order the owner settled: cash now, cash after a week, then on the salary.
            // The server retired IMMEDIATE and folds it into CASH, so it is no longer a chip of its own.
            if (settings.allowCashToProvider || settings.payImmediatelyEnabled) FilterChip(selected = method == "CASH", onClick = { onChange("CASH") }, label = { Text(methodLabel("CASH")) })
            if (settings.allowCreditWeek || settings.allowCreditMonth) FilterChip(selected = method == "CREDIT_WEEK", onClick = { onChange("CREDIT_WEEK") }, label = { Text(methodLabel("CREDIT_WEEK")) })
            if (settings.payLaterEnabled) FilterChip(selected = method == "TAB", onClick = { onChange("TAB") }, label = { Text(methodLabel("TAB")) })
        }
        // the terms the administrator allows, and the end of the week is the default he asked for
        if (method == "CREDIT_WEEK") {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (settings.allowCreditWeek) FilterChip(selected = creditTerm == "WEEK", onClick = { onTerm("WEEK") }, label = { Text(t("End of this week", "آخر الأسبوع")) })
                if (settings.allowCreditMonth) FilterChip(selected = creditTerm == "MONTH", onClick = { onTerm("MONTH") }, label = { Text(t("End of this month", "آخر الشهر")) })
            }
            Text(t("You pay the office boy directly, not the company.", "بتدفع للأوفيس بوي مباشرة، مش للشركة."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
