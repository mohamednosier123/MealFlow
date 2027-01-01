package com.app.mealflow.core.network

import android.content.Context
import com.app.mealflow.R
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException

/** Turns any failure into a short message in the user's language. Backend error codes are mapped to friendly text. */
/** True when the failure is the app not reaching the server at all, rather than the server answering with a refusal. */
fun Throwable.isConnectionFailure(): Boolean =
    this is IOException && this !is HttpException

fun Throwable.userMessage(context: Context): String {
    // Each network failure says what to do next: the address is wrong, the phone is offline, or the server is starting.
    if (this is UnknownHostException) return context.getString(R.string.err_bad_address)
    if (this is SocketTimeoutException) return context.getString(R.string.err_timeout)
    if (this is ConnectException) return context.getString(R.string.err_bad_address)
    if (this is IOException) return context.getString(R.string.err_no_internet)
    if (this !is HttpException) return context.getString(R.string.err_generic)

    val detail = runCatching {
        Json.parseToJsonElement(response()?.errorBody()?.string().orEmpty()).jsonObject["detail"]?.jsonPrimitive?.content
    }.getOrNull().orEmpty()

    return when {
        detail.startsWith("ITEM_UNAVAILABLE") -> context.getString(R.string.err_item_unavailable, detail.substringAfter(":").trim())
        detail.startsWith("VENDOR_INACTIVE") -> context.getString(R.string.err_vendor_inactive)
        detail.startsWith("NO_VENDOR_PHONE") -> context.getString(R.string.contact_no_phone)
        detail.startsWith("ORDER_NOT_CANCELLABLE") -> context.getString(R.string.err_not_cancellable)
        // A week of cash orders is still open: the office boy has to close it before another one starts.
        // the server renamed the code; both spellings are accepted until every build in the field is updated
        detail.startsWith("CREDIT_WEEK_UNSETTLED") || detail.startsWith("CASH_IN_A_WEEK_UNSETTLED") -> context.getString(R.string.err_credit_week_open)
        detail.startsWith("CANNOT_DEACTIVATE_YOURSELF") -> context.getString(R.string.err_deactivate_self)
        // The week's cash was already taken: the second press says so instead of collecting it again.
        detail.startsWith("ALREADY_COLLECTED") -> context.getString(R.string.err_already_collected)
        // A closed order says how it closed, not why a rule about timing does not apply to it.
        detail.startsWith("ORDER_ALREADY_CANCELLED") -> context.getString(R.string.err_order_cancelled)
        detail.startsWith("ORDER_ALREADY_REJECTED") -> context.getString(R.string.err_order_rejected)
        detail.startsWith("ORDER_ALREADY_DELIVERED") -> context.getString(R.string.err_order_delivered)
        detail.startsWith("ORDER_NOT_EDITABLE") -> context.getString(R.string.err_not_editable)
        detail.startsWith("ORDER_CUTOFF_PASSED") -> context.getString(R.string.err_cutoff_passed)
        detail.startsWith("NOT_DELIVERED") -> context.getString(R.string.err_not_delivered_yet)
        detail.startsWith("QUOTATION_OUTDATED") -> context.getString(R.string.err_quote_outdated)
        detail.startsWith("NO_QUOTATION") -> context.getString(R.string.err_no_quotation)
        detail.startsWith("AMOUNT_DECIMALS_INVALID") -> context.getString(R.string.err_amount_decimals)
        detail.startsWith("OFFER_PRICE_INVALID") || detail.startsWith("PRICE_INVALID") -> context.getString(R.string.err_price_positive)
        // Any other repeated action: one sentence for the family, so a new code never arrives as English.
        detail.startsWith("ALREADY_") -> context.getString(R.string.err_already_done)
        // A state that does not allow the action, and the handful of refusals a person can actually reach: said as a
        // sentence, never as the server's "REQUESTED -> READY" or its own English wording.
        detail.startsWith("INVALID_TRANSITION") -> context.getString(R.string.err_invalid_transition)
        detail.startsWith("NOT_WEEK_CASH") -> context.getString(R.string.err_not_week_cash)
        detail.startsWith("RESERVATION_NOT_DELIVERABLE") -> context.getString(R.string.err_reservation_not_deliverable)
        detail.startsWith("PAYMENT_EXCEEDS_OUTSTANDING") -> context.getString(R.string.err_payment_exceeds)
        detail.startsWith("NO_APPROVED_PRICE") -> context.getString(R.string.err_no_approved_price)
        detail.startsWith("CATERING_ALREADY_PAID") -> context.getString(R.string.err_catering_paid)
        detail.startsWith("CATERING_NOT_OPEN_FOR_OFFERS") -> context.getString(R.string.err_catering_closed)
        code() == 401 -> context.getString(R.string.err_login)
        code() == 403 -> context.getString(R.string.err_forbidden)
        // The app only calls fixed paths, so a 404 means the address is not this backend.
        code() == 404 -> context.getString(R.string.err_bad_address)
        code() in 500..599 -> context.getString(R.string.err_server_down, code())
        detail.matches(Regex("^[A-Z_]+:.*")) && code() in 400..499 -> detail.substringAfter(":").trim()
        detail.isNotBlank() && code() in 400..499 -> detail
        else -> context.getString(R.string.err_generic)
    }
}
