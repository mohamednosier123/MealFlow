package com.app.mealflow

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.app.mealflow.core.push.EXTRA_TARGET_ID
import com.app.mealflow.core.push.EXTRA_TARGET_TYPE
import com.app.mealflow.core.ui.MealFlowTheme
import com.app.mealflow.navigation.AppRoot

/** AppCompatActivity so the in-app language switch (English / Arabic with RTL) works on every Android version. */
@dagger.hilt.android.AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val askNotificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** The very first screen a person sees must already be in the app's language, before any screen is built. */
    override fun attachBaseContext(newBase: android.content.Context) {
        val chosen = newBase.getSharedPreferences("mealflow", android.content.Context.MODE_PRIVATE)
            .getBoolean("language_chosen", false)
        if (chosen) { super.attachBaseContext(newBase); return }
        val config = android.content.res.Configuration(newBase.resources.configuration)
        config.setLocale(java.util.Locale("ar"))
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MealFlowApp).container
        readDeepLink(intent)
        // Android 13+ asks the person before showing phone alerts.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            MealFlowTheme {
                val snackbar = com.app.mealflow.core.ui.rememberSnackbarHost()
                com.app.mealflow.core.ui.SnackbarProvider(snackbar) {
                    Surface(Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) { AppRoot(container) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readDeepLink(intent)
    }

    /** A tap on a phone alert arrives here with the target of the notification. */
    private fun readDeepLink(intent: Intent?) {
        val type = intent?.getStringExtra(EXTRA_TARGET_TYPE).orEmpty()
        val id = intent?.getStringExtra(EXTRA_TARGET_ID).orEmpty()
        if (type.isNotBlank()) (application as MealFlowApp).container.deepLink.value = DeepLink(type, id)
    }
}
