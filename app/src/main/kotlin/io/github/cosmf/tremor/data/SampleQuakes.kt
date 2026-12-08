package io.github.cosmf.tremor.data

import io.github.cosmf.tremor.model.Quake
import java.time.Duration
import java.time.Instant

/**
 * Made-up earthquakes for the Lab 4 stand-in repository. Shaped like the Romanian picture (Vrancea
 * events at 90-140 km depth, shallow crustal ones elsewhere) and named the way the EMSC catalogue
 * names regions. Not a real catalogue.
 */
object SampleQuakes {
    fun recent(now: Instant = Instant.now()): List<Quake> {
        fun hoursAgo(hours: Long): Instant = now.minus(Duration.ofHours(hours))
        return listOf(
            Quake("sample-1", 3.4, "ml", "ROMANIA", 45.71, 26.58, 128.0, hoursAgo(2)),
            Quake("sample-2", 2.6, "ml", "ROMANIA", 45.62, 26.47, 92.0, hoursAgo(9)),
            Quake("sample-3", 4.1, "mb", "ROMANIA", 45.68, 26.61, 141.0, hoursAgo(30)),
            Quake("sample-4", 2.2, "ml", "ROMANIA", 45.75, 21.83, 9.0, hoursAgo(40)),
            Quake("sample-5", 2.9, "ml", "BLACK SEA", 43.98, 29.41, 17.0, hoursAgo(55)),
            Quake("sample-6", 3.0, "ml", "BULGARIA", 43.21, 25.62, 12.0, hoursAgo(70)),
            Quake("sample-7", 2.4, "ml", "ROMANIA", 45.73, 24.69, 8.0, hoursAgo(96)),
            Quake("sample-8", 3.7, "ml", "ROMANIA", 45.55, 26.35, 118.0, hoursAgo(130)),
            Quake("sample-9", 2.8, "ml", "SERBIA", 43.72, 20.69, 10.0, hoursAgo(170)),
            Quake("sample-10", 3.2, "ml", "REPUBLIC OF MOLDOVA", 46.80, 28.70, 15.0, hoursAgo(200)),
        )
    }
}
