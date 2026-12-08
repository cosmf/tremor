package io.github.cosmf.tremor.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * The queries Room turns into SQLite calls (generated at build time by KSP and checked against the
 * schema, so a typo in a column name fails the build, not the app).
 *
 * Reads return [Flow]: Room re-runs the query and emits again whenever a table it reads changes, which
 * is how the UI updates itself after a refresh or a new report. Writes are `suspend`: disk I/O never
 * runs on the main thread.
 */
@Dao
interface TremorDao {

    // --- The cached catalogue ---

    @Query("SELECT * FROM quakes WHERE magnitude >= :minMagnitude ORDER BY timeEpochMs DESC")
    fun observeQuakes(minMagnitude: Double): Flow<List<QuakeEntity>>

    @Query("SELECT * FROM quakes WHERE id = :id")
    fun observeQuake(id: String): Flow<QuakeEntity?>

    @Query("SELECT id FROM quakes")
    suspend fun quakeIds(): List<String>

    /** Insert new events, replace revised ones (same id). */
    @Upsert
    suspend fun upsertQuakes(quakes: List<QuakeEntity>)

    @Query("DELETE FROM quakes WHERE timeEpochMs < :cutoffEpochMs")
    suspend fun deleteQuakesOlderThan(cutoffEpochMs: Long): Int

    // --- The outbox of felt reports ---

    @Query("SELECT * FROM felt_reports WHERE quakeId = :quakeId ORDER BY createdEpochMs DESC")
    fun observeReports(quakeId: String): Flow<List<FeltReportEntity>>

    @Query("SELECT COUNT(*) FROM felt_reports WHERE uploadState = 'PENDING'")
    fun observePendingReportCount(): Flow<Int>

    /** Oldest first, so reports reach the server in the order they were written. */
    @Query("SELECT * FROM felt_reports WHERE uploadState = 'PENDING' ORDER BY createdEpochMs")
    suspend fun pendingReports(): List<FeltReportEntity>

    @Insert
    suspend fun insertReport(report: FeltReportEntity): Long

    @Query("UPDATE felt_reports SET uploadState = 'SENT', sentEpochMs = :sentEpochMs WHERE id = :id")
    suspend fun markReportSent(id: Long, sentEpochMs: Long)

    // --- Sync status (one row) ---

    @Query("SELECT * FROM sync_status WHERE id = 0")
    fun observeSyncStatus(): Flow<SyncStatusEntity?>

    @Query("SELECT * FROM sync_status WHERE id = 0")
    suspend fun syncStatus(): SyncStatusEntity?

    @Upsert
    suspend fun upsertSyncStatus(status: SyncStatusEntity)
}
