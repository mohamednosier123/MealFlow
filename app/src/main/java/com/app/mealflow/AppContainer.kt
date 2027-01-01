package com.app.mealflow

import com.app.mealflow.core.data.CateringRepository
import android.content.Context
import com.app.mealflow.core.data.AdminRepository
import com.app.mealflow.core.data.AssistantRepository
import com.app.mealflow.core.data.AuthRepository
import com.app.mealflow.core.data.GiftRepository
import com.app.mealflow.core.data.OfficeRepository
import com.app.mealflow.core.data.BuffetRepository
import com.app.mealflow.core.data.DeliveryRepository
import com.app.mealflow.core.data.CallRepository
import com.app.mealflow.core.data.CartRepository
import com.app.mealflow.core.data.CatalogRepository
import com.app.mealflow.core.data.CatalogCache
import com.app.mealflow.core.data.GroupRepository
import com.app.mealflow.core.data.InventoryRepository
import com.app.mealflow.core.data.NotificationsRepository
import com.app.mealflow.core.data.ExportRepository
import com.app.mealflow.core.data.NutritionRepository
import com.app.mealflow.core.data.PaymentRepository
import com.app.mealflow.core.data.AuditRepository
import com.app.mealflow.core.data.OrderRepository
import com.app.mealflow.core.data.ReportingRepository
import com.app.mealflow.core.data.WalletRepository
import com.app.mealflow.core.network.ApiService
import com.app.mealflow.core.network.SessionStore
import com.app.mealflow.core.push.PushRegistrar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Where a tapped notification should take the user. */
data class DeepLink(val type: String, val id: String)

/** Manual dependency container; swap for Hilt when the app is split into feature modules. */
class AppContainer(context: Context) {

    val sessionStore = SessionStore(context.applicationContext)

    /** Photos come back as paths; the image loader needs the server they belong to before it can fetch one. */
    init {
        com.app.mealflow.core.ui.ImageBase.base =
            runBlocking { sessionStore.serverUrl.first() }.orEmpty().ifBlank { BuildConfig.API_BASE_URL }
    }
    val catalogCache = CatalogCache(context.applicationContext)

    /**
     * The sentences the server has for its refusal codes, in the language the app is running in. Fetched once per
     * session so a code this build has never heard of still reads as a sentence and not as a bare word.
     */
    suspend fun refreshRefusalCatalogue() {
        val lang = if (com.app.mealflow.core.ui.AppLanguage.arabic) "ar" else "en"
        runCatching { com.app.mealflow.core.network.RefusalCatalogue.replace(api.i18nMessages(lang).messages) }
    }

    private companion object { const val SLOW_CALL_MS = 15_000L }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    // A cold host takes about twenty seconds to answer its first request. The old 15-second call timeout turned
    // that into an error the person could only retry; 60 seconds lets it finish. Calls slower than the old limit are
    // still logged, so a genuinely slow server stays visible instead of being papered over.
    private val refreshClient = OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    private val refreshLock = Any()
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val started = android.os.SystemClock.elapsedRealtime()
            val response = chain.proceed(chain.request())
            val took = android.os.SystemClock.elapsedRealtime() - started
            if (took > SLOW_CALL_MS) android.util.Log.w("MealFlowNet", "slow call ${took}ms ${response.request.url.encodedPath}")
            response
        }
        .addInterceptor { chain ->
            val original = chain.request()
            val custom = runBlocking { sessionStore.serverUrl.first() }?.toHttpUrlOrNull()
            val target = if (custom == null) original.url else original.url.newBuilder().scheme(custom.scheme).host(custom.host).port(custom.port).build()
            val initialSession = runBlocking { sessionStore.session.first() }
            val request = original.newBuilder().url(target).apply {
                initialSession?.token?.let { header("Authorization", "Bearer $it") }
            }.build()
            val response = chain.proceed(request)
            if (response.code != 401 || initialSession == null || request.url.encodedPath.contains("/api/v1/auth/")) {
                return@addInterceptor response
            }
            synchronized(refreshLock) {
                val latest = runBlocking { sessionStore.session.first() }
                if (latest == null) {
                    return@synchronized response
                }
                if (latest.token != initialSession.token) {
                    response.close()
                    return@synchronized chain.proceed(request.newBuilder().header("Authorization", "Bearer ${latest.token}").build())
                }
                val refreshToken = latest.refreshToken
                if (refreshToken.isNullOrBlank()) {
                    runBlocking { sessionStore.expire() }
                    return@synchronized response
                }
                try {
                    val bodyText = json.encodeToString(
                        com.app.mealflow.core.network.RefreshRequest.serializer(),
                        com.app.mealflow.core.network.RefreshRequest(refreshToken)
                    )
                    val refreshRequest = request.newBuilder()
                        .url(request.url.newBuilder().encodedPath("/api/v1/auth/refresh").query(null).build())
                        .removeHeader("Authorization")
                        .post(bodyText.toRequestBody("application/json".toMediaType()))
                        .build()
                    val refreshResponse = refreshClient.newCall(refreshRequest).execute()
                    if (!refreshResponse.isSuccessful) {
                        refreshResponse.close()
                        // A busy or restarting server is not a refused session: keep it and let the person retry.
                        if (com.app.mealflow.core.network.refreshRefused(refreshResponse.code)) runBlocking { sessionStore.expire() }
                        return@synchronized response
                    }
                    val payload = refreshResponse.body?.string()
                    refreshResponse.close()
                    val refreshed = json.decodeFromString(
                        com.app.mealflow.core.network.RefreshResponse.serializer(),
                        payload ?: error("Empty refresh response")
                    )
                    runBlocking { sessionStore.save(refreshed.token, refreshed.roles, refreshed.refreshToken) }
                    response.close()
                    chain.proceed(request.newBuilder().header("Authorization", "Bearer ${refreshed.token}").build())
                } catch (failure: Exception) {
                    // No network or an unreadable answer says nothing about the session, so it is kept.
                    android.util.Log.w("MealFlowNet", "session refresh failed: ${failure.javaClass.simpleName}")
                    response
                }
            }
        }
        .build()

    private val api: ApiService = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(okHttp)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(ApiService::class.java)

    val auth = AuthRepository(api, sessionStore) {
        // Someone else signed in on this phone: their cart and unsent orders must not carry over.
        cart.clear()
        catalogCache.pendingOrders.clear()
    }
    val catalog = CatalogRepository(api,catalogCache)
    val offlineOrders = com.app.mealflow.core.data.OfflineOrderQueue(catalogCache)
    val wallet = WalletRepository(api)
    val orders = OrderRepository(api)
    val groups = GroupRepository(api, orders)
    val admin = AdminRepository(api)
    val inventory = InventoryRepository(api)
    val buffets = BuffetRepository(api)
    val ratings = com.app.mealflow.core.data.RatingRepository(api)
    val reporting = ReportingRepository(api)
    val exports = ExportRepository(api, context.applicationContext)
    val delivery = DeliveryRepository(api)
    val nutrition = NutritionRepository(api)
    val payments = PaymentRepository(api)
    val catering = CateringRepository(api)
    val office = OfficeRepository(api)
    val gifts = GiftRepository(api)
    val audit = AuditRepository(api)
    val cart = CartRepository(context.applicationContext)
    val notifications = NotificationsRepository(api)
    val calls = CallRepository(api)
    val assistant = AssistantRepository(api)
    val push = PushRegistrar(api, CoroutineScope(SupervisorJob() + Dispatchers.Main))

    /** Set by MainActivity when the app is opened from a notification; the navigation consumes it. */
    val deepLink = MutableStateFlow<DeepLink?>(null)
}
