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
        com.app.mealflow.core.push.createNotificationChannel(this)
        com.app.mealflow.core.data.OfflineOrderQueue.schedule(this)
    }
}
