package io.github.cosmf.tremor

import androidx.lifecycle.SavedStateHandle
import io.github.cosmf.tremor.ui.list.QuakeListViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class QuakeListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** uiState is shared WhileSubscribed, like on screen: a test must subscribe to start it. */
    private fun TestScope.subscribe(viewModel: QuakeListViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
    }

    @Test
    fun `shows the stored quakes newest first and refreshes once on start`() = runTest {
        val repository = FakeQuakeRepository(listOf(quake("old", 3.0, hoursAgo = 5), quake("new", 2.5, hoursAgo = 1)))
        val viewModel = QuakeListViewModel(repository, SavedStateHandle())
        subscribe(viewModel)
        advanceUntilIdle()

        assertEquals(listOf("new", "old"), viewModel.uiState.value.quakes.map { it.id })
        assertEquals(1, repository.refreshCalls)
        assertFalse(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun `a failed refresh keeps the stored quakes on screen and shows why`() = runTest {
        val repository = FakeQuakeRepository(listOf(quake("cached", 3.1)))
            .apply { refreshFailure = IOException("No connection") }
        val viewModel = QuakeListViewModel(repository, SavedStateHandle())
        subscribe(viewModel)
        advanceUntilIdle()

        assertEquals(listOf("cached"), viewModel.uiState.value.quakes.map { it.id })
        assertEquals("No connection", viewModel.uiState.value.syncStatus.lastError)
        assertFalse(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun `the magnitude filter is kept in the SavedStateHandle so it survives process death`() = runTest {
        val repository = FakeQuakeRepository(listOf(quake("small", 2.2), quake("big", 4.3)))
        val handle = SavedStateHandle()
        val viewModel = QuakeListViewModel(repository, handle)
        subscribe(viewModel)
        viewModel.setMinMagnitude(4.0)
        advanceUntilIdle()
        assertEquals(listOf("big"), viewModel.uiState.value.quakes.map { it.id })

        // After process death Android rebuilds the ViewModel from the saved values in the handle.
        val saved = handle.get<Double>(QuakeListViewModel.KEY_MIN_MAGNITUDE)
        val restored = QuakeListViewModel(repository, SavedStateHandle(mapOf(QuakeListViewModel.KEY_MIN_MAGNITUDE to saved)))
        subscribe(restored)
        advanceUntilIdle()
        assertEquals(4.0, restored.uiState.value.minMagnitude, 0.0)
        assertEquals(listOf("big"), restored.uiState.value.quakes.map { it.id })
    }
}
