package com.app.mealflow.feature.orders

import com.app.mealflow.core.ui.localizedName
import com.app.mealflow.core.ui.t
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import com.app.mealflow.core.ui.extra
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.app.mealflow.R
import com.app.mealflow.core.network.OrderDto
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.formatInstant
import com.app.mealflow.core.ui.label

@Composable
fun statusLabel(status: String): String {
    val code = status.trim().uppercase()
    return when (code) {
        "OPEN" -> stringResource(R.string.status_OPEN)
        "SHARED" -> stringResource(R.string.status_SHARED)
        "SUBMITTED" -> stringResource(R.string.status_SUBMITTED)
        "ACCEPTED" -> stringResource(R.string.status_ACCEPTED)
        "REJECTED" -> stringResource(R.string.status_REJECTED)
        "CANCELLED" -> stringResource(R.string.status_CANCELLED)
        "PREPARING" -> stringResource(R.string.status_PREPARING)
        "READY" -> stringResource(R.string.status_READY)
        "DELIVERED" -> stringResource(R.string.status_DELIVERED)
        else -> com.app.mealflow.core.ui.unknownCodeLabel(status)
    }
}

/** The money state of an order, in the reader's language; a code this build has not met still reads as words. */
@Composable
fun paymentLabel(status: String): String = com.app.mealflow.core.ui.paymentStateLabel(status)

@Composable
fun statusColor(status: String): Color = when (status) {
    "OPEN", "SHARED", "SUBMITTED" -> MaterialTheme.extra.info
    "ACCEPTED", "READY", "DELIVERED" -> MaterialTheme.extra.success
    "PREPARING" -> MaterialTheme.extra.warning
    "REJECTED", "CANCELLED" -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun OrderRow(order: OrderDto, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SectionCard(modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(order.vendorName.localizedName(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            StatusChip(statusLabel(order.status), statusColor(order.status))
        }
        // the amount gets its own line-end slot and never wraps; the long list of dishes takes the full width underneath
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(formatInstant(order.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(order.employeePays.label(), style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 12.dp))
        }
        Text(order.lines.joinToString { com.app.mealflow.core.ui.bidi("${it.name.localizedName()} × ${com.app.mealflow.core.ui.latin(it.quantity)}") + (it.options?.let { o -> " ($o)" } ?: "") }, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        // what this order needs from the person, or what is happening to it: the list should not be a dead end
        val hint = orderHint(order.status)
        if (hint.isNotBlank()) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
}

/** One short line under each order in the list: what is happening, or what the person can do next. */
@androidx.compose.runtime.Composable
private fun orderHint(status: String): String = when (status) {
    "SUBMITTED" -> t("Waiting for the restaurant to accept", "مستني المطعم يقبل")
    "ACCEPTED" -> t("Accepted, the kitchen starts next", "اتقبل، والمطبخ هيبدأ")
    "PREPARING" -> t("Being prepared", "بيتحضّر")
    "READY" -> t("Ready for a driver", "جاهز للسواق")
    "OUT_FOR_DELIVERY" -> t("On the way to you", "في الطريق إليك")
    "DELIVERED" -> t("Delivered · tap to rate", "اتسلّم · اضغط للتقييم")
    "REJECTED" -> t("Refused · nothing was charged", "مرفوض · مفيش خصم")
    "CANCELLED" -> t("Cancelled", "ملغي")
    else -> ""
}
