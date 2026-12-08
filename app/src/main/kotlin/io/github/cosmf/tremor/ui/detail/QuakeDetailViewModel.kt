package io.github.cosmf.tremor.ui.detail

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cosmf.tremor.data.QuakeRepository
import io.github.cosmf.tremor.model.FeltReport
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.sync.SyncScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the detail screen shows from the store: the quake and the user's reports about it. */
data class QuakeDetailUiState(
    val quake: Quake? = null,
    val reports: List<FeltReport> = emptyList(),
    /** False until the first read of the local store has arrived. */
    val isLoaded: Boolean = false,
)

/** The half-written "Did you feel it?" report. */
data class ReportDraft(
    val intensity: Intensity? = null,
    val comment: String = "",
) {
    val canSubmit: Boolean get() = intensity != null
}

/**
 * State holder for the detail screen of one quake ([quakeId] comes from the navigation route).
 *
 * Two kinds of state, kept apart on purpose:
 *  - [uiState]: the quake and its reports, observed from the repository's store.
 *  - [draft]: what the user is typing. It is Compose state, so the text field updates synchronously
 *    while typing, and it is mirrored into the [SavedStateHandle], so a half-written report survives
 *    process death, not just rotation (the Lab 3 prototype lost it on both).
 */
@HiltViewModel
class QuakeDetailViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: QuakeRepository,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {

    /** The route's argument: type-safe navigation puts it in the SavedStateHandle under its name. */
    private val quakeId: String = checkNotNull(savedStateHandle[KEY_QUAKE_ID]) { "QuakeDetailRoute without a quakeId" }

    val uiState: StateFlow<QuakeDetailUiState> = combine(
        repository.observeQuake(quakeId),
        repository.observeReports(quakeId),
    ) { quake, reports -> QuakeDetailUiState(quake, reports, isLoaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuakeDetailUiState())

    var draft by mutableStateOf(
        ReportDraft(
            intensity = savedStateHandle.get<String>(KEY_INTENSITY)
                ?.let { name -> Intensity.entries.firstOrNull { it.name == name } },
            comment = savedStateHandle[KEY_COMMENT] ?: "",
        ),
    )
        private set

    fun selectIntensity(intensity: Intensity) = updateDraft(draft.copy(intensity = intensity))

    fun updateComment(comment: String) = updateDraft(draft.copy(comment = comment.take(MAX_COMMENT_LENGTH)))

    /**
     * Save the report on the device, then ask for an upload. The draft is cleared only once the report
     * is stored. The upload itself waits for a network, in the background (WorkManager).
     */
    fun submit() {
        val intensity = draft.intensity ?: return
        val comment = draft.comment.trim()
        viewModelScope.launch {
            repository.submitReport(quakeId, intensity, comment)
            updateDraft(ReportDraft())
            syncScheduler.requestReportUpload()
        }
    }

    private fun updateDraft(newDraft: ReportDraft) {
        draft = newDraft
        savedStateHandle[KEY_INTENSITY] = newDraft.intensity?.name
        savedStateHandle[KEY_COMMENT] = newDraft.comment
    }

    companion object {
        const val KEY_QUAKE_ID = "quakeId"
        const val KEY_INTENSITY = "draftIntensity"
        const val KEY_COMMENT = "draftComment"
        const val MAX_COMMENT_LENGTH = 500
    }
}
