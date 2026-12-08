package io.github.cosmf.tremor.sensing

import io.github.cosmf.tremor.model.Intensity

/** One accelerometer reading in m/s², gravity included, with the sensor's timestamp in nanoseconds. */
data class AccelerationSample(val timestampNanos: Long, val x: Float, val y: Float, val z: Float)

/**
 * Lab 10, the integrated concept: turns raw acceleration into "is it shaking, and how hard".
 *
 * An interface, because WHERE this runs is the placement decision Tremor defends (SYSTEMS.md): the
 * implementation bound in di/AppModule runs on the phone, so raw sensor data never leaves it. A
 * detector that streamed samples to a server would implement the same interface, and nothing above it
 * (the ViewModel, the screen, the tests of both) would change.
 */
interface ShakeDetector {
    /** Feeds one sample, in timestamp order, and returns the detector's view after it. */
    fun update(sample: AccelerationSample): ShakeReading

    /** Forgets everything: the next sample starts a new measurement. */
    fun reset()
}

data class ShakeReading(
    /** The detector is triggered: the phone is shaking now. */
    val shaking: Boolean,
    /** The motion now, gravity removed: a short-term average, in m/s². */
    val level: Double,
    /** The short-term over long-term average ratio that decides the trigger. */
    val ratio: Double,
    /** Set on the one sample where a shake ends, if it was long and strong enough to count. */
    val completedEvent: ShakeEvent? = null,
) {
    companion object {
        val IDLE = ShakeReading(shaking = false, level = 0.0, ratio = 0.0)
    }
}

/** A shake the phone felt: when, how long, and its peak acceleration without gravity (m/s²). */
data class ShakeEvent(val startNanos: Long, val endNanos: Long, val peakAcceleration: Double) {
    val durationSeconds: Double get() = (endNanos - startNanos) / 1e9
    val intensity: Intensity get() = IntensityEstimate.fromPeakAcceleration(peakAcceleration)
}
