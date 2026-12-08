package io.github.cosmf.tremor.sensing

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject

/** Where acceleration comes from. The real sensor in the app; synthetic signals in the tests. */
interface AccelerometerSource {
    /** False on a device without an accelerometer; [samples] is then empty. */
    val isAvailable: Boolean

    /** Readings at about [SAMPLING_HZ], for as long as they are collected, and only then. */
    fun samples(): Flow<AccelerationSample>

    companion object {
        /** Enough for felt shaking (most of its energy is below 10 Hz), and below the 200 Hz cap that
         *  would need the HIGH_SAMPLING_RATE_SENSORS permission. */
        const val SAMPLING_HZ = 50
    }
}

/**
 * The phone's accelerometer, as a cold Flow: the listener is registered when collection starts and
 * unregistered when it stops (awaitClose), so the sensor is powered only while the shake meter is on
 * screen. No runtime permission is needed for the accelerometer.
 */
class SensorManagerAccelerometer @Inject constructor(
    @ApplicationContext context: Context,
) : AccelerometerSource {

    private val sensorManager: SensorManager? = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    override val isAvailable: Boolean get() = sensor != null

    override fun samples(): Flow<AccelerationSample> {
        val manager = sensorManager ?: return emptyFlow()
        val accelerometer = sensor ?: return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    trySend(AccelerationSample(event.timestamp, event.values[0], event.values[1], event.values[2]))
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            manager.registerListener(listener, accelerometer, 1_000_000 / AccelerometerSource.SAMPLING_HZ)
            awaitClose { manager.unregisterListener(listener) }
        }.buffer(capacity = 256) // a slow collector drops samples instead of blocking the sensor thread
    }
}
