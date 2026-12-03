package ir.jaroo.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationSearchTest {

    @Test
    fun nearestCityFindsTehran() {
        val city = LocationSearch.nearestCity(35.70, 51.40, IranCities.all)
        assertEquals("تهران", city?.name)
    }

    @Test
    fun withinRadiusKeepsOnlyNearbyPhotos() {
        val tehran = Triple("/tehran.jpg", 35.69, 51.39)
        val isfahan = Triple("/isfahan.jpg", 32.65, 51.67)

        val result = LocationSearch.withinRadius(35.69, 51.39, 50.0, listOf(tehran, isfahan))

        assertEquals(listOf("/tehran.jpg"), result)
    }

    @Test
    fun distanceBetweenTehranAndIsfahanIsAbout340Km() {
        val km = LocationSearch.haversineKm(35.6892, 51.3890, 32.6546, 51.6680)
        assertTrue("was $km", km in 300.0..380.0)
    }
}
