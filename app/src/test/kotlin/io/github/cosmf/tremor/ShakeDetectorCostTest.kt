package io.github.cosmf.tremor

import io.github.cosmf.tremor.sensing.StaLtaShakeDetector
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The placement decision, measured (see SYSTEMS.md): what detecting on the device costs in CPU, next to
 * what sending the raw samples away would cost in data. Prints its numbers; the bound is generous, so a
 * busy CI machine does not fail it.
 */
class ShakeDetectorCostTest {

    @Test
    fun `an hour of 50 Hz samples costs milliseconds of CPU`() {
        val hour = SignalBuilder().quiet(3600.0).build() // 180,000 samples
        val detector = StaLtaShakeDetector()
        repeat(3) { hour.forEach(detector::update); detector.reset() } // let the JIT compile it first

        val start = System.nanoTime()
        hour.forEach(detector::update)
        val nanos = System.nanoTime() - start

        val perSample = nanos.toDouble() / hour.size
        val rawBytesPerHour = hour.size * RAW_SAMPLE_BYTES
        println(
            "StaLtaShakeDetector (JVM): %.0f ns per sample, %d ms per hour of data; streaming the raw samples instead: %.1f MB per hour"
                .format(perSample, nanos / 1_000_000, rawBytesPerHour / 1e6),
        )
        assertTrue("too slow: $perSample ns per sample", perSample < 5_000)
    }

    companion object {
        /** A timestamp (8 bytes) and three floats (12 bytes), before any protocol overhead. */
        const val RAW_SAMPLE_BYTES = 20
    }
}
