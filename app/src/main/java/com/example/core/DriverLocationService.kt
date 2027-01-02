package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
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
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Play-policy compliant location Foreground Service using FOREGROUND_SERVICE_LOCATION only
 * (NO ACCESS_BACKGROUND_LOCATION). Runs strictly while the driver is approved and online
 * or actively completing a ride, with a persistent notification and "Go offline" action.
 */
class DriverLocationService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null
    private var currentUid: String? = null
    private var currentActiveRideId: String? = null
    private var currentLanguage: AppLanguage = AppLanguage.DE
    private var lastWriteTimeMs: Long = 0L
    private var lastWritePoint: GeoPoint? = null

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTrackingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_GO_OFFLINE -> {
                val uid = intent.getStringExtra(EXTRA_UID) ?: currentUid ?: Firebase.auth.currentUser?.uid
                handleGoOfflineAction(uid)
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val uid = intent?.getStringExtra(EXTRA_UID) ?: Firebase.auth.currentUser?.uid
                val activeRideId = intent?.getStringExtra(EXTRA_ACTIVE_RIDE_ID)?.takeIf { it.isNotBlank() }
                val langCode = intent?.getStringExtra(EXTRA_LANG_CODE)
                currentLanguage = if (langCode == AppLanguage.EN.code) AppLanguage.EN else AppLanguage.DE

                if (uid.isNullOrBlank() || Firebase.auth.currentUser?.uid != uid || !hasLocationPermission()) {
                    stopTrackingAndSelf()
                    return START_NOT_STICKY
                }

                currentUid = uid
                currentActiveRideId = activeRideId
                FahrNotificationChannels.ensureAll(applicationContext, currentLanguage)

                val notification = buildNotification(uid, activeRideId != null, currentLanguage)
                val started = startForegroundCompat(notification)
                if (!started) {
                    stopTrackingAndSelf()
                    return START_NOT_STICKY
                }
                startLocationUpdates()
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    private fun startForegroundCompat(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    FahrNotificationChannels.LOCATION_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(FahrNotificationChannels.LOCATION_NOTIFICATION_ID, notification)
            }
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot start location foreground service (missing permission): ${e.message}")
            false
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                Log.w(TAG, "Foreground service start disallowed: ${e.message}")
            } else {
                Log.w(TAG, "Failed to start foreground service: ${e.message}")
            }
            false
        }
    }

    private fun buildNotification(
        uid: String,
        hasActiveRide: Boolean,
        language: AppLanguage
    ): Notification {
        val strings = stringsFor(language)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(FahrNotificationChannels.EXTRA_DEEP_LINK_TYPE, DeepLinkType.RIDE.wireValue)
        }
        val openPending = PendingIntent.getActivity(
            this,
            5101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val offlineIntent = Intent(this, DriverLocationService::class.java).apply {
            action = ACTION_GO_OFFLINE
            putExtra(EXTRA_UID, uid)
        }
        val offlinePending = PendingIntent.getService(
            this,
            5102,
            offlineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (hasActiveRide) {
            strings.fgsActiveRideBody
        } else {
            strings.fgsOnlineBody
        }

        return NotificationCompat.Builder(this, FahrNotificationChannels.LOCATION_TRACKING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(strings.fgsTitle)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, strings.goOffline, offlinePending)
            .build()
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (locationCallback != null || !hasLocationPermission()) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L)
            .setMinUpdateIntervalMillis(3000L)
            .setMinUpdateDistanceMeters(10f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val uid = currentUid ?: return
                if (Firebase.auth.currentUser?.uid != uid) {
                    stopTrackingAndSelf()
                    return
                }
                val point = GeoPoint(loc.latitude, loc.longitude)
                val now = System.currentTimeMillis()
                val elapsedMs = now - lastWriteTimeMs
                val movedKm = lastWritePoint?.let { GeoUtils.haversineKm(it, point) } ?: 1.0
                if (elapsedMs < 5000L && movedKm < 0.015) return

                lastWriteTimeMs = now
                lastWritePoint = point
                broadcastPoint(uid, currentActiveRideId, point)
            }
        }
        locationCallback = callback
        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            Log.w(TAG, "Lost location permission while starting FGS updates: ${e.message}")
            stopTrackingAndSelf()
        }
    }

    private fun broadcastPoint(uid: String, activeRideId: String?, point: GeoPoint) {
        serviceScope.launch {
            try {
                val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
                db.collection("users").document(uid).update(
                    mapOf(
                        "driverLat" to point.lat,
                        "driverLng" to point.lng,
                        "driverSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (!activeRideId.isNullOrBlank()) {
                    db.collection("rides").document(activeRideId).update(
                        mapOf(
                            "driverLat" to point.lat,
                            "driverLng" to point.lng,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Background GPS update failed: ${e.message}")
            }
        }
    }

    private fun handleGoOfflineAction(uid: String?) {
        stopLocationUpdates()
        if (!uid.isNullOrBlank() && Firebase.auth.currentUser?.uid == uid) {
            serviceScope.launch {
                try {
                    val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
                    db.collection("users").document(uid).update(
                        mapOf(
                            "online" to false,
                            "returningToBase" to false,
                            "driverSeenAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to set offline from notification action: ${e.message}")
                } finally {
                    stopTrackingAndSelf()
                }
            }
        } else {
            stopTrackingAndSelf()
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun stopLocationUpdates() {
        locationCallback?.let {
            fusedClient.removeLocationUpdates(it)
            locationCallback = null
        }
    }

    private fun stopTrackingAndSelf() {
        stopLocationUpdates()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        stopLocationUpdates()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "DriverLocationService"
        const val ACTION_START = "com.example.action.LOCATION_FGS_START"
        const val ACTION_STOP = "com.example.action.LOCATION_FGS_STOP"
        const val ACTION_GO_OFFLINE = "com.example.action.LOCATION_FGS_GO_OFFLINE"

        const val EXTRA_UID = "extra_uid"
        const val EXTRA_ACTIVE_RIDE_ID = "extra_active_ride_id"
        const val EXTRA_LANG_CODE = "extra_lang_code"

        fun start(
            context: Context,
            uid: String,
            activeRideId: String?,
            language: AppLanguage
        ) {
            val intent = Intent(context, DriverLocationService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_UID, uid)
                putExtra(EXTRA_ACTIVE_RIDE_ID, activeRideId ?: "")
                putExtra(EXTRA_LANG_CODE, language.code)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start DriverLocationService: ${e.message}")
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, DriverLocationService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.stopService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to stop DriverLocationService: ${e.message}")
            }
        }
    }
}
