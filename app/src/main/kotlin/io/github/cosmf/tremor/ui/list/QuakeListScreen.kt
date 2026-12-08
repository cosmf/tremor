package io.github.cosmf.tremor.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.cosmf.tremor.ui.components.QuakeRow
import io.github.cosmf.tremor.ui.components.formatMagnitude
import io.github.cosmf.tremor.ui.components.timeAgo

/**
 * The list screen. Stateless: it renders [state] and reports events up; the ViewModel is hoisted in
 * the navigation graph. Pull down (or tap Refresh) to refresh; what is shown always comes from the
 * phone's own store, with a line saying how old it is.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuakeListScreen(
    state: QuakeListUiState,
    onMinMagnitudeChange: (Double) -> Unit,
    onRefresh: () -> Unit,
    onQuakeClick: (String) -> Unit,
    onOpenShakeMeter: () -> Unit = {},
    modifier: Modifier = Modifier,
    banner: @Composable () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Tremor") },
                actions = {
                    TextButton(onClick = onOpenShakeMeter) { Text("Meter") }
                    TextButton(onClick = onRefresh, enabled = !state.isRefreshing) { Text("Refresh") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SyncStatusLine(state, Modifier.padding(horizontal = 16.dp))
            banner()
            MagnitudeFilter(
                selected = state.minMagnitude,
                onSelect = onMinMagnitudeChange,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(Modifier.fillMaxSize()) {
                    if (state.quakes.isEmpty()) {
                        item { EmptyMessage(state) }
                    } else {
                        items(items = state.quakes, key = { it.id }) { quake ->
                            QuakeRow(quake = quake, onClick = { onQuakeClick(quake.id) })
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncStatusLine(state: QuakeListUiState, modifier: Modifier = Modifier) {
    val sync = state.syncStatus
    Column(modifier) {
        val lastSuccess = sync.lastSuccessAt
        val freshness = when {
            lastSuccess != null -> "Updated ${timeAgo(lastSuccess)}"
            state.isRefreshing -> "Loading earthquakes…"
            else -> "Not updated yet"
        }
        Text(freshness, style = MaterialTheme.typography.labelMedium)
        if (sync.lastAttemptFailed && !state.isRefreshing) {
            Text(
                text = "Last refresh failed: ${sync.lastError}. Showing what is saved on this phone.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (state.pendingReports > 0) {
            Text(
                text = "${state.pendingReports} felt report(s) waiting to be sent",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private val magnitudeFilters = listOf(0.0 to "All", 3.0 to "M3+", 4.0 to "M4+")

@Composable
private fun MagnitudeFilter(selected: Double, onSelect: (Double) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        magnitudeFilters.forEach { (value, label) ->
            FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

@Composable
private fun EmptyMessage(state: QuakeListUiState) {
    val text = when {
        !state.isLoaded || state.isRefreshing -> "Loading…"
        state.syncStatus.lastSuccessAt == null && state.syncStatus.lastAttemptFailed ->
            "Nothing is saved on this phone yet, and the catalogue could not be reached. " +
                "Tremor will try again when you are online; pull down to retry now."
        state.minMagnitude > 0 -> "No earthquakes of magnitude ${formatMagnitude(state.minMagnitude)} or more."
        else -> "No earthquakes to show."
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(24.dp))
}
