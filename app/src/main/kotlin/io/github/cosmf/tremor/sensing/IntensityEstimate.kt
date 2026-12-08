package io.github.cosmf.tremor.sensing

import io.github.cosmf.tremor.model.Intensity
import kotlin.math.log10
import kotlin.math.max

/**
 * From peak ground acceleration to felt intensity, with the relations of Wald, Quitoriano, Heaton and
 * Kanamori (1999) between peak acceleration (cm/s²) and Modified Mercalli Intensity:
 * MMI = 2.20 log10(PGA) + 1.00 below intensity V, and MMI = 3.66 log10(PGA) - 1.66 from V up.
 * They were fitted to California strong-motion stations, not to phones on tables, so the result is a
 * suggestion the user confirms, never a measurement Tremor reports on its own.
 */
object IntensityEstimate {

    fun mercalliFromPeakAcceleration(metersPerSecond2: Double): Double {
        val logPga = log10(max(metersPerSecond2 * 100.0, 1e-6))
        val low = 2.20 * logPga + 1.00
        return if (low < 5.0) max(low, 1.0) else 3.66 * logPga - 1.66
    }

    /** Tremor's five levels: I, II-III, IV, V-VI, VII and above. */
    fun fromPeakAcceleration(metersPerSecond2: Double): Intensity {
        val mmi = mercalliFromPeakAcceleration(metersPerSecond2)
        return when {
            mmi < 2.0 -> Intensity.NOT_FELT
            mmi < 4.0 -> Intensity.WEAK
            mmi < 5.0 -> Intensity.MODERATE
            mmi < 7.0 -> Intensity.STRONG
            else -> Intensity.SEVERE
        }
    }
}
