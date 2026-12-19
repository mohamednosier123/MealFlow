package com.app.mealflow.core.push

import android.content.Context
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import com.app.mealflow.core.network.ApiService
import com.app.mealflow.core.network.DeviceRequest
import com.google.firebase.messaging.FirebaseMessaging
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Gives the backend this phone's Firebase token and the language the person uses, so push messages arrive in that language.
 * If the project has no Firebase configuration (no google-services.json) this quietly does nothing and notifications stay in the app.
 */
class PushRegistrar(private val api: ApiService, private val scope: CoroutineScope) {

    /** Call after sign-in and whenever the language changes. */
    fun register(context: Context) {
        val token = try {
            FirebaseMessaging.getInstance().token
        } catch (e: Exception) {
            Log.i(TAG, "Firebase is not configured: push messages are off, in-app notifications still work")
            return
        }
        token.addOnCompleteListener { task ->
            val value = task.result
            if (task.isSuccessful && value != null) send(value)
        }
    }

    /** Used by the messaging service when Firebase issues a new token. */
    fun send(token: String) {
        val language = AppCompatDelegate.getApplicationLocales().toLanguageTags().ifBlank { Locale.getDefault().language }.take(2)
        scope.launch(Dispatchers.IO) {
            try {
                api.registerDevice(DeviceRequest(token, "android", if (language == "ar") "ar" else "en"))
            } catch (e: Exception) {
                Log.w(TAG, "Could not register the device: ${e.message}")
            }
        }
    }

    private companion object { const val TAG = "PushRegistrar" }
}
