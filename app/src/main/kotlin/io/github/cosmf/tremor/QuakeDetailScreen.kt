package io.github.cosmf.tremor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The second screen: one earthquake, plus the "Did you feel it?" form. Reports are handed up to
 * the caller, which keeps them in memory only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuakeDetailScreen(
    quake: Quake?,
    reports: List<FeltReport>,
    onSubmitReport: (Intensity, String) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (quake != null) "M${formatMagnitude(quake.magnitude)} earthquake" else "Earthquake") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        if (quake == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("This earthquake is no longer in memory.")
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MagnitudeBadge(quake.magnitude, size = 72.dp)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(quake.region, style = MaterialTheme.typography.headlineSmall)
                        Text(formatLocalTime(quake.time), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                val depthNote = if (quake.depthKm >= 70) " (intermediate depth: felt over a wide area)" else ""
                InfoLine("Depth", "${quake.depthKm.roundToInt()} km$depthNote")
                InfoLine("Epicentre", String.format(Locale.US, "%.2f° N, %.2f° E", quake.latitude, quake.longitude))
                InfoLine("Distance", "${quake.distanceFromHomeKm().roundToInt()} km from $HOME_NAME")
                HorizontalDivider()
                FeltReportForm(onSubmit = onSubmitReport)
                if (reports.isNotEmpty()) {
                    Text("Your reports for this earthquake", style = MaterialTheme.typography.titleMedium)
                    reports.forEach { report ->
                        val comment = if (report.comment.isNotBlank()) ": ${report.comment}" else ""
                        Text("• ${report.intensity.label}$comment (${timeAgo(report.createdAt)}, kept in memory only)")
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row {
        Text("$label: ", style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FeltReportForm(onSubmit: (Intensity, String) -> Unit) {
    var intensity by remember { mutableStateOf<Intensity?>(null) }
    var comment by remember { mutableStateOf("") }

    Text("Did you feel it?", style = MaterialTheme.typography.titleMedium)
    Column(Modifier.selectableGroup()) {
        Intensity.entries.forEach { option ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = intensity == option, onClick = { intensity = option }, role = Role.RadioButton)
                    .padding(vertical = 4.dp),
            ) {
                RadioButton(selected = intensity == option, onClick = null)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(option.label, style = MaterialTheme.typography.bodyLarge)
                    Text(option.description, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    OutlinedTextField(
        value = comment,
        onValueChange = { comment = it },
        label = { Text("Comment (optional)") },
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        enabled = intensity != null,
        onClick = {
            intensity?.let { onSubmit(it, comment.trim()) }
            intensity = null
            comment = ""
        },
    ) {
        Text("Save report")
    }
}
