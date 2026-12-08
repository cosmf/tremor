package io.github.cosmf.tremor.ui.components

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatMagnitude(magnitude: Double): String = String.format(Locale.US, "%.1f", magnitude)

fun timeAgo(time: Instant, now: Instant = Instant.now()): String {
    val minutes = Duration.between(time, now).toMinutes()
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} h ago"
        else -> "${minutes / (24 * 60)} d ago"
    }
}

private val localFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.UK)

/** Times are stored as UTC instants and shown in the phone's time zone. */
fun formatLocalTime(time: Instant): String = localFormatter.format(time.atZone(ZoneId.systemDefault()))
