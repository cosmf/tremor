package io.github.cosmf.tremor

import java.time.Instant

/** One earthquake, as the prototype shows it. Sample data only: there is no network code yet. */
data class Quake(
    val id: String,
    val magnitude: Double,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val depthKm: Double,
    val time: Instant,
)

/** How strongly the user felt a quake: a simplified, five-step version of the Mercalli intensity scale. */
enum class Intensity(val label: String, val description: String) {
    NOT_FELT("Not felt", "I did not notice anything"),
    WEAK("Weak", "Felt by a few people at rest; hanging objects swing"),
    MODERATE("Moderate", "Felt by most people indoors; dishes and windows rattle"),
    STRONG("Strong", "Hard to stand; objects fall off shelves"),
    SEVERE("Severe", "Damage to buildings"),
}

/** A "Did you feel it?" report. In the prototype it only lives in memory. */
data class FeltReport(
    val quakeId: String,
    val intensity: Intensity,
    val comment: String,
    val createdAt: Instant,
)
