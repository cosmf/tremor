package io.github.cosmf.tremor

import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.sensing.AccelerationSample
import io.github.cosmf.tremor.sensing.ShakeReading
import io.github.cosmf.tremor.sensing.StaLtaShakeDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The detector on synthetic signals: what it must report, and what it must not. */
class StaLtaShakeDetectorTest {

    private fun run(samples: List<AccelerationSample>, detector: StaLtaShakeDetector = StaLtaShakeDetector()): List<ShakeReading> =
        samples.map(detector::update)

    @Test
    fun `a phone lying still never triggers`() {
        val readings = run(SignalBuilder().quiet(60.0).build())

        assertTrue(readings.none { it.shaking })
    }

    @Test
    fun `gravity on any axis is not motion`() {
        val readings = run(SignalBuilder(gravity = Triple(9.81, 0.0, 0.0)).quiet(30.0).build())

        assertTrue(readings.none { it.shaking })
    }

    @Test
    fun `seconds of shaking make one event, with its peak and intensity`() {
        val readings = run(SignalBuilder().quiet(15.0).shake(4.0, amplitude = 0.5).quiet(10.0).build())

        val events = readings.mapNotNull { it.completedEvent }
        assertEquals(1, events.size)
        val event = events.single()
        assertEquals(0.5, event.peakAcceleration, 0.05)
        assertEquals(Intensity.MODERATE, event.intensity) // 50 cm/s² is about intensity IV-V
        assertTrue("lasted ${event.durationSeconds} s", event.durationSeconds in 4.0..7.0)
        assertTrue(readings.last().shaking.not())
    }

    @Test
    fun `a knock on the table triggers but is not reported as a shake`() {
        val readings = run(SignalBuilder().quiet(15.0).knock(peak = 5.0).quiet(10.0).build())

        assertTrue(readings.any { it.shaking })
        assertTrue(readings.none { it.completedEvent != null })
    }

    @Test
    fun `putting the phone down at an angle is not a shake`() {
        // Gravity moves from z towards y (a 30 degree tilt) in half a second, then stays.
        val detector = StaLtaShakeDetector()
        val still = SignalBuilder().quiet(15.0).build()
        val tilted = SignalBuilder(gravity = Triple(0.0, 4.9, 8.5), seed = 3).quiet(20.0).build()
            .map { it.copy(timestampNanos = it.timestampNanos + still.last().timestampNanos + 20_000_000) }
        val readings = run(still + tilted, detector)

        assertTrue(readings.none { it.completedEvent != null })
        assertTrue("it must not stay triggered", readings.takeLast(50).none { it.shaking })
    }

    @Test
    fun `a steady vibration becomes the background instead of an endless shake`() {
        // A washing machine next to the phone: 0.3 m/s² at 10 Hz for five minutes.
        val readings = run(SignalBuilder().quiet(15.0).shake(300.0, amplitude = 0.3, frequencyHz = 10.0).build())

        assertTrue(readings.any { it.shaking })
        assertTrue(readings.none { it.completedEvent != null })
        assertTrue("it must settle", readings.takeLast(60 * 50).none { it.shaking })
    }

    @Test
    fun `after a reset the next measurement starts from scratch`() {
        val detector = StaLtaShakeDetector()
        run(SignalBuilder().quiet(15.0).shake(2.0, amplitude = 1.0).build(), detector) // stopped mid-shake
        detector.reset()

        val readings = run(SignalBuilder(seed = 7).quiet(30.0).build(), detector)
        assertTrue(readings.none { it.shaking })
    }
}
