package io.github.cosmf.tremor.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/**
 * The OpenStreetMap tile that shows the region around a point, and where the point falls on it, as
 * fractions of the tile's width and height. Standard Web Mercator ("slippy map") tile numbering.
 */
data class MapTile(val zoom: Int, val x: Int, val y: Int, val pointX: Double, val pointY: Double) {

    val url: String get() = "https://tile.openstreetmap.org/$zoom/$x/$y.png"

    companion object {
        /** At zoom 7 a tile is 2.8° of longitude wide, about 220 km here: the region around a quake. */
        const val REGION_ZOOM = 7

        /** Web Mercator stops short of the poles. */
        private const val MAX_LATITUDE = 85.0511

        fun around(latitude: Double, longitude: Double, zoom: Int = REGION_ZOOM): MapTile {
            val tiles = 1 shl zoom
            val worldX = (longitude + 180.0) / 360.0 * tiles
            val lat = Math.toRadians(latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE))
            val worldY = (1.0 - ln(tan(lat) + 1.0 / cos(lat)) / PI) / 2.0 * tiles
            val x = floor(worldX).toInt().coerceIn(0, tiles - 1)
            val y = floor(worldY).toInt().coerceIn(0, tiles - 1)
            return MapTile(zoom, x, y, pointX = worldX - x, pointY = worldY - y)
        }
    }
}

/**
 * A map of the region around the epicentre: one OpenStreetMap tile, loaded by Coil, with a dot on the
 * epicentre. Coil keeps the tiles it loads in its disk cache, so a map seen once also shows offline.
 * Nothing is fetched ahead of time: the tile servers' policy forbids prefetching for offline use.
 */
@Composable
fun EpicentreMap(latitude: Double, longitude: Double, modifier: Modifier = Modifier) {
    val tile = remember(latitude, longitude) { MapTile.around(latitude, longitude) }
    var failed by remember(tile) { mutableStateOf(false) }
    val background = MaterialTheme.colorScheme.surfaceVariant
    val dot = MaterialTheme.colorScheme.error
    Box(modifier.size(MAP_SIZE).clip(MaterialTheme.shapes.medium).background(background)) {
        AsyncImage(
            model = tile.url,
            contentDescription = "Map of the region around the epicentre",
            placeholder = ColorPainter(background),
            error = ColorPainter(background),
            onSuccess = { failed = false },
            onError = { failed = true },
            modifier = Modifier.matchParentSize(),
        )
        if (failed) {
            Text(
                "The map shows up when there is a connection.",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        } else {
            Canvas(Modifier.matchParentSize()) {
                val epicentre = Offset((tile.pointX * size.width).toFloat(), (tile.pointY * size.height).toFloat())
                drawCircle(Color.White, radius = 8.dp.toPx(), center = epicentre)
                drawCircle(dot, radius = 6.dp.toPx(), center = epicentre)
            }
        }
        // The tiles' licence requires a visible attribution on the map.
        Text(
            "© OpenStreetMap contributors",
            style = MaterialTheme.typography.labelSmall,
            color = Color.Black,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .background(Color.White.copy(alpha = 0.8f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}

private val MAP_SIZE = 256.dp
