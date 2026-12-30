package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class DeviceLocation(
    val point: GeoPoint,
    val bearing: Float,
    val speedMps: Float,
    val accuracyMeters: Float,
    val timestampMs: Long
)

class LocationTracker(private val context: Context) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun locationUpdates(intervalMs: Long = 3000L): Flow<DeviceLocation> = callbackFlow {
        if (!hasLocationPermission()) {
            close()
            return@callbackFlow
        }

        // Seed immediately with last known location if available
        fusedClient.lastLocation
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    trySend(
                        DeviceLocation(
                            point = GeoPoint(loc.latitude, loc.longitude),
                            bearing = if (loc.hasBearing()) loc.bearing else 0f,
                            speedMps = if (loc.hasSpeed()) loc.speed else 0f,
                            accuracyMeters = loc.accuracy,
                            timestampMs = System.currentTimeMillis()
                        )
                    )
                }
            }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(1500L)
            .setMinUpdateDistanceMeters(4f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(
                    DeviceLocation(
                        point = GeoPoint(loc.latitude, loc.longitude),
                        bearing = if (loc.hasBearing()) loc.bearing else 0f,
                        speedMps = if (loc.hasSpeed()) loc.speed else 0f,
                        accuracyMeters = loc.accuracy,
                        timestampMs = System.currentTimeMillis()
                    )
                )
            }
        }

        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            close(e)
            return@callbackFlow
        }

        awaitClose {
            fusedClient.removeLocationUpdates(callback)
        }
    }
}
