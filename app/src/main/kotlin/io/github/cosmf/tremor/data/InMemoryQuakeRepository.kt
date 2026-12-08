package io.github.cosmf.tremor.data

import io.github.cosmf.tremor.data.remote.EmscApi
import io.github.cosmf.tremor.data.remote.recentEvents
import io.github.cosmf.tremor.model.FeltReport
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.SyncStatus
import io.github.cosmf.tremor.model.UploadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong

/**
 * Lab 5: the earthquakes now come from the EMSC catalogue over the network, but they are still kept
 * only in memory. The UI already observes a store rather than the network call, so Lab 6 can swap the
 * memory for Room without touching a ViewModel. Until then everything is lost when the process dies.
 */
class InMemoryQuakeRepository(
    private val api: EmscApi,
    private val clock: () -> Instant = Instant::now,
) : QuakeRepository {

    private val quakes = MutableStateFlow<Map<String, Quake>>(emptyMap())
    private val reports = MutableStateFlow<List<FeltReport>>(emptyList())
    private val syncStatus = MutableStateFlow(SyncStatus.NEVER)
    private val nextReportId = AtomicLong(1)

    override fun observeQuakes(minMagnitude: Double): Flow<List<Quake>> =
        quakes.map { all -> all.values.filter { it.magnitude >= minMagnitude }.sortedByDescending { it.time } }

    override fun observeQuake(id: String): Flow<Quake?> = quakes.map { all -> all[id] }

    override fun observeReports(quakeId: String): Flow<List<FeltReport>> =
        reports.map { all -> all.filter { it.quakeId == quakeId }.sortedByDescending { it.createdAt } }

    override fun observePendingReportCount(): Flow<Int> =
        reports.map { all -> all.count { it.uploadState == UploadState.PENDING } }

    override fun observeSyncStatus(): Flow<SyncStatus> = syncStatus

    override suspend fun refresh(): Int {
        val now = clock()
        try {
            val fetched = api.recentEvents(now).mapNotNull { it.toQuakeOrNull() }
            val newCount = fetched.count { it.id !in quakes.value }
            // Keyed by the catalogue's event id: a revised event replaces the old version.
            quakes.update { current -> current + fetched.associateBy { it.id } }
            syncStatus.value = SyncStatus(lastSuccessAt = now, lastAttemptAt = now)
            return newCount
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            syncStatus.update { it.copy(lastAttemptAt = now, lastError = e.toUserMessage()) }
            throw e
        }
    }

    override suspend fun submitReport(quakeId: String, intensity: Intensity, comment: String) {
        val report = FeltReport(
            id = nextReportId.getAndIncrement(),
            quakeId = quakeId,
            intensity = intensity,
            comment = comment,
            createdAt = clock(),
            uploadState = UploadState.PENDING,
        )
        reports.update { it + report }
    }

    /** Nowhere to send reports yet: Lab 7 adds the upload. */
    override suspend fun uploadPendingReports(): Int = 0
}
