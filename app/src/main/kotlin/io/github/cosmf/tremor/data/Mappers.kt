package io.github.cosmf.tremor.data

import io.github.cosmf.tremor.data.local.FeltReportEntity
import io.github.cosmf.tremor.data.local.QuakeEntity
import io.github.cosmf.tremor.data.local.SyncStatusEntity
import io.github.cosmf.tremor.data.remote.EmscFeatureDto
import io.github.cosmf.tremor.data.remote.FeltReportDto
import io.github.cosmf.tremor.model.FeltReport
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.Quake
import io.github.cosmf.tremor.model.SyncStatus
import io.github.cosmf.tremor.model.UploadState
import java.time.Instant
import kotlin.math.abs

// --- Network -> domain ---

/**
 * Network -> domain. Returns null for an event Tremor cannot use (no magnitude, or a time it cannot
 * parse), so one odd record never fails a whole refresh.
 */
fun EmscFeatureDto.toQuakeOrNull(): Quake? {
    val magnitude = properties.mag ?: return null
    val time = parseInstant(properties.time) ?: return null
    return Quake(
        id = id,
        magnitude = magnitude,
        magnitudeType = properties.magnitudeType.orEmpty(),
        region = properties.region ?: "UNKNOWN REGION",
        latitude = properties.lat,
        longitude = properties.lon,
        depthKm = abs(properties.depth ?: 0.0),
        time = time,
        updatedAt = properties.lastUpdate?.let(::parseInstant),
    )
}

private fun parseInstant(text: String): Instant? = runCatching { Instant.parse(text) }.getOrNull()

// --- Domain <-> database ---

fun Quake.toEntity(fetchedAt: Instant): QuakeEntity = QuakeEntity(
    id = id,
    magnitude = magnitude,
    magnitudeType = magnitudeType,
    region = region,
    latitude = latitude,
    longitude = longitude,
    depthKm = depthKm,
    timeEpochMs = time.toEpochMilli(),
    updatedEpochMs = updatedAt?.toEpochMilli(),
    fetchedEpochMs = fetchedAt.toEpochMilli(),
)

fun QuakeEntity.toDomain(): Quake = Quake(
    id = id,
    magnitude = magnitude,
    magnitudeType = magnitudeType,
    region = region,
    latitude = latitude,
    longitude = longitude,
    depthKm = depthKm,
    time = Instant.ofEpochMilli(timeEpochMs),
    updatedAt = updatedEpochMs?.let(Instant::ofEpochMilli),
)

fun FeltReportEntity.toDomain(): FeltReport = FeltReport(
    id = id,
    quakeId = quakeId,
    intensity = Intensity.entries.firstOrNull { it.name == intensity } ?: Intensity.NOT_FELT,
    comment = comment,
    createdAt = Instant.ofEpochMilli(createdEpochMs),
    uploadState = if (uploadState == UploadState.SENT.name) UploadState.SENT else UploadState.PENDING,
    sentAt = sentEpochMs?.let(Instant::ofEpochMilli),
)

fun SyncStatusEntity?.toDomain(): SyncStatus = if (this == null) {
    SyncStatus.NEVER
} else {
    SyncStatus(
        lastSuccessAt = lastSuccessEpochMs?.let(Instant::ofEpochMilli),
        lastAttemptAt = lastAttemptEpochMs?.let(Instant::ofEpochMilli),
        lastError = lastError,
    )
}

// --- Database -> network (the outbox upload) ---

fun FeltReportEntity.toDto(): FeltReportDto = FeltReportDto(
    clientId = clientId,
    quakeId = quakeId,
    intensity = intensity,
    comment = comment,
    createdAt = Instant.ofEpochMilli(createdEpochMs).toString(),
)
