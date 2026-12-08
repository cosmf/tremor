package io.github.cosmf.tremor.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * The DATABASE models: how Tremor stores its data on the phone. Times are stored as UTC epoch
 * milliseconds and enums as their names, so the schema does not depend on the phone's time zone or
 * on the order of enum constants.
 */

/** The cached catalogue: one row per earthquake, keyed by the catalogue's own event id. */
@Entity(tableName = "quakes", indices = [Index("timeEpochMs"), Index("magnitude")])
data class QuakeEntity(
    @PrimaryKey val id: String,
    val magnitude: Double,
    val magnitudeType: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val depthKm: Double,
    val timeEpochMs: Long,
    val updatedEpochMs: Long?,
    /** When this phone last downloaded the row (not when the quake happened). */
    val fetchedEpochMs: Long,
)

/**
 * The outbox of felt reports. No foreign key to `quakes` on purpose: the quake cache is pruned, but a
 * report the user wrote must never be deleted with it.
 */
@Entity(
    tableName = "felt_reports",
    indices = [Index("quakeId"), Index("uploadState"), Index(value = ["clientId"], unique = true)],
)
data class FeltReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Generated on the phone: lets the server recognise a duplicate when an upload is retried. */
    val clientId: String,
    val quakeId: String,
    /** An [io.github.cosmf.tremor.model.Intensity] name. */
    val intensity: String,
    val comment: String,
    val createdEpochMs: Long,
    /** An [io.github.cosmf.tremor.model.UploadState] name: PENDING until the upload succeeds. */
    val uploadState: String,
    val sentEpochMs: Long? = null,
)

/** A single row: when the cache was last refreshed, and why the last attempt failed (if it did). */
@Entity(tableName = "sync_status")
data class SyncStatusEntity(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
    val lastSuccessEpochMs: Long?,
    val lastAttemptEpochMs: Long?,
    val lastError: String?,
) {
    companion object {
        const val SINGLE_ROW_ID = 0
    }
}
