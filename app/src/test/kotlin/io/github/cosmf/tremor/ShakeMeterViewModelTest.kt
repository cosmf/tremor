package io.github.cosmf.tremor

import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.sensing.AccelerationSample
import io.github.cosmf.tremor.sensing.AccelerometerSource
import io.github.cosmf.tremor.sensing.StaLtaShakeDetector
import io.github.cosmf.tremor.ui.meter.ShakeMeterViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShakeMeterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** Plays a recorded signal, and counts how often the "sensor" was switched on. */
    private class FakeAccelerometer(
        private val signal: List<AccelerationSample>,
        override val isAvailable: Boolean = true,
    ) : AccelerometerSource {
        var starts = 0
        override fun samples(): Flow<AccelerationSample> = flow {
            starts++
            signal.forEach { emit(it) }
        }
    }

    @Test
    fun `a shake picked up by the sensor becomes the last event`() = runTest {
        val source = FakeAccelerometer(SignalBuilder().quiet(15.0).shake(4.0, amplitude = 0.5).quiet(10.0).build())
        val viewModel = ShakeMeterViewModel(source, StaLtaShakeDetector())

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val event = viewModel.uiState.value.lastEvent
        assertNotNull(event)
        assertEquals(Intensity.MODERATE, event!!.intensity)
        assertFalse(viewModel.uiState.value.shaking)
    }

    @Test
    fun `the sensor is on only while the screen collects`() = runTest {
        val source = FakeAccelerometer(emptyList())
        val viewModel = ShakeMeterViewModel(source, StaLtaShakeDetector())
        advanceUntilIdle()
        assertEquals(0, source.starts)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(1, source.starts)
    }

    @Test
    fun `a phone without an accelerometer is reported, not crashed on`() = runTest {
        val viewModel = ShakeMeterViewModel(FakeAccelerometer(emptyList(), isAvailable = false), StaLtaShakeDetector())

        assertFalse(viewModel.uiState.value.sensorAvailable)
    }
}
