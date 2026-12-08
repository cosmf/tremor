package io.github.cosmf.tremor.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.cosmf.tremor.AppContainer
import io.github.cosmf.tremor.ui.detail.QuakeDetailScreen
import io.github.cosmf.tremor.ui.detail.QuakeDetailViewModel
import io.github.cosmf.tremor.ui.list.QuakeListScreen
import io.github.cosmf.tremor.ui.list.QuakeListViewModel
import io.github.cosmf.tremor.ui.permission.NotificationPermissionBanner
import kotlinx.serialization.Serializable

/** Type-safe routes: the list, and a detail screen that carries the id of the quake it shows. */
@Serializable
object QuakeListRoute

@Serializable
data class QuakeDetailRoute(val quakeId: String)

/**
 * The navigation graph: list -> detail.
 *
 * Each destination gets its own ViewModel, scoped to its back-stack entry and built with that entry's
 * SavedStateHandle. Navigation saves the back stack (and each entry's saved state) in the Activity's
 * saved instance state, so after process death the user lands back on the same screen, with the same
 * filter and the same half-written report. The screens are stateless; state flows down, events go up.
 * Lab 8 replaces the hand-written `viewModel { }` factories with Hilt.
 */
@Composable
fun TremorNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = QuakeListRoute) {
        composable<QuakeListRoute> {
            val viewModel: QuakeListViewModel = viewModel {
                QuakeListViewModel(AppContainer.repository, createSavedStateHandle())
            }
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            QuakeListScreen(
                state = state,
                onMinMagnitudeChange = viewModel::setMinMagnitude,
                onRefresh = viewModel::refresh,
                onQuakeClick = { id -> navController.navigate(QuakeDetailRoute(id)) },
                banner = { NotificationPermissionBanner() },
            )
        }
        composable<QuakeDetailRoute> { entry ->
            val quakeId = entry.toRoute<QuakeDetailRoute>().quakeId
            val viewModel: QuakeDetailViewModel = viewModel {
                QuakeDetailViewModel(
                    quakeId = quakeId,
                    savedStateHandle = createSavedStateHandle(),
                    repository = AppContainer.repository,
                    syncScheduler = AppContainer.syncScheduler,
                )
            }
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            QuakeDetailScreen(
                state = state,
                draft = viewModel.draft,
                onIntensitySelect = viewModel::selectIntensity,
                onCommentChange = viewModel::updateComment,
                onSubmit = viewModel::submit,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
