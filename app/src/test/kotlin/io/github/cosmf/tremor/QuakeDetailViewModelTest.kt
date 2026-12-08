package io.github.cosmf.tremor

import androidx.lifecycle.SavedStateHandle
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.UploadState
import io.github.cosmf.tremor.ui.detail.QuakeDetailViewModel
import io.github.cosmf.tremor.ui.detail.ReportDraft
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuakeDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeQuakeRepository(listOf(quake("q1", 4.1)))
    private val scheduler = FakeSyncScheduler()

    /** What navigation gives the ViewModel: the route's quakeId, plus any restored draft. */
    private fun detailHandle(values: Map<String, Any?> = emptyMap()) =
        SavedStateHandle(values + (QuakeDetailViewModel.KEY_QUAKE_ID to "q1"))

    @Test
    fun `shows the stored quake and its reports`() = runTest {
        val viewModel = QuakeDetailViewModel(detailHandle(), repository, scheduler)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        repository.submitReport("q1", Intensity.WEAK, "")
        advanceUntilIdle()

        assertEquals("q1", viewModel.uiState.value.quake?.id)
        assertEquals(1, viewModel.uiState.value.reports.size)
    }

    @Test
    fun `a half-written report is restored from the SavedStateHandle after process death`() {
        val handle = detailHandle()
        val viewModel = QuakeDetailViewModel(handle, repository, scheduler)
        viewModel.selectIntensity(Intensity.MODERATE)
        viewModel.updateComment("windows rattled")

        val savedValues = handle.keys().associateWith { handle.get<Any?>(it) }
        val restored = QuakeDetailViewModel(detailHandle(savedValues), repository, scheduler)
        assertEquals(ReportDraft(Intensity.MODERATE, "windows rattled"), restored.draft)
    }

    @Test
    fun `submit stores a pending report, clears the draft and asks for an upload`() = runTest {
        val viewModel = QuakeDetailViewModel(detailHandle(), repository, scheduler)
        viewModel.selectIntensity(Intensity.STRONG)
        viewModel.updateComment("  books fell  ")
        viewModel.submit()
        advanceUntilIdle()

        val report = repository.reports.value.single()
        assertEquals(Intensity.STRONG, report.intensity)
        assertEquals("books fell", report.comment)
        assertEquals(UploadState.PENDING, report.uploadState)
        assertEquals(ReportDraft(), viewModel.draft)
        assertEquals(1, scheduler.uploadRequests)
    }

    @Test
    fun `submit without an intensity does nothing`() = runTest {
        val viewModel = QuakeDetailViewModel(detailHandle(), repository, scheduler)
        viewModel.updateComment("no intensity chosen")
        viewModel.submit()
        advanceUntilIdle()
        assertTrue(repository.reports.value.isEmpty())
        assertEquals(0, scheduler.uploadRequests)
    }
}
