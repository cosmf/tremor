package io.github.cosmf.tremor.data

import io.github.cosmf.tremor.model.FeltReport
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.SyncStatus
import kotlinx.coroutines.flow.Flow

/**
 * The single entry point to Tremor's data. ViewModels depend on this interface, never on the network,
 * the database or the background scheduler, so they can be tested with a fake.
 *
 * The contract is offline-first: every `observe` function reads the local store and emits again when
 * it changes. The network only writes INTO that store (a refresh, an upload); nothing here hands
 * network results straight to the UI.
 */
interface QuakeRepository {
    /** Stored earthquakes with magnitude >= [minMagnitude], newest first. */
    fun observeQuakes(minMagnitude: Double): Flow<List<Quake>>

    /** One stored earthquake, or null if it is not (or no longer) stored. */
    fun observeQuake(id: String): Flow<Quake?>

    /** The user's felt reports for one earthquake, newest first. */
    fun observeReports(quakeId: String): Flow<List<FeltReport>>

    /** How many felt reports are still waiting to be sent. */
    fun observePendingReportCount(): Flow<Int>

    /** When the store was last refreshed from the catalogue, and whether the last attempt failed. */
    fun observeSyncStatus(): Flow<SyncStatus>

    /**
     * Fetch recent earthquakes from the catalogue and write them into the store. Returns how many were
     * new. Records the outcome in the sync status, and rethrows a failure to the caller.
     */
    suspend fun refresh(): Int

    /** Save a felt report on the device (the outbox). Sending it is the sync's job, not the UI's. */
    suspend fun submitReport(quakeId: String, intensity: Intensity, comment: String)

    /** Send every pending report, oldest first. Returns how many were sent; stops at the first failure. */
    suspend fun uploadPendingReports(): Int
}
