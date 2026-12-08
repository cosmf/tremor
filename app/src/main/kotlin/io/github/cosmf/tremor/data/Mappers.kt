package io.github.cosmf.tremor.data

import io.github.cosmf.tremor.data.remote.EmscFeatureDto
import io.github.cosmf.tremor.model.Quake
import java.time.Instant
import kotlin.math.abs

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
