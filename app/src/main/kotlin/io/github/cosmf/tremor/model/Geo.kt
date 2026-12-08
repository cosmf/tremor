package io.github.cosmf.tremor.model

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The reference point for distances, until M3 adds the user's own location. */
object Home {
    const val NAME = "Bucharest"
    const val LATITUDE = 44.4268
    const val LONGITUDE = 26.1025
}

/** Great-circle distance in kilometres (haversine formula). */
fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * earthRadiusKm * asin(sqrt(a))
}

fun Quake.distanceFromHomeKm(): Double = distanceKm(Home.LATITUDE, Home.LONGITUDE, latitude, longitude)
