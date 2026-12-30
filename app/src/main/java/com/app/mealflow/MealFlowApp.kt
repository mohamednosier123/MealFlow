package com.app.mealflow

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MealFlowApp : Application(), coil.ImageLoaderFactory {
    /** Created once by Hilt (see AppModule). Screens that still take the container receive this same instance. */
    @Inject lateinit var container: AppContainer

    /**
     * One image loader for the whole app. Its only job beyond the default is to turn the server's image paths
     * ("/api/v1/images/…") into full addresses, so a photo the API names actually loads wherever it is shown.
     */
    override fun newImageLoader(): coil.ImageLoader = com.app.mealflow.core.ui.imageLoader(this)

    override fun onCreate() {
        super.onCreate()   // Hilt injects the container here
        openInArabicTheFirstTimeOnly()
        com.app.mealflow.core.push.createNotificationChannel(this)
        com.app.mealflow.core.data.OfflineOrderQueue.schedule(this)
    }

    /**
     * Arabic is the app's default on any phone, not only on an Arabic one: the people who order here read Arabic.
     * The moment somebody picks a language in Profile -> Language, that choice is theirs and this stops touching it.
     */
    private fun openInArabicTheFirstTimeOnly() {
        val prefs = getSharedPreferences("mealflow", MODE_PRIVATE)
        if (prefs.getBoolean("language_chosen", false)) {
            val tag = prefs.getString("language_tag", null)
                ?: androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()
            com.app.mealflow.core.ui.AppLanguage.arabic = tag.startsWith("ar")
            return
        }
        com.app.mealflow.core.ui.AppLanguage.arabic = true
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
            androidx.core.os.LocaleListCompat.forLanguageTags("ar"),
        )
    }
}
