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
