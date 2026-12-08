package io.github.cosmf.tremor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.cosmf.tremor.model.Home
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.distanceFromHomeKm
import kotlin.math.roundToInt

@Composable
fun QuakeRow(quake: Quake, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        MagnitudeBadge(quake.magnitude)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(quake.displayName, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${timeAgo(quake.time)} · depth ${quake.depthKm.roundToInt()} km · " +
                    "${quake.distanceFromHomeKm().roundToInt()} km from ${Home.NAME}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** A coloured circle with the magnitude: green below 3, amber from 3, orange from 4, dark red from 5. */
@Composable
fun MagnitudeBadge(magnitude: Double, size: Dp = 48.dp) {
    val color = when {
        magnitude >= 5.0 -> Color(0xFF8C1D18)
        magnitude >= 4.0 -> Color(0xFFD84315)
        magnitude >= 3.0 -> Color(0xFFF9A825)
        else -> Color(0xFF2E7D32)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size).clip(CircleShape).background(color),
    ) {
        Text(formatMagnitude(magnitude), color = Color.White, fontWeight = FontWeight.Bold)
    }
}
