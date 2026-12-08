package io.github.cosmf.tremor.ui.meter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.cosmf.tremor.R
import io.github.cosmf.tremor.model.Intensity
import java.util.Locale

private const val FULL_SCALE = 1.0 // m/s²: the level bar is full at about intensity V

/** The shake meter screen. Stateless: the state comes from [ShakeMeterViewModel]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShakeMeterScreen(
    state: ShakeMeterUiState,
    canUseForReport: Boolean,
    onUseForReport: (Intensity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Shake meter") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.sensorAvailable) {
                Text("This phone has no accelerometer, so it cannot measure shaking.")
                return@Column
            }
            Text(
                "Put the phone flat on a table or on the floor and leave it there. Tremor listens while this " +
                    "screen is open, and what it measures stays on the phone.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                if (state.shaking) "Shaking now" else "Listening…",
                style = MaterialTheme.typography.titleMedium,
                color = if (state.shaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            LinearProgressIndicator(
                progress = { (state.level / FULL_SCALE).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Motion now: ${formatAcceleration(state.level)}", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            val event = state.lastEvent
            if (event == null) {
                Text("No shaking detected yet.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("Last shake: ${event.intensity.label}", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Peak ${formatAcceleration(event.peakAcceleration)}, for " +
                        String.format(Locale.US, "%.0f", event.durationSeconds) + " s. ${event.intensity.description}.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (canUseForReport) {
                    Button(onClick = { onUseForReport(event.intensity) }) { Text("Use ${event.intensity.label} for my report") }
                }
            }
            Text(
                "A phone is not a seismometer. This is an estimate from the peak acceleration (Wald et al., " +
                    "1999), and handling the phone shakes it too; you confirm the report.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun formatAcceleration(metersPerSecond2: Double): String =
    String.format(Locale.US, "%.2f m/s² (%.3f g)", metersPerSecond2, metersPerSecond2 / 9.81)
