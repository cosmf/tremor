package io.github.cosmf.tremor.data

import io.github.cosmf.tremor.data.local.FeltReportEntity
import io.github.cosmf.tremor.data.local.QuakeEntity
import io.github.cosmf.tremor.data.local.SyncStatusEntity
import io.github.cosmf.tremor.data.local.TremorDao
import io.github.cosmf.tremor.data.remote.EmscApi
import io.github.cosmf.tremor.data.remote.ReportApi
import io.github.cosmf.tremor.data.remote.recentEvents
import io.github.cosmf.tremor.model.FeltReport
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.SyncStatus
import io.github.cosmf.tremor.model.UploadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Lab 6: the offline-first repository. Room is the single source of truth.
 *
 *  - Every `observe` function is a Room query (Flow): the UI shows what is on the phone, instantly and
 *    with no network, and updates by itself whenever anything is written.
 *  - [refresh] only writes INTO Room. No screen ever sees a network result directly; if the network is
 *    down, the screens keep showing the last stored data plus the reason the refresh failed.
 *  - Felt reports are written to Room first (the outbox) and a refresh never deletes them; the sync
 *    sends them later, so writing a report never needs the network.
 */
class OfflineFirstQuakeRepository(
    private val dao: TremorDao,
    private val emscApi: EmscApi,
    private val reportApi: ReportApi,
    private val clock: () -> Instant = Instant::now,
    private val newClientId: () -> String = { UUID.randomUUID().toString() },
) : QuakeRepository {

    override fun observeQuakes(minMagnitude: Double): Flow<List<Quake>> =
        dao.observeQuakes(minMagnitude).map { rows -> rows.map(QuakeEntity::toDomain) }

    override fun observeQuake(id: String): Flow<Quake?> = dao.observeQuake(id).map { it?.toDomain() }

    override fun observeReports(quakeId: String): Flow<List<FeltReport>> =
        dao.observeReports(quakeId).map { rows -> rows.map(FeltReportEntity::toDomain) }

    override fun observePendingReportCount(): Flow<Int> = dao.observePendingReportCount()

    override fun observeSyncStatus(): Flow<SyncStatus> = dao.observeSyncStatus().map { it.toDomain() }

    override suspend fun refresh(): Int {
        val now = clock()
        val lastSuccess = dao.syncStatus()?.lastSuccessEpochMs
        try {
            val fetched = emscApi.recentEvents(now).mapNotNull { it.toQuakeOrNull()?.toEntity(fetchedAt = now) }
            val known = dao.quakeIds().toSet()
            dao.upsertQuakes(fetched)
            dao.deleteQuakesOlderThan(now.minus(RETENTION).toEpochMilli())
            dao.upsertSyncStatus(
                SyncStatusEntity(lastSuccessEpochMs = now.toEpochMilli(), lastAttemptEpochMs = now.toEpochMilli(), lastError = null),
            )
            return fetched.count { it.id !in known }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            dao.upsertSyncStatus(
                SyncStatusEntity(lastSuccessEpochMs = lastSuccess, lastAttemptEpochMs = now.toEpochMilli(), lastError = e.toUserMessage()),
            )
            throw e
        }
    }

    override suspend fun submitReport(quakeId: String, intensity: Intensity, comment: String) {
        dao.insertReport(
            FeltReportEntity(
                clientId = newClientId(),
                quakeId = quakeId,
                intensity = intensity.name,
                comment = comment,
                createdEpochMs = clock().toEpochMilli(),
                uploadState = UploadState.PENDING.name,
            ),
        )
    }

    /**
     * Lab 7: drain the outbox, oldest first. Each report is marked SENT only after the server accepted
     * it; if an upload fails, the exception stops the loop and that report (and every later one) stays
     * PENDING for the next attempt. Delivery is at-least-once: if the answer is lost after the server
     * stored a report, the retry sends it again, and the client id lets the server drop the duplicate.
     */
    override suspend fun uploadPendingReports(): Int {
        var sent = 0
        for (report in dao.pendingReports()) {
            reportApi.submit(report.toDto())
            dao.markReportSent(report.id, clock().toEpochMilli())
            sent++
        }
        return sent
    }

    companion object {
        /** How long earthquakes stay in the cache: twice the window the catalogue is asked for. */
        val RETENTION: Duration = Duration.ofDays(60)
    }
}
