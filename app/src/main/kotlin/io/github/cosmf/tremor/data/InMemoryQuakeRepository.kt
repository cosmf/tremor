package io.github.cosmf.tremor.data

import io.github.cosmf.tremor.model.FeltReport
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.SyncStatus
import io.github.cosmf.tremor.model.UploadState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong

/**
 * Lab 4 stand-in for the data layer: the real contract, backed by sample data held in memory, so the
 * ViewModels and screens can be built against it now. Lab 5 feeds it from the EMSC catalogue instead;
 * Lab 6 replaces the memory with Room.
 */
class InMemoryQuakeRepository(
    initialQuakes: List<Quake> = SampleQuakes.recent(),
    private val clock: () -> Instant = Instant::now,
) : QuakeRepository {

    private val quakes = MutableStateFlow(initialQuakes)
    private val reports = MutableStateFlow<List<FeltReport>>(emptyList())
    private val nextReportId = AtomicLong(1)

    override fun observeQuakes(minMagnitude: Double): Flow<List<Quake>> =
        quakes.map { all -> all.filter { it.magnitude >= minMagnitude }.sortedByDescending { it.time } }

    override fun observeQuake(id: String): Flow<Quake?> =
        quakes.map { all -> all.firstOrNull { it.id == id } }

    override fun observeReports(quakeId: String): Flow<List<FeltReport>> =
        reports.map { all -> all.filter { it.quakeId == quakeId }.sortedByDescending { it.createdAt } }

    override fun observePendingReportCount(): Flow<Int> =
        reports.map { all -> all.count { it.uploadState == UploadState.PENDING } }

    override fun observeSyncStatus(): Flow<SyncStatus> = flowOf(SyncStatus.NEVER)

    /** Nothing to fetch yet: Lab 5 adds the catalogue. */
    override suspend fun refresh(): Int = 0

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
