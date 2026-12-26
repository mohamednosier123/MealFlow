package com.app.mealflow.core.network

import android.content.Context
import com.app.mealflow.R
import java.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException

/** Turns any failure into a short message in the user's language. Backend error codes are mapped to friendly text. */
fun Throwable.userMessage(context: Context): String {
    if (this is IOException) return context.getString(R.string.err_network_at, ApiLog.serverUrl.ifBlank { com.app.mealflow.BuildConfig.API_BASE_URL }, javaClass.simpleName)
    if (this !is HttpException) return context.getString(R.string.err_generic)

    val detail = runCatching {
        Json.parseToJsonElement(response()?.errorBody()?.string().orEmpty()).jsonObject["detail"]?.jsonPrimitive?.content
    }.getOrNull().orEmpty()

    return when {
        detail.startsWith("ITEM_UNAVAILABLE") -> context.getString(R.string.err_item_unavailable, detail.substringAfter(":").trim())
        detail.startsWith("VENDOR_INACTIVE") -> context.getString(R.string.err_vendor_inactive)
        detail.startsWith("NO_VENDOR_PHONE") -> context.getString(R.string.contact_no_phone)
        detail.startsWith("ORDER_NOT_CANCELLABLE") -> context.getString(R.string.err_not_cancellable)
        code() == 401 -> context.getString(R.string.err_login)
        code() == 403 -> context.getString(R.string.err_forbidden)
        code() == 404 -> detail.ifBlank { context.getString(R.string.err_not_found) }
        detail.matches(Regex("^[A-Z_]+:.*")) && code() in 400..499 -> detail.substringAfter(":").trim()
        detail.isNotBlank() && code() in 400..499 -> detail
        else -> context.getString(R.string.err_generic)
    }
}
