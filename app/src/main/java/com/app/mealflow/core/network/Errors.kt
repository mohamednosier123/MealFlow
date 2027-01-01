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

    val body = runCatching {
        Json.parseToJsonElement(response()?.errorBody()?.string().orEmpty()).jsonObject
    }.getOrNull()
    val detail = body?.get("detail")?.jsonPrimitive?.content.orEmpty()
    // The server names the refusal in a field of its own. A build that predates it put the code in front of the text,
    // so the prefix is read as a code too - and a plain sentence can never match one.
    val refusal = (body?.get("code")?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { detail.substringBefore(':').trim() })
        .uppercase()

    return when {
        refusal == "ITEM_UNAVAILABLE" -> context.getString(R.string.err_item_unavailable, detail.substringAfter(":").trim().ifBlank { detail })
        refusal == "VENDOR_INACTIVE" -> context.getString(R.string.err_vendor_inactive)
        refusal == "NO_VENDOR_PHONE" -> context.getString(R.string.contact_no_phone)
        refusal == "ORDER_NOT_CANCELLABLE" -> context.getString(R.string.err_not_cancellable)
        // A week of cash orders is still open: the office boy has to close it before another one starts.
        // the server renamed the code; both spellings are accepted until every build in the field is updated
        refusal == "CREDIT_WEEK_UNSETTLED" || refusal == "CASH_IN_A_WEEK_UNSETTLED" -> context.getString(R.string.err_credit_week_open)
        refusal == "CANNOT_DEACTIVATE_YOURSELF" -> context.getString(R.string.err_deactivate_self)
        // The week's cash was already taken: the second press says so instead of collecting it again.
        refusal == "ALREADY_COLLECTED" -> context.getString(R.string.err_already_collected)
        // A closed order says how it closed, not why a rule about timing does not apply to it.
        refusal == "ORDER_ALREADY_CANCELLED" -> context.getString(R.string.err_order_cancelled)
        refusal == "ORDER_ALREADY_REJECTED" -> context.getString(R.string.err_order_rejected)
        refusal == "ORDER_ALREADY_DELIVERED" -> context.getString(R.string.err_order_delivered)
        refusal == "ORDER_NOT_EDITABLE" -> context.getString(R.string.err_not_editable)
        refusal == "ORDER_CUTOFF_PASSED" -> context.getString(R.string.err_cutoff_passed)
        refusal == "NOT_DELIVERED" -> context.getString(R.string.err_not_delivered_yet)
        refusal == "QUOTATION_OUTDATED" -> context.getString(R.string.err_quote_outdated)
        refusal == "NO_QUOTATION" -> context.getString(R.string.err_no_quotation)
        refusal == "AMOUNT_DECIMALS_INVALID" -> context.getString(R.string.err_amount_decimals)
        refusal == "OFFER_PRICE_INVALID" || refusal == "PRICE_INVALID" -> context.getString(R.string.err_price_positive)
        // Any other repeated action: one sentence for the family, so a new code never arrives as English.
        refusal.startsWith("ALREADY_") -> context.getString(R.string.err_already_done)
        // A state that does not allow the action, and the handful of refusals a person can actually reach: said as a
        // sentence, never as the server's "REQUESTED -> READY" or its own English wording.
        refusal == "INVALID_TRANSITION" -> context.getString(R.string.err_invalid_transition)
        refusal == "NOT_WEEK_CASH" -> context.getString(R.string.err_not_week_cash)
        refusal == "RESERVATION_NOT_DELIVERABLE" -> context.getString(R.string.err_reservation_not_deliverable)
        refusal == "PAYMENT_EXCEEDS_OUTSTANDING" -> context.getString(R.string.err_payment_exceeds)
        refusal == "NO_APPROVED_PRICE" -> context.getString(R.string.err_no_approved_price)
        refusal == "CATERING_ALREADY_PAID" -> context.getString(R.string.err_catering_paid)
        refusal == "CATERING_NOT_OPEN_FOR_OFFERS" -> context.getString(R.string.err_catering_closed)
        // The refusals the server names by code since round 8: a missing record, a role that may not, a body the
        // server could not accept.
        refusal == "VALIDATION_FAILED" -> context.getString(R.string.err_validation)
        refusal == "ORDER_NOT_FOUND" || refusal == "NOT_FOUND" -> context.getString(R.string.err_not_found)
        refusal == "OFFICE_STAFF_ONLY" -> context.getString(R.string.err_office_staff_only)
        refusal == "NO_EMPLOYEE_PROFILE" -> context.getString(R.string.err_no_profile)
        refusal == "AUTHENTICATION_REQUIRED" || refusal == "UNAUTHORIZED" -> context.getString(R.string.err_auth_required)
        // A 404 with no body at all is not this backend: the address is wrong, which is a different thing to fix.
        body == null && code() == 404 -> context.getString(R.string.err_bad_address)
        code() == 401 -> context.getString(R.string.err_login)
        code() == 403 -> context.getString(R.string.err_forbidden)
        code() == 404 -> context.getString(R.string.err_not_found)
        code() in 500..599 -> context.getString(R.string.err_server_down, code())
        // A refusal this build has no sentence for: the polite one, never the server's own English text.
        code() in 400..499 -> RefusalCatalogue.of(refusal) ?: context.getString(R.string.err_refused)
        else -> context.getString(R.string.err_generic)
    }
}
