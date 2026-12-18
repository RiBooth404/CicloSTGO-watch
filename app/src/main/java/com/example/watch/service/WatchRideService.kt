package com.example.watch.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.watch.MainActivity
import com.example.watch.R
import com.example.watch.data.WatchRideRepository
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground Service on Wear OS (location|health) keeping GPS, Health Services (BPM/kcal),
 * and the monotonic ride clock alive while the screen dims or enters Ambient Mode.
 */
class WatchRideService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null
    private var locationCallback: LocationCallback? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTracking()
                return START_NOT_STICKY
            }
            ACTION_START_STANDALONE, ACTION_START_HEALTH_COMPANION -> {
                val standalone = intent.action == ACTION_START_STANDALONE
                startForegroundCompat(standalone)
                if (standalone) {
                    startLocationStream()
                }
                startTickLoop(standalone)
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat(standalone: Boolean) {
        ensureChannel()
        val hasLocation = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasSensors = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.BODY_SENSORS
        ) == PackageManager.PERMISSION_GRANTED

        var fgsType = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && standalone && hasLocation) {
            fgsType = fgsType or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && hasSensors) {
            fgsType = fgsType or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        }

        val notif = buildNotification(
            if (standalone) "CicloSTGO · Rodada GPS" else "CicloSTGO · Sensores activos"
        )
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notif, fgsType)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start foreground service: ${e.message}")
            stopSelf()
        }
    }

    private fun startLocationStream() {
        val hasLoc = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasLoc || locationCallback != null) return

        val client = LocationServices.getFusedLocationProviderClient(this)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateIntervalMillis(1000L)
            .build()
        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { WatchRideSession.onLocation(it) }
            }
        }
        locationCallback = cb
        try {
            client.requestLocationUpdates(request, cb, Looper.getMainLooper())
        } catch (e: SecurityException) {
            Log.w(TAG, "Location permission denied: ${e.message}")
        }
    }

    private fun startTickLoop(standalone: Boolean) {
        tickJob?.cancel()
        val repo = WatchRideRepository.getInstance(applicationContext)
        tickJob = scope.launch {
            while (isActive) {
                if (standalone) {
                    WatchRideSession.refreshClock()
                }
                repo.pushHealthToPhoneIfConnected()
                delay(2000L)
            }
        }
    }

    private fun stopTracking() {
        tickJob?.cancel()
        locationCallback?.let { cb ->
            try {
                LocationServices.getFusedLocationProviderClient(this).removeLocationUpdates(cb)
            } catch (_: Exception) {
            }
        }
        locationCallback = null
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    override fun onDestroy() {
        stopTracking()
        scope.cancel()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Rodada CicloSTGO",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
        }
    }

    private fun buildNotification(text: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bike)
            .setContentTitle("CicloSTGO")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()
    }

    companion object {
        private const val TAG = "WatchRideService"
        private const val CHANNEL_ID = "ciclostgo_watch_ride"
        private const val NOTIFICATION_ID = 7101
        private const val ACTION_START_STANDALONE = "com.example.watch.ACTION_START_STANDALONE"
        private const val ACTION_START_HEALTH_COMPANION = "com.example.watch.ACTION_START_HEALTH_COMPANION"
        private const val ACTION_STOP = "com.example.watch.ACTION_STOP"

        fun startStandalone(context: Context) {
            val intent = Intent(context.applicationContext, WatchRideService::class.java).apply {
                action = ACTION_START_STANDALONE
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun startHealthCompanion(context: Context) {
            val intent = Intent(context.applicationContext, WatchRideService::class.java).apply {
                action = ACTION_START_HEALTH_COMPANION
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context.applicationContext, WatchRideService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.applicationContext.startService(intent)
            } catch (_: Exception) {
                context.applicationContext.stopService(Intent(context.applicationContext, WatchRideService::class.java))
            }
        }
    }
}
