package io.github.cosmf.tremor

import io.github.cosmf.tremor.model.distanceFromHomeKm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuakeTest {

    @Test
    fun `an intermediate-depth event under Vrancea is named Vrancea`() {
        assertEquals("Vrancea, Romania", quake("a", 3.0, latitude = 45.7, longitude = 26.6, depthKm = 130.0).displayName)
    }

    @Test
    fun `a shallow event in the same area keeps the catalogue region`() {
        assertEquals("Romania", quake("b", 3.0, latitude = 45.7, longitude = 26.6, depthKm = 10.0).displayName)
    }

    @Test
    fun `other regions are shown in title case`() {
        assertEquals("Black Sea", quake("c", 2.9, latitude = 43.98, longitude = 29.41, depthKm = 17.0, region = "BLACK SEA").displayName)
    }

    @Test
    fun `Bucharest is about 150 km from the Vrancea zone`() {
        val distance = quake("d", 3.0, latitude = 45.7, longitude = 26.6).distanceFromHomeKm()
        assertTrue("was $distance", distance in 140.0..160.0)
    }
}
