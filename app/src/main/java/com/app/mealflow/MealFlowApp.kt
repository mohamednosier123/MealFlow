package com.app.mealflow

import android.app.Application

class MealFlowApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        com.app.mealflow.core.push.createNotificationChannel(this)
        com.app.mealflow.core.data.OfflineOrderQueue.schedule(this)
    }
}
