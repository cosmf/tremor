package io.github.cosmf.tremor

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The prototype's fixed "you are here". There is no location permission yet. */
const val HOME_NAME = "Bucharest"
private const val HOME_LAT = 44.4268
private const val HOME_LON = 26.1025

/** Great-circle distance in kilometres (haversine formula). */
fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * earthRadiusKm * asin(sqrt(a))
}

fun Quake.distanceFromHomeKm(): Double = distanceKm(HOME_LAT, HOME_LON, latitude, longitude)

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

fun formatLocalTime(time: Instant): String = localFormatter.format(time.atZone(ZoneId.systemDefault()))
