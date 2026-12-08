package io.github.cosmf.tremor

import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.sensing.IntensityEstimate
import org.junit.Assert.assertEquals
import org.junit.Test

class IntensityEstimateTest {

    @Test
    fun `peak acceleration maps to the five felt levels`() {
        assertEquals(Intensity.NOT_FELT, IntensityEstimate.fromPeakAcceleration(0.01)) // 1 cm/s²
        assertEquals(Intensity.WEAK, IntensityEstimate.fromPeakAcceleration(0.1))
        assertEquals(Intensity.MODERATE, IntensityEstimate.fromPeakAcceleration(0.3))
        assertEquals(Intensity.STRONG, IntensityEstimate.fromPeakAcceleration(1.0))
        assertEquals(Intensity.SEVERE, IntensityEstimate.fromPeakAcceleration(3.0)) // about 0.3 g
    }

    @Test
    fun `the two Wald relations meet at intensity V`() {
        // 66 cm/s² is where 2.20 log(PGA) + 1.00 and 3.66 log(PGA) - 1.66 both give about 5.
        assertEquals(5.0, IntensityEstimate.mercalliFromPeakAcceleration(0.66), 0.05)
    }
}
