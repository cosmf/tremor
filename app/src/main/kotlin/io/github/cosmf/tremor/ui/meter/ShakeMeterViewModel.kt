package io.github.cosmf.tremor.ui.meter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cosmf.tremor.sensing.AccelerometerSource
import io.github.cosmf.tremor.sensing.ShakeDetector
import io.github.cosmf.tremor.sensing.ShakeEvent
import io.github.cosmf.tremor.sensing.ShakeReading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ShakeMeterUiState(
    val sensorAvailable: Boolean = true,
    val shaking: Boolean = false,
    /** The motion now, m/s². */
    val level: Double = 0.0,
    val lastEvent: ShakeEvent? = null,
)

/**
 * The shake meter: accelerometer -> detector -> UI state. The sensor runs only while the screen
 * collects the state (stopped 1 s after the screen goes away, so a rotation does not restart it), and
 * each new measurement starts from a fresh detector. The last shake is kept while the meter lives.
 */
@HiltViewModel
class ShakeMeterViewModel @Inject constructor(
    private val source: AccelerometerSource,
    private val detector: ShakeDetector,
) : ViewModel() {

    private val lastEvent = MutableStateFlow<ShakeEvent?>(null)

    private val readings = source.samples()
        .onStart { detector.reset() }
        .map { sample -> detector.update(sample) }
        .onEach { reading -> reading.completedEvent?.let { lastEvent.value = it } }

    val uiState: StateFlow<ShakeMeterUiState> =
        combine(readings.onStart { emit(ShakeReading.IDLE) }, lastEvent) { reading, event ->
            ShakeMeterUiState(
                sensorAvailable = source.isAvailable,
                shaking = reading.shaking,
                level = reading.level,
                lastEvent = event,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ShakeMeterUiState(sensorAvailable = source.isAvailable),
        )

    companion object {
        const val STOP_TIMEOUT_MS = 1_000L
    }
}
