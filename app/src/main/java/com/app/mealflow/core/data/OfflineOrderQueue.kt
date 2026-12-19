package com.app.mealflow.core.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.app.mealflow.MealFlowApp
import com.app.mealflow.core.network.PlaceOrderRequest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID

/** Persists user-approved order submissions and retries them with the same idempotency key. */
class OfflineOrderQueue(private val cache: CatalogCache) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun enqueue(request: PlaceOrderRequest, key: String) {
        cache.pendingOrders.enqueue(PendingOrderEntity(key, json.encodeToString(request), System.currentTimeMillis()))
    }

    companion object {
        fun schedule(context: Context) {
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val work = OneTimeWorkRequestBuilder<OfflineOrderSyncWorker>().setConstraints(constraints).build()
            WorkManager.getInstance(context).enqueueUniqueWork("mealflow-offline-order-sync", ExistingWorkPolicy.KEEP, work)
        }
    }
}

class OfflineOrderSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? MealFlowApp ?: return Result.failure()
        val container = app.container
        return try {
            val json = Json { ignoreUnknownKeys = true }
            for (pending in container.catalogCache.pendingOrders.pending()) {
                try {
                    val request = json.decodeFromString<PlaceOrderRequest>(pending.payload)
                    container.orders.placeQueued(request, pending.idempotencyKey)
                    container.catalogCache.pendingOrders.remove(pending.idempotencyKey)
                } catch (e: HttpException) {
                    if (e.code() in 400..499 && e.code() != 401 && e.code() != 408 && e.code() != 429) {
                        // Permanent validation/authorization failure: don't retry a poisoned queue item forever.
                        container.catalogCache.pendingOrders.remove(pending.idempotencyKey)
                    } else return Result.retry()
                } catch (e: IOException) {
                    return Result.retry()
                } catch (e: Exception) {
                    return Result.retry()
                }
            }
            Result.success()
        } catch (_: Exception) { Result.retry() }
    }
}
