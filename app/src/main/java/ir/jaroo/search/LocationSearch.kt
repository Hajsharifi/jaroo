package ir.jaroo.search

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class City(
    val name: String,
    val province: String,
    val latitude: Double,
    val longitude: Double
)

/** Offline nearest-city and radius search over EXIF coordinates. */
object LocationSearch {

    private const val EARTH_RADIUS_KM = 6371.0

    fun nearestCity(latitude: Double, longitude: Double, cities: List<City>): City? =
        cities.minByOrNull { haversineKm(latitude, longitude, it.latitude, it.longitude) }

    fun withinRadius(
        latitude: Double,
        longitude: Double,
        radiusKm: Double,
        items: List<Triple<String, Double, Double>>
    ): List<String> =
        items.filter { (_, lat, lon) ->
            haversineKm(latitude, longitude, lat, lon) <= radiusKm
        }.map { it.first }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).let { it * it } +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2).let { it * it }
        return 2 * EARTH_RADIUS_KM * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}
