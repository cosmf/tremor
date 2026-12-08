package io.github.cosmf.tremor

import io.github.cosmf.tremor.sensing.AccelerationSample
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

/**
 * Synthetic accelerometer signals at 50 Hz for the detector tests: gravity on one axis, Gaussian sensor
 * noise of 0.01 m/s² on every axis (about what a phone reads at rest), plus the motion each step adds.
 * Seeded, so every run sees the same noise.
 */
class SignalBuilder(
    private val gravity: Triple<Double, Double, Double> = Triple(0.0, 0.0, 9.81),
    private val hz: Int = 50,
    seed: Long = 42,
) {
    private val random = Random(seed)
    private val samples = mutableListOf<AccelerationSample>()
    private val stepNanos = 1_000_000_000L / hz
    private var nanos = 0L

    fun quiet(seconds: Double) = shake(seconds, amplitude = 0.0)

    /** Horizontal shaking: a sine of [amplitude] m/s² at [frequencyHz] on the x axis. */
    fun shake(seconds: Double, amplitude: Double, frequencyHz: Double = 1.5): SignalBuilder {
        repeat((seconds * hz).toInt()) { i -> add(amplitude * sin(2 * PI * frequencyHz * i / hz)) }
        return this
    }

    /** One knock on the table: [peak] m/s² for 40 ms. */
    fun knock(peak: Double): SignalBuilder {
        repeat(2) { add(peak) }
        return this
    }

    fun build(): List<AccelerationSample> = samples.toList()

    private fun add(motionX: Double) {
        samples += AccelerationSample(
            timestampNanos = nanos,
            x = (gravity.first + motionX + noise()).toFloat(),
            y = (gravity.second + noise()).toFloat(),
            z = (gravity.third + noise()).toFloat(),
        )
        nanos += stepNanos
    }

    private fun noise() = random.nextGaussian() * NOISE

    companion object {
        const val NOISE = 0.01
    }
}
