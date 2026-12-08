package io.github.cosmf.tremor.ui.detail

import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.cosmf.tremor.R
import io.github.cosmf.tremor.model.FeltReport
import io.github.cosmf.tremor.model.Home
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.UploadState
import io.github.cosmf.tremor.model.distanceFromHomeKm
import io.github.cosmf.tremor.ui.components.MagnitudeBadge
import io.github.cosmf.tremor.ui.components.formatLocalTime
import io.github.cosmf.tremor.ui.components.formatMagnitude
import io.github.cosmf.tremor.ui.components.timeAgo
import java.util.Locale
import kotlin.math.roundToInt

/** The detail screen: one quake, the "Did you feel it?" form, and the user's reports. Stateless. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuakeDetailScreen(
    state: QuakeDetailUiState,
    draft: ReportDraft,
    onIntensitySelect: (Intensity) -> Unit,
    onCommentChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    onMeasure: () -> Unit = {},
) {
    val quake = state.quake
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
        when {
            !state.isLoaded -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            quake == null -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("This earthquake is not stored on this phone any more.")
            }
            else -> Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding()
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                QuakeFacts(quake)
                HorizontalDivider()
                FeltReportForm(draft, onIntensitySelect, onCommentChange, onSubmit, onMeasure)
                ReportList(state.reports)
            }
        }
    }
}

@Composable
private fun QuakeFacts(quake: Quake) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MagnitudeBadge(quake.magnitude, size = 72.dp)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(quake.displayName, style = MaterialTheme.typography.headlineSmall)
            Text(formatLocalTime(quake.time), style = MaterialTheme.typography.bodyMedium)
        }
    }
    val depthNote = if (quake.depthKm >= 70) " (intermediate depth: felt over a wide area)" else ""
    Text("Magnitude: ${formatMagnitude(quake.magnitude)} ${quake.magnitudeType}")
    Text("Depth: ${quake.depthKm.roundToInt()} km$depthNote")
    Text(String.format(Locale.US, "Epicentre: %.2f° N, %.2f° E", quake.latitude, quake.longitude))
    Text("Distance: ${quake.distanceFromHomeKm().roundToInt()} km from ${Home.NAME}")
    EpicentreMap(quake.latitude, quake.longitude)
}

@Composable
private fun FeltReportForm(
    draft: ReportDraft,
    onIntensitySelect: (Intensity) -> Unit,
    onCommentChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onMeasure: () -> Unit,
) {
    Text("Did you feel it?", style = MaterialTheme.typography.titleMedium)
    Column(Modifier.selectableGroup()) {
        Intensity.entries.forEach { option ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = draft.intensity == option,
                        onClick = { onIntensitySelect(option) },
                        role = Role.RadioButton,
                    )
                    .padding(vertical = 4.dp),
            ) {
                RadioButton(selected = draft.intensity == option, onClick = null)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(option.label, style = MaterialTheme.typography.bodyLarge)
                    Text(option.description, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    OutlinedTextField(
        value = draft.comment,
        onValueChange = onCommentChange,
        label = { Text("Comment (optional)") },
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onSubmit, enabled = draft.canSubmit) { Text("Save report") }
        TextButton(onClick = onMeasure) { Text("Measure with the phone") }
    }
    Text(
        "Reports are saved on this phone first and sent when there is a connection.",
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun ReportList(reports: List<FeltReport>) {
    if (reports.isEmpty()) return
    Text("Your reports for this earthquake", style = MaterialTheme.typography.titleMedium)
    reports.forEach { report ->
        val sentAt = report.sentAt
        val status = when {
            report.uploadState == UploadState.PENDING -> "saved on this phone, waiting to be sent"
            sentAt != null -> "sent ${timeAgo(sentAt)}"
            else -> "sent"
        }
        val comment = if (report.comment.isNotBlank()) ": ${report.comment}" else ""
        Text(
            "• ${report.intensity.label}$comment (${timeAgo(report.createdAt)}, $status)",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
