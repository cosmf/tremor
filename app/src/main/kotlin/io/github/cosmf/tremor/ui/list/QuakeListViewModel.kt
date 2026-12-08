package io.github.cosmf.tremor.ui.list

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cosmf.tremor.data.QuakeRepository
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.SyncStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything the list screen shows, as one immutable value. */
data class QuakeListUiState(
    val quakes: List<Quake> = emptyList(),
    val minMagnitude: Double = 0.0,
    val isRefreshing: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.NEVER,
    val pendingReports: Int = 0,
    /** False until the first read of the local store has arrived. */
    val isLoaded: Boolean = false,
)

/**
 * State holder for the list screen. Unidirectional data flow: the screen renders [uiState] and calls
 * [setMinMagnitude] / [refresh]; nothing else changes the state.
 *
 * The quakes come from the repository's local store (Flow), never from a network call's return
 * value. The magnitude filter lives in the [SavedStateHandle], so it survives rotation AND process
 * death; the in-flight refresh flag is transient and is not saved.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class QuakeListViewModel @Inject constructor(
    private val repository: QuakeRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val minMagnitude = savedStateHandle.getStateFlow(KEY_MIN_MAGNITUDE, 0.0)
    private val isRefreshing = MutableStateFlow(false)

    val uiState: StateFlow<QuakeListUiState> = combine(
        minMagnitude.flatMapLatest { repository.observeQuakes(it) },
        minMagnitude,
        repository.observeSyncStatus(),
        repository.observePendingReportCount(),
        isRefreshing,
    ) { quakes, minMag, syncStatus, pending, refreshing ->
        QuakeListUiState(
            quakes = quakes,
            minMagnitude = minMag,
            isRefreshing = refreshing,
            syncStatus = syncStatus,
            pendingReports = pending,
            isLoaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuakeListUiState())

    init {
        // Opening the app is a good moment to refresh in the foreground; the background sync keeps
        // the store fresh the rest of the time.
        refresh()
    }

    fun setMinMagnitude(value: Double) {
        savedStateHandle[KEY_MIN_MAGNITUDE] = value
    }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            try {
                repository.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Nothing to do here: the repository records the failure in the sync status, which
                // this screen already observes, and the cached quakes stay on screen.
            } finally {
                isRefreshing.value = false
            }
        }
    }

    companion object {
        const val KEY_MIN_MAGNITUDE = "minMagnitude"
    }
}
