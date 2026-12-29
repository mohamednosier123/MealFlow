package com.app.mealflow

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MealFlowApp : Application() {
    /** Created once by Hilt (see AppModule). Screens that still take the container receive this same instance. */
    @Inject lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()   // Hilt injects the container here
        openInArabicTheFirstTimeOnly()
        com.app.mealflow.core.push.createNotificationChannel(this)
        com.app.mealflow.core.data.OfflineOrderQueue.schedule(this)
    }

    /**
     * The very first time the app opens it is Arabic, even on an English phone: the people who order here read Arabic.
     * It happens once. After that the app keeps whatever language the person picked in Profile -> Language, and we never
     * override it again.
     */
    private fun openInArabicTheFirstTimeOnly() {
        val prefs = getSharedPreferences("mealflow", MODE_PRIVATE)
        if (prefs.getBoolean("language_chosen", false)) return
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
            androidx.core.os.LocaleListCompat.forLanguageTags("ar"),
        )
        prefs.edit().putBoolean("language_chosen", true).apply()
    }
}
