package io.github.cosmf.tremor

import io.github.cosmf.tremor.ui.detail.MapTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapTileTest {

    @Test
    fun `the equator and the prime meridian meet at the centre of the world map`() {
        assertEquals(MapTile(7, 64, 64, 0.0, 0.0), MapTile.around(0.0, 0.0))
    }

    @Test
    fun `Bucharest is in tile 73, 46 at zoom 7`() {
        val tile = MapTile.around(latitude = 44.4268, longitude = 26.1025)

        assertEquals(73 to 46, tile.x to tile.y)
        assertEquals("https://tile.openstreetmap.org/7/73/46.png", tile.url)
        assertEquals(0.281, tile.pointX, 0.001)
        assertEquals(0.332, tile.pointY, 0.001)
    }

    @Test
    fun `the dot moves east and north with the epicentre`() {
        val vrancea = MapTile.around(45.7, 26.5)
        val east = MapTile.around(45.7, 26.6)
        val north = MapTile.around(45.8, 26.5)

        assertEquals(vrancea.x to vrancea.y, east.x to east.y)
        assertTrue(east.pointX > vrancea.pointX)
        assertEquals(vrancea.pointY, east.pointY, 1e-9)
        assertTrue("north is up", north.pointY < vrancea.pointY)
    }

    @Test
    fun `the edges of the world stay inside the map`() {
        val tile = MapTile.around(latitude = 90.0, longitude = 180.0)

        assertEquals(127 to 0, tile.x to tile.y)
    }
}
