package io.github.cosmf.tremor.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.ui.detail.QuakeDetailScreen
import io.github.cosmf.tremor.ui.detail.QuakeDetailViewModel
import io.github.cosmf.tremor.ui.list.QuakeListScreen
import io.github.cosmf.tremor.ui.list.QuakeListViewModel
import io.github.cosmf.tremor.ui.meter.ShakeMeterScreen
import io.github.cosmf.tremor.ui.meter.ShakeMeterViewModel
import io.github.cosmf.tremor.ui.permission.NotificationPermissionBanner
import kotlinx.serialization.Serializable

/** Type-safe routes: the list, and a detail screen that carries the id of the quake it shows. */
@Serializable
object QuakeListRoute

@Serializable
data class QuakeDetailRoute(val quakeId: String)

/** The shake meter; opened from a quake's report form it carries that quake's id, from the list none. */
@Serializable
data class ShakeMeterRoute(val quakeId: String? = null)

/** The shake meter's result for the report form, passed back through the detail entry's SavedStateHandle. */
private const val MEASURED_INTENSITY = "measuredIntensity"

/**
 * The navigation graph: list -> detail -> shake meter, and list -> shake meter.
 *
 * Each destination gets its own ViewModel from Hilt, scoped to its back-stack entry and built with that
 * entry's SavedStateHandle, which also carries the route's arguments (the detail screen's quakeId).
 * Navigation saves the back stack, and each entry's saved state, in the Activity's saved instance state,
 * so after process death the user lands back on the same screen, with the same filter and the same
 * half-written report. The screens are stateless; state flows down, events go up.
 */
@Composable
fun TremorNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = QuakeListRoute) {
        composable<QuakeListRoute> {
            val viewModel: QuakeListViewModel = hiltViewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            QuakeListScreen(
                state = state,
                onMinMagnitudeChange = viewModel::setMinMagnitude,
                onRefresh = viewModel::refresh,
                onQuakeClick = { id -> navController.navigate(QuakeDetailRoute(id)) },
                onOpenShakeMeter = { navController.navigate(ShakeMeterRoute()) },
                banner = { NotificationPermissionBanner() },
            )
        }
        composable<QuakeDetailRoute> { entry ->
            val quakeId = entry.toRoute<QuakeDetailRoute>().quakeId
            val viewModel: QuakeDetailViewModel = hiltViewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            // A result from the shake meter: pre-select the measured intensity in the draft, once.
            val measured by entry.savedStateHandle.getStateFlow<String?>(MEASURED_INTENSITY, null)
                .collectAsStateWithLifecycle()
            LaunchedEffect(measured) {
                val name = measured ?: return@LaunchedEffect
                Intensity.entries.firstOrNull { it.name == name }?.let(viewModel::selectIntensity)
                entry.savedStateHandle.remove<String>(MEASURED_INTENSITY)
            }
            QuakeDetailScreen(
                state = state,
                draft = viewModel.draft,
                onIntensitySelect = viewModel::selectIntensity,
                onCommentChange = viewModel::updateComment,
                onSubmit = viewModel::submit,
                onBack = { navController.popBackStack() },
                onMeasure = { navController.navigate(ShakeMeterRoute(quakeId)) },
            )
        }
        composable<ShakeMeterRoute> { entry ->
            val forReport = entry.toRoute<ShakeMeterRoute>().quakeId != null
            val viewModel: ShakeMeterViewModel = hiltViewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            ShakeMeterScreen(
                state = state,
                canUseForReport = forReport,
                onUseForReport = { intensity ->
                    navController.previousBackStackEntry?.savedStateHandle?.set(MEASURED_INTENSITY, intensity.name)
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() },
            )
        }
    }
}
