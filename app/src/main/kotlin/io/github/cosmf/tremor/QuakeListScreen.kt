package io.github.cosmf.tremor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The first screen: recent earthquakes, newest first, with a magnitude filter. Prototype shortcut:
 * the filter is held in a plain `remember`, so it resets when the Activity is recreated.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuakeListScreen(
    quakes: List<Quake>,
    reportCount: Int,
    onQuakeClick: (String) -> Unit,
    onStressTest: () -> Unit,
) {
    var minMagnitude by remember { mutableDoubleStateOf(0.0) }
    val visible = quakes.filter { it.magnitude >= minMagnitude }.sortedByDescending { it.time }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tremor") },
                actions = { TextButton(onClick = onStressTest) { Text("+500") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Text(
                text = "Prototype: sample data, no network yet. $reportCount felt report(s) this session.",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                listOf(0.0 to "All", 3.0 to "M3+", 4.0 to "M4+").forEach { (value, label) ->
                    FilterChip(
                        selected = minMagnitude == value,
                        onClick = { minMagnitude = value },
                        label = { Text(label) },
                    )
                }
                Text("${visible.size} shown", style = MaterialTheme.typography.labelMedium)
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(items = visible, key = { it.id }) { quake ->
                    QuakeRow(quake = quake, onClick = { onQuakeClick(quake.id) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun QuakeRow(quake: Quake, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        MagnitudeBadge(quake.magnitude)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(quake.region, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${timeAgo(quake.time)} · depth ${quake.depthKm.roundToInt()} km · " +
                    "${quake.distanceFromHomeKm().roundToInt()} km from $HOME_NAME",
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
