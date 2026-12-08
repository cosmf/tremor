package io.github.cosmf.tremor

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.cosmf.tremor.sensing.AccelerationSample
import io.github.cosmf.tremor.sensing.SensorManagerAccelerometer
import io.github.cosmf.tremor.sensing.StaLtaShakeDetector
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.sqrt

/**
 * INSTRUMENTED tests of the integrated concept's device side: the real accelerometer through the
 * Flow wrapper, and the detector's cost on the device itself (logged under the tag "Tremor").
 */
@RunWith(AndroidJUnit4::class)
class AccelerometerSourceTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun the_real_sensor_delivers_gravity_while_collected() = runBlocking {
        val source = SensorManagerAccelerometer(context)
        assumeTrue("this device has no accelerometer", source.isAvailable)

        val samples = withTimeout(15_000) { source.samples().take(50).toList() }

        val gravity = samples.map { sqrt(it.x * it.x + it.y * it.y + it.z * it.z).toDouble() }.average()
        assertEquals(9.81, gravity, 1.0)
        val seconds = (samples.last().timestampNanos - samples.first().timestampNanos) / 1e9
        val hz = (samples.size - 1) / seconds
        Log.i(TAG, "accelerometer delivered %.0f Hz (asked for 50)".format(hz))
        assertTrue("rate $hz Hz", hz in 5.0..500.0)
    }

    @Test
    fun the_detector_costs_microseconds_per_sample_on_the_device() {
        val hour = List(180_000) { i -> AccelerationSample(i * 20_000_000L, 0.01f * (i * 7919 % 13 - 6), 0f, 9.81f) }
        val detector = StaLtaShakeDetector()
        repeat(2) { hour.forEach(detector::update); detector.reset() }

        val start = SystemClock.elapsedRealtimeNanos()
        hour.forEach(detector::update)
        val nanos = SystemClock.elapsedRealtimeNanos() - start

        val perSample = nanos.toDouble() / hour.size
        Log.i(TAG, "StaLtaShakeDetector on the device: %.0f ns per sample, %d ms per hour of data".format(perSample, nanos / 1_000_000))
        assertTrue("too slow: $perSample ns per sample", perSample < 50_000)
    }

    companion object {
        const val TAG = "Tremor"
    }
}
