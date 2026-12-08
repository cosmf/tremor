package io.github.cosmf.tremor

import io.github.cosmf.tremor.data.QuakeRepository
import io.github.cosmf.tremor.model.FeltReport
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.SyncStatus
import io.github.cosmf.tremor.model.UploadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.Duration
import java.time.Instant

/** A fixed "now" so tests do not depend on the clock. */
val NOW: Instant = Instant.parse("2026-12-08T10:00:00Z")

/** Builds a quake with sensible defaults (a Vrancea event, 1 hour before [NOW]). */
fun quake(
    id: String,
    magnitude: Double,
    hoursAgo: Long = 1,
    latitude: Double = 45.7,
    longitude: Double = 26.6,
    depthKm: Double = 120.0,
    region: String = "ROMANIA",
) = Quake(id, magnitude, "ml", region, latitude, longitude, depthKm, NOW.minus(Duration.ofHours(hoursAgo)))

/**
 * A fake repository for ViewModel tests: in-memory, controllable, no network, no database. It keeps
 * the same contract as the real one, including recording a failed refresh in the sync status.
 */
class FakeQuakeRepository(initialQuakes: List<Quake> = emptyList()) : QuakeRepository {
    val quakes = MutableStateFlow(initialQuakes)
    val reports = MutableStateFlow<List<FeltReport>>(emptyList())
    val syncStatus = MutableStateFlow(SyncStatus.NEVER)
    var refreshFailure: Exception? = null
    var refreshCalls = 0

    override fun observeQuakes(minMagnitude: Double): Flow<List<Quake>> =
        quakes.map { all -> all.filter { it.magnitude >= minMagnitude }.sortedByDescending { it.time } }

    override fun observeQuake(id: String): Flow<Quake?> = quakes.map { all -> all.firstOrNull { it.id == id } }

    override fun observeReports(quakeId: String): Flow<List<FeltReport>> =
        reports.map { all -> all.filter { it.quakeId == quakeId } }

    override fun observePendingReportCount(): Flow<Int> =
        reports.map { all -> all.count { it.uploadState == UploadState.PENDING } }

    override fun observeSyncStatus(): Flow<SyncStatus> = syncStatus

    override suspend fun refresh(): Int {
        refreshCalls++
        refreshFailure?.let { failure ->
            syncStatus.update { it.copy(lastAttemptAt = NOW, lastError = failure.message) }
            throw failure
        }
        syncStatus.value = SyncStatus(lastSuccessAt = NOW, lastAttemptAt = NOW)
        return 0
    }

    override suspend fun submitReport(quakeId: String, intensity: Intensity, comment: String) {
        reports.update { it + FeltReport(it.size + 1L, quakeId, intensity, comment, NOW, UploadState.PENDING) }
    }

    override suspend fun uploadPendingReports(): Int {
        val pending = reports.value.count { it.uploadState == UploadState.PENDING }
        reports.update { all -> all.map { it.copy(uploadState = UploadState.SENT, sentAt = NOW) } }
        return pending
    }
}

/** Swaps Dispatchers.Main for a test dispatcher, so viewModelScope runs under the test's virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule : TestWatcher() {
    val dispatcher = StandardTestDispatcher()
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}
