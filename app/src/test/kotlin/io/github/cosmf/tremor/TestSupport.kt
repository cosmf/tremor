package io.github.cosmf.tremor

import io.github.cosmf.tremor.data.QuakeRepository
import io.github.cosmf.tremor.data.local.FeltReportEntity
import io.github.cosmf.tremor.data.local.QuakeEntity
import io.github.cosmf.tremor.data.local.SyncStatusEntity
import io.github.cosmf.tremor.data.local.TremorDao
import io.github.cosmf.tremor.data.remote.EmscApi
import io.github.cosmf.tremor.data.remote.EmscEventsDto
import io.github.cosmf.tremor.data.remote.EmscFeatureDto
import io.github.cosmf.tremor.data.remote.EmscPropertiesDto
import io.github.cosmf.tremor.data.remote.FeltReportDto
import io.github.cosmf.tremor.data.remote.ReportApi
import io.github.cosmf.tremor.data.remote.ReportReceiptDto
import io.github.cosmf.tremor.sync.SyncScheduler
import java.io.IOException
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
import retrofit2.Response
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

/** A fake catalogue: returns [features], or throws [failure], or answers 204 No Content. */
class FakeEmscApi(var features: List<EmscFeatureDto> = emptyList()) : EmscApi {
    var failure: Exception? = null
    var noContent = false
    var calls = 0

    override suspend fun events(
        start: String,
        minLatitude: Double,
        maxLatitude: Double,
        minLongitude: Double,
        maxLongitude: Double,
        minMagnitude: Double,
        limit: Int,
    ): Response<EmscEventsDto> {
        calls++
        failure?.let { throw it }
        return if (noContent) Response.success<EmscEventsDto>(204, null) else Response.success(EmscEventsDto(features))
    }
}

/** Builds a catalogue record as the network delivers it. */
fun feature(
    id: String,
    magnitude: Double?,
    time: Instant = NOW.minus(Duration.ofHours(1)),
    depthKm: Double = 120.0,
) = EmscFeatureDto(
    id = id,
    properties = EmscPropertiesDto(
        time = time.toString(), region = "ROMANIA", lat = 45.7, lon = 26.6,
        depth = depthKm, mag = magnitude, magnitudeType = "ml",
    ),
)

/**
 * An in-memory fake of the DAO, so the repository can be tested on the JVM. It behaves like Room:
 * writes update the backing state and the observe-flows emit again. The real SQL is checked by the
 * instrumented TremorDaoTest.
 */
class FakeTremorDao : TremorDao {
    val quakes = MutableStateFlow<Map<String, QuakeEntity>>(emptyMap())
    val reports = MutableStateFlow<List<FeltReportEntity>>(emptyList())
    val sync = MutableStateFlow<SyncStatusEntity?>(null)
    private var nextReportId = 1L

    override fun observeQuakes(minMagnitude: Double): Flow<List<QuakeEntity>> =
        quakes.map { all -> all.values.filter { it.magnitude >= minMagnitude }.sortedByDescending { it.timeEpochMs } }

    override fun observeQuake(id: String): Flow<QuakeEntity?> = quakes.map { it[id] }

    override suspend fun quakeIds(): List<String> = quakes.value.keys.toList()

    override suspend fun upsertQuakes(quakes: List<QuakeEntity>) {
        this.quakes.update { current -> current + quakes.associateBy { it.id } }
    }

    override suspend fun deleteQuakesOlderThan(cutoffEpochMs: Long): Int {
        val before = quakes.value.size
        quakes.update { all -> all.filterValues { it.timeEpochMs >= cutoffEpochMs } }
        return before - quakes.value.size
    }

    override fun observeReports(quakeId: String): Flow<List<FeltReportEntity>> =
        reports.map { all -> all.filter { it.quakeId == quakeId }.sortedByDescending { it.createdEpochMs } }

    override fun observePendingReportCount(): Flow<Int> =
        reports.map { all -> all.count { it.uploadState == UploadState.PENDING.name } }

    override suspend fun pendingReports(): List<FeltReportEntity> =
        reports.value.filter { it.uploadState == UploadState.PENDING.name }.sortedBy { it.createdEpochMs }

    override suspend fun insertReport(report: FeltReportEntity): Long {
        val id = nextReportId++
        reports.update { it + report.copy(id = id) }
        return id
    }

    override suspend fun markReportSent(id: Long, sentEpochMs: Long) {
        reports.update { all ->
            all.map { if (it.id == id) it.copy(uploadState = UploadState.SENT.name, sentEpochMs = sentEpochMs) else it }
        }
    }

    override fun observeSyncStatus(): Flow<SyncStatusEntity?> = sync

    override suspend fun syncStatus(): SyncStatusEntity? = sync.value

    override suspend fun upsertSyncStatus(status: SyncStatusEntity) {
        sync.value = status
    }
}

/** A fake report collector: records what was sent; fails every upload after [acceptBeforeFailing]. */
class FakeReportApi(var acceptBeforeFailing: Int = Int.MAX_VALUE) : ReportApi {
    val received = mutableListOf<FeltReportDto>()

    override suspend fun submit(report: FeltReportDto): ReportReceiptDto {
        if (received.size >= acceptBeforeFailing) throw IOException("connection lost")
        received += report
        return ReportReceiptDto(id = received.size)
    }
}

/** Counts what the ViewModels asked the background scheduler to do. */
class FakeSyncScheduler : SyncScheduler {
    var periodicSyncs = 0
    var uploadRequests = 0
    override fun schedulePeriodicSync() { periodicSyncs++ }
    override fun requestReportUpload() { uploadRequests++ }
}
