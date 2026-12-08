package io.github.cosmf.tremor

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.sensing.ShakeEvent
import io.github.cosmf.tremor.ui.meter.ShakeMeterScreen
import io.github.cosmf.tremor.ui.meter.ShakeMeterUiState
import io.github.cosmf.tremor.ui.theme.TremorTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UI tests for the stateless shake meter screen. */
@RunWith(AndroidJUnit4::class)
class ShakeMeterScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun render(state: ShakeMeterUiState, canUseForReport: Boolean = false, onUse: (Intensity) -> Unit = {}) =
        rule.setContent {
            TremorTheme {
                ShakeMeterScreen(state = state, canUseForReport = canUseForReport, onUseForReport = onUse, onBack = {})
            }
        }

    @Test
    fun a_detected_shake_can_fill_the_report() {
        var used: Intensity? = null
        val shake = ShakeEvent(startNanos = 0, endNanos = 5_000_000_000, peakAcceleration = 0.5)
        render(ShakeMeterUiState(lastEvent = shake), canUseForReport = true, onUse = { used = it })

        rule.onNodeWithText("Last shake: Moderate").assertIsDisplayed()
        rule.onNodeWithText("Use Moderate for my report").performScrollTo().performClick()
        assertEquals(Intensity.MODERATE, used)
    }

    @Test
    fun opened_from_the_list_it_only_measures() {
        render(ShakeMeterUiState(lastEvent = ShakeEvent(0, 5_000_000_000, 0.5)), canUseForReport = false)

        rule.onNodeWithText("Last shake: Moderate").assertIsDisplayed()
        rule.onNodeWithText("Use Moderate for my report").assertDoesNotExist()
    }

    @Test
    fun a_phone_without_an_accelerometer_is_told_so() {
        render(ShakeMeterUiState(sensorAvailable = false))

        rule.onNodeWithText("This phone has no accelerometer", substring = true).assertIsDisplayed()
    }
}
