package io.github.cosmf.tremor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import java.time.Instant

/** Type-safe routes: the list, and a detail screen that carries the id of the quake it shows. */
@Serializable
object QuakeListRoute

@Serializable
data class QuakeDetailRoute(val quakeId: String)

/**
 * The navigation graph: list -> detail.
 *
 * Prototype shortcut: ALL app data (the quakes and the felt reports) is held right here, in plain
 * `remember` state. It is lost when the Activity is recreated (rotation) and when the process dies.
 * That is deliberate for Lab 3; the reflection records what broke, and Labs 4 to 7 fix it.
 */
@Composable
fun TremorNavHost() {
    val navController = rememberNavController()
    var quakes by remember { mutableStateOf(SampleData.quakes) }
    val reports = remember { mutableStateListOf<FeltReport>() }

    NavHost(navController = navController, startDestination = QuakeListRoute) {
        composable<QuakeListRoute> {
            QuakeListScreen(
                quakes = quakes,
                reportCount = reports.size,
                onQuakeClick = { id -> navController.navigate(QuakeDetailRoute(id)) },
                onStressTest = { quakes = SampleData.quakes + SampleData.manyQuakes() },
            )
        }
        composable<QuakeDetailRoute> { entry ->
            val quakeId = entry.toRoute<QuakeDetailRoute>().quakeId
            QuakeDetailScreen(
                quake = quakes.firstOrNull { it.id == quakeId },
                reports = reports.filter { it.quakeId == quakeId },
                onSubmitReport = { intensity, comment ->
                    reports += FeltReport(quakeId, intensity, comment, Instant.now())
                },
                onBack = { navController.popBackStack() },
            )
        }
    }
}
