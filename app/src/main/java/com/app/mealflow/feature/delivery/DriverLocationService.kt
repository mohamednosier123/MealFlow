package com.app.mealflow.feature.delivery

import com.app.mealflow.R
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.app.mealflow.MealFlowApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DriverLocationService : Service(), LocationListener {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private lateinit var locationManager: LocationManager
    override fun onCreate(){
        super.onCreate()
        locationManager=getSystemService(Context.LOCATION_SERVICE) as LocationManager
        createChannel()
        startForeground(4401,notification())
    }
    override fun onStartCommand(intent: Intent?,flags: Int,startId: Int): Int {
        if(intent?.action==ACTION_STOP){stopSelf();return START_NOT_STICKY}
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
            stopSelf();return START_NOT_STICKY
        }
        try {
            val fine=ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
            val useGps=fine&&locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
            val provider=if(useGps) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
            locationManager.requestLocationUpdates(provider,if(useGps) 10_000L else 15_000L,if(useGps) 10f else 25f,this)
        }catch(_:SecurityException){stopSelf();return START_NOT_STICKY}
        return START_STICKY
    }
    override fun onLocationChanged(location: Location){
        val app=application as MealFlowApp
        scope.launch {
            runCatching {
                val deliveries=app.container.delivery.myDeliveries().filter { it.status in ACTIVE }
                if(deliveries.isEmpty()) stopSelf()
                deliveries.forEach { app.container.delivery.updateLocation(it.id,location.latitude,location.longitude,location.accuracy.toDouble()) }
            }
        }
    }
    override fun onBind(intent: Intent?): IBinder?=null
    override fun onDestroy(){
        runCatching { locationManager.removeUpdates(this) }
        scope.cancel()
        super.onDestroy()
    }
    private fun createChannel(){
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O){
            val channel=NotificationChannel(CHANNEL_ID,getString(R.string.driver_channel_name),NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }
    private fun notification(): Notification = NotificationCompat.Builder(this,CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_menu_mylocation)
        .setContentTitle(getString(R.string.driver_notif_title))
        .setContentText(getString(R.string.driver_notif_text))
        .setOngoing(true).build()
    companion object{
        const val ACTION_START="com.app.mealflow.delivery.START_LOCATION"
        const val ACTION_STOP="com.app.mealflow.delivery.STOP_LOCATION"
        private const val CHANNEL_ID="mealflow_driver_location"
        private val ACTIVE=setOf("ASSIGNED","PICKED_UP","EN_ROUTE","ARRIVED")
    }
}
