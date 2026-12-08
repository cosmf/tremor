package io.github.cosmf.tremor.model

import java.time.Instant
import java.util.Locale

/**
 * An earthquake from the catalogue: the domain model that ViewModels and screens use. It is kept
 * separate from the network model (the catalogue's JSON) and the database model (the Room entity);
 * the repository maps between them at the boundaries.
 */
data class Quake(
    val id: String,
    val magnitude: Double,
    val magnitudeType: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val depthKm: Double,
    val time: Instant,
    val updatedAt: Instant? = null,
) {
    /**
     * Intermediate-depth events under the Vrancea bend: the source that is felt in Bucharest. The
     * catalogue only says "ROMANIA", so the app recognises them from the hypocentre.
     */
    val isVrancea: Boolean
        get() = latitude in 45.2..46.2 && longitude in 25.9..27.3 && depthKm >= 60.0

    /** "Vrancea, Romania" for Vrancea events, otherwise the catalogue's region in title case. */
    val displayName: String
        get() = if (isVrancea) "Vrancea, Romania" else region.toTitleCase()
}

private fun String.toTitleCase(): String =
    lowercase(Locale.ROOT).split(' ').joinToString(" ") { word ->
        word.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }

/** How strongly the user felt a quake: a simplified, five-step version of the Mercalli intensity scale. */
enum class Intensity(val label: String, val description: String) {
    NOT_FELT("Not felt", "I did not notice anything"),
    WEAK("Weak", "Felt by a few people at rest; hanging objects swing"),
    MODERATE("Moderate", "Felt by most people indoors; dishes and windows rattle"),
    STRONG("Strong", "Hard to stand; objects fall off shelves"),
    SEVERE("Severe", "Damage to buildings"),
}

/** Where a felt report is in the outbox: written on the phone first, sent when there is a network. */
enum class UploadState { PENDING, SENT }

/** A "Did you feel it?" report written by the user. */
data class FeltReport(
    val id: Long,
    val quakeId: String,
    val intensity: Intensity,
    val comment: String,
    val createdAt: Instant,
    val uploadState: UploadState,
    val sentAt: Instant? = null,
)

/** What the app knows about its last refresh from the catalogue, so the UI can say how old the data is. */
data class SyncStatus(
    val lastSuccessAt: Instant? = null,
    val lastAttemptAt: Instant? = null,
    val lastError: String? = null,
) {
    /** True when the most recent refresh failed: what is on screen is older than it could be. */
    val lastAttemptFailed: Boolean get() = lastError != null

    companion object {
        val NEVER = SyncStatus()
    }
}
