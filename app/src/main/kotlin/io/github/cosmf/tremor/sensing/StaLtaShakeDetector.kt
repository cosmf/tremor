package io.github.cosmf.tremor.sensing

import javax.inject.Inject
import kotlin.math.max
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * The classic seismological trigger, STA/LTA, on the phone's accelerometer:
 *  1. High-pass each axis (time constant 1 s): gravity, and the slow change when the phone is tilted
 *     or put down, fade away; shaking passes almost untouched (95% at 0.5 Hz, more above).
 *  2. STA, a short-term average of the motion (0.5 s), against LTA, a long-term average (10 s): the
 *     background noise of the place where the phone lies. During a 2 s warm-up LTA is a plain mean,
 *     so the baseline is right from the start; while triggered it is frozen.
 *  3. Trigger when STA rises above 4 x LTA (and above the sensor's own noise); end when it falls below
 *     1.5 x LTA (or the noise floor).
 *  4. Report the event only if it looks like ground shaking: strong for at least 1 s in total, and
 *     going back and forth (sign changes on some axis). A knock on the table or a tap on the screen
 *     is strong for an instant; a tilt is strong for seconds but never changes sign.
 *
 * Plain Kotlin, a few dozen arithmetic operations per sample (ShakeDetectorCostTest measures it), so
 * it runs anywhere and is tested on the JVM with synthetic signals. Not thread-safe: one detector per
 * measurement.
 */
class StaLtaShakeDetector @Inject constructor() : ShakeDetector {

    private var initialized = false
    private var firstNanos = 0L
    private var lastNanos = 0L
    private var samplesSeen = 0
    private val lastRaw = DoubleArray(3)
    private val motion = DoubleArray(3) // high-passed acceleration per axis, m/s²
    private var sta = 0.0
    private var lta = 0.0

    private var shaking = false
    private var eventStartNanos = 0L
    private var eventPeak = 0.0
    private var strongSeconds = 0.0
    private val lastSign = IntArray(3)
    private val signChanges = IntArray(3)

    override fun update(sample: AccelerationSample): ShakeReading {
        val raw = doubleArrayOf(sample.x.toDouble(), sample.y.toDouble(), sample.z.toDouble())
        if (!initialized) {
            initialized = true
            firstNanos = sample.timestampNanos
            lastNanos = sample.timestampNanos
            samplesSeen = 0
            raw.copyInto(lastRaw)
            motion.fill(0.0)
            return ShakeReading.IDLE
        }
        val dt = ((sample.timestampNanos - lastNanos) / 1e9).coerceIn(0.0, MAX_STEP_SECONDS)
        lastNanos = sample.timestampNanos
        samplesSeen++

        // 1. First-order high-pass: y[n] = a * (y[n-1] + x[n] - x[n-1]).
        val a = HIGH_PASS_SECONDS / (HIGH_PASS_SECONDS + dt)
        for (axis in 0..2) {
            motion[axis] = a * (motion[axis] + raw[axis] - lastRaw[axis])
            lastRaw[axis] = raw[axis]
        }
        val level = sqrt(motion[0] * motion[0] + motion[1] * motion[1] + motion[2] * motion[2])

        // 2. Short-term and long-term averages.
        sta += smoothing(dt, STA_SECONDS) * (level - sta)
        val warmedUp = (sample.timestampNanos - firstNanos) / 1e9 >= WARM_UP_SECONDS
        if (!shaking) {
            lta += if (warmedUp) smoothing(dt, LTA_SECONDS) * (level - lta) else (level - lta) / samplesSeen
        }
        val baseline = max(lta, NOISE_FLOOR)
        val ratio = sta / baseline

        // 3 and 4. Trigger, follow the event, end it, and decide whether it was a shake.
        var completed: ShakeEvent? = null
        if (!shaking) {
            if (warmedUp && ratio >= TRIGGER_RATIO && sta >= MIN_LEVEL) startEvent(sample.timestampNanos, level)
        } else {
            eventPeak = max(eventPeak, level)
            if (level >= STRONG_RATIO * baseline) strongSeconds += dt
            countSignChanges()
            val tooLong = (sample.timestampNanos - eventStartNanos) / 1e9 > MAX_EVENT_SECONDS
            if (sta < max(DETRIGGER_RATIO * baseline, MIN_LEVEL) || tooLong) {
                shaking = false
                // Two minutes of shaking is a machine, not an earthquake: it becomes the background.
                // Otherwise the frozen long-term average would trigger again on the very next sample.
                if (tooLong) lta = sta
                val backAndForth = signChanges.max() >= MIN_SIGN_CHANGES_PER_SECOND * strongSeconds
                if (!tooLong && strongSeconds >= MIN_STRONG_SECONDS && backAndForth) {
                    completed = ShakeEvent(eventStartNanos, sample.timestampNanos, eventPeak)
                }
            }
        }
        return ShakeReading(shaking = shaking, level = sta, ratio = ratio, completedEvent = completed)
    }

    override fun reset() {
        initialized = false
        sta = 0.0
        lta = 0.0
        shaking = false
    }

    private fun startEvent(nanos: Long, level: Double) {
        shaking = true
        eventStartNanos = nanos
        eventPeak = level
        strongSeconds = 0.0
        lastSign.fill(0)
        signChanges.fill(0)
    }

    /** Counts, per axis, the swings from one side to the other, ignoring wiggles below a quarter of the peak. */
    private fun countSignChanges() {
        val threshold = SWING_FRACTION * eventPeak
        for (axis in 0..2) {
            val sign = when {
                motion[axis] > threshold -> 1
                motion[axis] < -threshold -> -1
                else -> 0
            }
            if (sign != 0) {
                if (lastSign[axis] != 0 && sign != lastSign[axis]) signChanges[axis]++
                lastSign[axis] = sign
            }
        }
    }

    /** The weight of a new sample in an exponential average with time constant [seconds]. */
    private fun smoothing(dt: Double, seconds: Double): Double = 1.0 - exp(-dt / seconds)

    companion object {
        const val HIGH_PASS_SECONDS = 1.0
        const val STA_SECONDS = 0.5
        const val LTA_SECONDS = 10.0
        const val TRIGGER_RATIO = 4.0
        const val DETRIGGER_RATIO = 1.5
        const val STRONG_RATIO = 3.0

        /** m/s². A phone's accelerometer at rest reads about this much noise. */
        const val MIN_LEVEL = 0.02
        const val NOISE_FLOOR = 0.005
        const val WARM_UP_SECONDS = 2.0
        const val MIN_STRONG_SECONDS = 1.0

        /** A swing back and forth is 2 sign changes: 0.8 per second accepts shaking down to 0.4 Hz. */
        const val MIN_SIGN_CHANGES_PER_SECOND = 0.8
        const val SWING_FRACTION = 0.25
        const val MAX_EVENT_SECONDS = 120.0
        const val MAX_STEP_SECONDS = 0.5
    }
}
