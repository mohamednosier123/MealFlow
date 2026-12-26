package com.app.mealflow.core.network

import android.util.Log
import com.app.mealflow.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.Buffer

/**
 * A record of the API calls the app makes (debug builds only): what was asked, what came back and how long it took. Passwords and tokens are
 * hidden before anything is stored, and the list lives only in memory. It is shown in the app (Sign in screen and Profile) and in Logcat under "MealFlowApi".
 */
object ApiLog {
    data class Entry(
        val id: Long, val time: Long, val method: String, val url: String, val status: Int?, val ms: Long, val error: String?, val request: String, val response: String,
    ) {
        val path: String get() = "/" + url.substringAfter("://").substringAfter('/', "")
        val failed: Boolean get() = status == null || status >= 400
    }

    private val counter = AtomicLong()
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries

    /** The server the last call went to, so an error message can say which address could not be reached. */
    @Volatile var serverUrl: String = ""

    fun add(method: String, url: String, status: Int?, ms: Long, error: String?, request: String, response: String) {
        val e = Entry(counter.incrementAndGet(), System.currentTimeMillis(), method, url, status, ms, error, redact(request), redact(response))
        _entries.update { (listOf(e) + it).take(300) }
        Log.d("MealFlowApi", "$method ${e.path} -> ${status ?: error} in $ms ms")
    }

    fun clear() { _entries.value = emptyList() }

    fun redact(text: String): String =
        text.replace(Regex("\"(password|newPassword|token|accessToken|refreshToken|resetToken|currentPassword)\"\\s*:\\s*\"[^\"]*\""), "\"\$1\":\"***\"")

    /** Everything in one piece of text, ready to be pasted into a message. */
    fun asText(): String = _entries.value.joinToString("\n\n") { e ->
        "${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ENGLISH).format(e.time)}  ${e.method} ${e.url}\n  -> ${e.status ?: "NO RESPONSE"} in ${e.ms} ms" +
            (e.error?.let { "\n  error: $it" } ?: "") + (if (e.request.isNotBlank()) "\n  request: ${e.request}" else "") + (if (e.response.isNotBlank()) "\n  response: ${e.response}" else "")
    }
}

class ApiLogInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (!BuildConfig.DEBUG) return chain.proceed(chain.request())
        val request = chain.request()
        val body = runCatching {
            val b = request.body
            if (b == null || b.isOneShot() || b.contentType()?.type == "multipart") "" else Buffer().also { b.writeTo(it) }.readUtf8().take(4000)
        }.getOrDefault("")
        val start = System.nanoTime()
        try {
            val response = chain.proceed(request)
            val ms = (System.nanoTime() - start) / 1_000_000
            val text = runCatching { response.peekBody(4000L).string() }.getOrDefault("")
            ApiLog.add(request.method, request.url.toString(), response.code, ms, null, body, text)
            return response
        } catch (e: IOException) {
            val ms = (System.nanoTime() - start) / 1_000_000
            ApiLog.add(request.method, request.url.toString(), null, ms, e.javaClass.simpleName + ": " + (e.message ?: ""), body, "")
            throw e
        }
    }
}

/** Asks a server whether it is there, without needing to sign in: used by the "Test connection" button. */
object ConnectionTester {
    data class Result(val ok: Boolean, val detail: String)

    suspend fun check(baseUrl: String): Result = withContext(Dispatchers.IO) {
        val url = baseUrl.trim().trimEnd('/') + "/actuator/health"
        val client = OkHttpClient.Builder().connectTimeout(6, TimeUnit.SECONDS).readTimeout(6, TimeUnit.SECONDS).build()
        try {
            client.newCall(Request.Builder().url(url).build()).execute().use { r -> Result(r.isSuccessful, "HTTP ${r.code} · $url") }
        } catch (e: Exception) {
            Result(false, e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "") + " · $url")
        }
    }
}
