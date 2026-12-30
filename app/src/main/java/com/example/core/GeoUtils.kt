package com.example.core

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(val lat: Double, val lng: Double)

data class PinnedCoordinate(
    val rideId: String,
    val displayPoint: GeoPoint,
    val originalPoint: GeoPoint,
    val wasSpread: Boolean
)

object GeoUtils {
    // Mönchengladbach Zentrum / Alter Markt default anchor
    val DEFAULT_MOENCHENGLADBACH = GeoPoint(51.1805, 6.4428)

    fun cityDefaultCenter(cityId: String): GeoPoint = when (cityId.lowercase()) {
        "duesseldorf" -> GeoPoint(51.2277, 6.7735)
        "koeln" -> GeoPoint(50.9375, 6.9603)
        "neuss" -> GeoPoint(51.2042, 6.6879)
        "viersen" -> GeoPoint(51.2556, 6.3914)
        "krefeld" -> GeoPoint(51.3388, 6.5853)
        else -> DEFAULT_MOENCHENGLADBACH
    }

    fun haversineKm(a: GeoPoint, b: GeoPoint): Double {
        val r = 6371.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val sinLat = sin(dLat / 2.0)
        val sinLng = sin(dLng / 2.0)
        val h = sinLat * sinLat +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sinLng * sinLng
        return 2.0 * r * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
    }

    fun bearingDegrees(from: GeoPoint, to: GeoPoint): Double {
        val lat1 = Math.toRadians(from.lat)
        val lat2 = Math.toRadians(to.lat)
        val dLng = Math.toRadians(to.lng - from.lng)
        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun estimateEtaMinutes(distanceKm: Double, cityAverageKmh: Double = 28.0): Long {
        if (distanceKm <= 0.15) return 1L
        val mins = (distanceKm / cityAverageKmh) * 60.0
        return mins.toLong().coerceAtLeast(1L)
    }

    fun formatDistance(distanceKm: Double, language: AppLanguage): String {
        return if (distanceKm < 1.0) {
            val meters = (distanceKm * 1000).toInt().coerceAtLeast(50)
            "$meters m"
        } else {
            val formatted = if (language == AppLanguage.DE) {
                String.format(java.util.Locale.GERMAN, "%.1f", distanceKm)
            } else {
                String.format(java.util.Locale.US, "%.1f", distanceKm)
            }
            "$formatted km"
        }
    }

    /**
     * Radially spreads overlapping ride pickup pins so every fare + distance label stays tappable.
     */
    fun spreadOverlappingPins(
        items: List<Pair<String, GeoPoint>>,
        overlapThresholdKm: Double = 0.22,
        spreadRadiusDeg: Double = 0.0022
    ): Map<String, PinnedCoordinate> {
        if (items.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, PinnedCoordinate>()
        val assigned = mutableListOf<MutableList<Pair<String, GeoPoint>>>()

        for (item in items) {
            val cluster = assigned.firstOrNull { group ->
                group.any { existing -> haversineKm(existing.second, item.second) < overlapThresholdKm }
            }
            if (cluster != null) {
                cluster.add(item)
            } else {
                assigned.add(mutableListOf(item))
            }
        }

        for (cluster in assigned) {
            if (cluster.size == 1) {
                val (id, pt) = cluster[0]
                result[id] = PinnedCoordinate(id, pt, pt, wasSpread = false)
            } else {
                val centerLat = cluster.map { it.second.lat }.average()
                val centerLng = cluster.map { it.second.lng }.average()
                val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.4)
                cluster.forEachIndexed { idx, (id, pt) ->
                    val angle = (2.0 * PI * idx) / cluster.size - PI / 4.0
                    val ringScale = if (cluster.size > 6 && idx % 2 == 1) 1.45 else 1.0
                    val dLat = sin(angle) * spreadRadiusDeg * ringScale
                    val dLng = (cos(angle) * spreadRadiusDeg * ringScale) / cosLat
                    result[id] = PinnedCoordinate(
                        rideId = id,
                        displayPoint = GeoPoint(centerLat + dLat, centerLng + dLng),
                        originalPoint = pt,
                        wasSpread = true
                    )
                }
            }
        }
        return result
    }
}
