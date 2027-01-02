package com.example.core

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class RouteResult(
    val points: List<GeoPoint>,
    val distanceKm: Double,
    val durationMin: Long,
    val isRealStreetRoute: Boolean
)

class MapboxDirectionsClient(
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()
) {
    private val cache: MutableMap<String, RouteResult> = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, RouteResult>(MAX_CACHE_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RouteResult>?): Boolean =
                size > MAX_CACHE_ENTRIES
        }
    )

    companion object {
        private const val MAX_CACHE_ENTRIES = 64
    }

    fun hasValidMapboxToken(): Boolean {
        val token = BuildConfig.MAPBOX_PUBLIC_TOKEN.trim()
        return token.isNotEmpty() &&
            token != "YOUR_MAPBOX_PUBLIC_TOKEN" &&
            !token.startsWith("MY_") &&
            token.startsWith("pk.")
    }

    suspend fun getDrivingRoute(from: GeoPoint, to: GeoPoint): RouteResult {
        val key = String.format(
            Locale.US,
            "%.4f,%.4f->%.4f,%.4f",
            from.lat, from.lng, to.lat, to.lng
        )
        cache[key]?.let { return it }

        val token = BuildConfig.MAPBOX_PUBLIC_TOKEN.trim()
        if (!hasValidMapboxToken()) {
            return fallbackRoute(from, to)
        }

        return withContext(Dispatchers.IO) {
            try {
                val url = String.format(
                    Locale.US,
                    "https://api.mapbox.com/directions/v5/mapbox/driving/%.6f,%.6f;%.6f,%.6f?geometries=geojson&overview=full&access_token=%s",
                    from.lng, from.lat, to.lng, to.lat, token
                )
                val request = Request.Builder().url(url).get().build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext fallbackRoute(from, to)
                    }
                    val body = response.body?.string() ?: return@withContext fallbackRoute(from, to)
                    val json = JSONObject(body)
                    val routes = json.optJSONArray("routes")
                    if (routes == null || routes.length() == 0) {
                        return@withContext fallbackRoute(from, to)
                    }
                    val first = routes.getJSONObject(0)
                    val distMeters = first.optDouble("distance", 0.0)
                    val durSec = first.optDouble("duration", 0.0)
                    val coords = first.getJSONObject("geometry").getJSONArray("coordinates")
                    val pts = ArrayList<GeoPoint>(coords.length())
                    for (i in 0 until coords.length()) {
                        val pair = coords.getJSONArray(i)
                        pts.add(GeoPoint(lat = pair.getDouble(1), lng = pair.getDouble(0)))
                    }
                    if (pts.size < 2) {
                        return@withContext fallbackRoute(from, to)
                    }
                    val route = RouteResult(
                        points = pts,
                        distanceKm = distMeters / 1000.0,
                        durationMin = (durSec / 60.0).toLong().coerceAtLeast(1L),
                        isRealStreetRoute = true
                    )
                    cache[key] = route
                    route
                }
            } catch (_: Exception) {
                fallbackRoute(from, to)
            }
        }
    }

    private fun fallbackRoute(from: GeoPoint, to: GeoPoint): RouteResult {
        val straightKm = GeoUtils.haversineKm(from, to)
        val estimatedRoadKm = (straightKm * 1.28).coerceAtLeast(0.1)
        val midLat = (from.lat + to.lat) / 2.0
        val midLng = (from.lng + to.lng) / 2.0
        val dLat = to.lat - from.lat
        val dLng = to.lng - from.lng
        // Slight tasteful arc so approach & trip routes stay visually distinct on fallback
        val bend = GeoPoint(midLat - dLng * 0.08, midLng + dLat * 0.08)
        return RouteResult(
            points = listOf(from, bend, to),
            distanceKm = estimatedRoadKm,
            durationMin = GeoUtils.estimateEtaMinutes(estimatedRoadKm),
            isRealStreetRoute = false
        )
    }
}
