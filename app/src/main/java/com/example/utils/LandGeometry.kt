package com.example.utils

import com.example.data.model.GpsCoordinate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

data class LandAreaMetrics(
    val areaSqMeters: Double,
    val areaKatha: Double,
    val areaBigha: Double,
    val perimeterMeters: Double
)

object LandGeometry {
    private const val EARTH_RADIUS_METERS = 6371008.8
    const val SQ_METERS_PER_KATHA = 66.8901888 // 1 Bigha = 20 Katha = 14,400 sq ft = 1337.803776 m²

    fun haversineDistanceMeters(a: GpsCoordinate, b: GpsCoordinate): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)

        val sinLat = sin(dLat / 2.0)
        val sinLng = sin(dLng / 2.0)
        val h = sinLat * sinLat + cos(lat1) * cos(lat2) * sinLng * sinLng
        val c = 2.0 * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Calculates enclosed polygon area from GPS boundary points using
     * local equirectangular tangent-plane projection (in meters) + Shoelace formula.
     */
    fun calculateMetrics(points: List<GpsCoordinate>): LandAreaMetrics {
        if (points.isEmpty()) {
            return LandAreaMetrics(0.0, 0.0, 0.0, 0.0)
        }
        var openPerimeter = 0.0
        for (i in 0 until points.size - 1) {
            openPerimeter += haversineDistanceMeters(points[i], points[i + 1])
        }
        if (points.size < 3) {
            return LandAreaMetrics(0.0, 0.0, 0.0, openPerimeter)
        }

        val closingPerimeter = openPerimeter + haversineDistanceMeters(points.last(), points.first())

        val meanLatRad = Math.toRadians(points.map { it.lat }.average())
        val meanLngRad = Math.toRadians(points.map { it.lng }.average())
        val cosLat = cos(meanLatRad)

        val projectedX = DoubleArray(points.size)
        val projectedY = DoubleArray(points.size)
        for (i in points.indices) {
            val latRad = Math.toRadians(points[i].lat)
            val lngRad = Math.toRadians(points[i].lng)
            projectedX[i] = EARTH_RADIUS_METERS * (lngRad - meanLngRad) * cosLat
            projectedY[i] = EARTH_RADIUS_METERS * (latRad - meanLatRad)
        }

        var shoelaceSum = 0.0
        for (i in points.indices) {
            val j = (i + 1) % points.size
            shoelaceSum += (projectedX[i] * projectedY[j]) - (projectedX[j] * projectedY[i])
        }

        val areaSqMeters = abs(shoelaceSum) / 2.0
        val kathaRaw = areaSqMeters / SQ_METERS_PER_KATHA
        val areaKatha = (kathaRaw * 100.0).roundToLong() / 100.0
        val areaBigha = ((kathaRaw / 20.0) * 100.0).roundToLong() / 100.0
        val sqMetersRounded = (areaSqMeters * 10.0).roundToLong() / 10.0

        return LandAreaMetrics(
            areaSqMeters = sqMetersRounded,
            areaKatha = areaKatha,
            areaBigha = areaBigha,
            perimeterMeters = (closingPerimeter * 10.0).roundToLong() / 10.0
        )
    }

    fun shouldRecordPoint(
        candidate: GpsCoordinate,
        existing: List<GpsCoordinate>,
        minDistanceMeters: Double = 2.0,
        maxAccuracyMeters: Float = 85f
    ): Boolean {
        if (!candidate.lat.isFinite() || !candidate.lng.isFinite()) return false
        if (candidate.lat !in -90.0..90.0 || candidate.lng !in -180.0..180.0) return false
        if (candidate.lat == 0.0 && candidate.lng == 0.0) return false

        val accuracyLimit = if (existing.isEmpty()) 120f else maxAccuracyMeters
        if (candidate.accuracy > accuracyLimit) return false

        val last = existing.lastOrNull() ?: return true
        val distanceMeters = haversineDistanceMeters(last, candidate)
        if (distanceMeters < minDistanceMeters) return false

        // Reject obviously invalid GPS jumps (e.g., cell-tower teleport > 150m at > 45 m/s ≈ 162 km/h)
        val dtSeconds = ((candidate.timestampMs - last.timestampMs).coerceAtLeast(500L)) / 1000.0
        val speedMps = distanceMeters / dtSeconds
        if (distanceMeters > 150.0 && speedMps > 45.0) return false

        return true
    }

    fun computeCentroid(points: List<GpsCoordinate>): GpsCoordinate? {
        if (points.isEmpty()) return null
        return GpsCoordinate(
            lat = points.map { it.lat }.average(),
            lng = points.map { it.lng }.average()
        )
    }

    /**
     * Spherical excess helper reference check (degrees).
     */
    fun degToRad(deg: Double): Double = deg * PI / 180.0
}
