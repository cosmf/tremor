package io.github.cosmf.tremor

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.cosmf.tremor.model.FeltReport
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.UploadState
import io.github.cosmf.tremor.ui.detail.QuakeDetailScreen
import io.github.cosmf.tremor.ui.detail.QuakeDetailUiState
import io.github.cosmf.tremor.ui.detail.ReportDraft
import io.github.cosmf.tremor.ui.theme.TremorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant

/** UI tests for the stateless detail screen: the "Did you feel it?" form and the report list. */
@RunWith(AndroidJUnit4::class)
class QuakeDetailScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val now = Instant.now()
    private val quake = Quake("q1", 5.3, "mw", "ROMANIA", 45.67, 26.56, 121.0, now.minus(Duration.ofDays(20)))

    private fun render(
        state: QuakeDetailUiState,
        draft: ReportDraft = ReportDraft(),
        onIntensitySelect: (Intensity) -> Unit = {},
        onSubmit: () -> Unit = {},
    ) = rule.setContent {
        TremorTheme {
            QuakeDetailScreen(
                state = state,
                draft = draft,
                onIntensitySelect = onIntensitySelect,
                onCommentChange = {},
                onSubmit = onSubmit,
                onBack = {},
            )
        }
    }

    @Test
    fun the_map_of_the_epicentre_credits_OpenStreetMap() {
        render(QuakeDetailUiState(quake = quake, isLoaded = true))

        rule.onNodeWithContentDescription("Map of the region around the epicentre").assertExists()
        rule.onNodeWithText("© OpenStreetMap contributors").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun a_report_cannot_be_saved_before_an_intensity_is_chosen() {
        render(QuakeDetailUiState(quake = quake, isLoaded = true))

        rule.onNodeWithText("Save report").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun choosing_an_intensity_and_saving_are_sent_up() {
        var chosen: Intensity? = null
        var saved = false
        render(
            QuakeDetailUiState(quake = quake, isLoaded = true),
            draft = ReportDraft(intensity = Intensity.MODERATE),
            onIntensitySelect = { chosen = it },
            onSubmit = { saved = true },
        )

        rule.onNodeWithText("Strong").performScrollTo().performClick()
        assertEquals(Intensity.STRONG, chosen)
        rule.onNodeWithText("Save report").performScrollTo().assertIsEnabled().performClick()
        assertTrue(saved)
    }

    @Test
    fun each_report_says_whether_it_was_sent() {
        val reports = listOf(
            FeltReport(1, "q1", Intensity.WEAK, "", now, UploadState.PENDING),
            FeltReport(
                2, "q1", Intensity.MODERATE, "windows rattled", now.minus(Duration.ofHours(1)), UploadState.SENT,
                sentAt = now.minus(Duration.ofMinutes(59)),
            ),
        )
        render(QuakeDetailUiState(quake = quake, reports = reports, isLoaded = true))

        rule.onNodeWithText("waiting to be sent", substring = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("windows rattled", substring = true).performScrollTo().assertIsDisplayed()
    }
}
