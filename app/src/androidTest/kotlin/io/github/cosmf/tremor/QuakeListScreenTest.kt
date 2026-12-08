package io.github.cosmf.tremor

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.SyncStatus
import io.github.cosmf.tremor.ui.list.QuakeListScreen
import io.github.cosmf.tremor.ui.list.QuakeListUiState
import io.github.cosmf.tremor.ui.theme.TremorTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant

/**
 * UI tests, the top of the testing pyramid (Lab 9). They render the real, stateless list screen with a
 * given state and check what the user sees and which events a tap sends up. Because the screen is
 * stateless (Lab 4), no ViewModel, Hilt, database or network is involved.
 * Run: ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class QuakeListScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val now = Instant.now()
    private val vrancea = Quake("q1", 4.2, "mw", "ROMANIA", 45.7, 26.6, 120.0, now.minus(Duration.ofHours(2)))
    private val hungary = Quake("q2", 2.6, "ml", "HUNGARY", 47.0, 21.0, 8.0, now.minus(Duration.ofDays(3)))

    private fun render(
        state: QuakeListUiState,
        onMinMagnitudeChange: (Double) -> Unit = {},
        onQuakeClick: (String) -> Unit = {},
    ) = rule.setContent {
        TremorTheme {
            QuakeListScreen(
                state = state,
                onMinMagnitudeChange = onMinMagnitudeChange,
                onRefresh = {},
                onQuakeClick = onQuakeClick,
            )
        }
    }

    @Test
    fun the_saved_quakes_are_listed_and_a_tap_opens_one() {
        var opened: String? = null
        render(QuakeListUiState(quakes = listOf(vrancea, hungary), isLoaded = true), onQuakeClick = { opened = it })

        rule.onNodeWithText("Vrancea, Romania").assertIsDisplayed()
        rule.onNodeWithText("Hungary").assertIsDisplayed()
        rule.onNodeWithText("Vrancea, Romania").performClick()
        assertEquals("q1", opened)
    }

    @Test
    fun a_failed_refresh_is_explained_and_the_saved_list_stays() {
        val status = SyncStatus(lastSuccessAt = now.minus(Duration.ofHours(1)), lastAttemptAt = now, lastError = "No connection")
        render(QuakeListUiState(quakes = listOf(vrancea), syncStatus = status, isLoaded = true))

        rule.onNodeWithText("Last refresh failed: No connection. Showing what is saved on this phone.").assertIsDisplayed()
        rule.onNodeWithText("Vrancea, Romania").assertIsDisplayed()
    }

    @Test
    fun the_first_start_offline_explains_the_empty_list() {
        val status = SyncStatus(lastAttemptAt = now, lastError = "No connection")
        render(QuakeListUiState(quakes = emptyList(), syncStatus = status, isLoaded = true))

        rule.onNodeWithText("Nothing is saved on this phone yet", substring = true).assertIsDisplayed()
    }

    @Test
    fun a_filter_chip_sends_its_minimum_magnitude_up() {
        var chosen: Double? = null
        render(QuakeListUiState(quakes = listOf(vrancea), isLoaded = true), onMinMagnitudeChange = { chosen = it })

        rule.onNodeWithText("M3+").performClick()
        assertEquals(3.0, chosen)
    }

    @Test
    fun reports_waiting_to_be_sent_are_counted() {
        render(QuakeListUiState(quakes = listOf(vrancea), pendingReports = 2, isLoaded = true))

        rule.onNodeWithText("2 felt report(s) waiting to be sent").assertIsDisplayed()
    }
}
