package io.github.cosmf.tremor

import java.time.Duration
import java.time.Instant

/**
 * Hardcoded, made-up earthquakes so the prototype has something to show. Shaped like the real
 * Romanian picture: most events in the Vrancea zone at 70-160 km depth, a few shallow crustal
 * ones elsewhere. Nothing here comes from a real catalogue.
 */
object SampleData {
    private val now: Instant = Instant.now()
    private fun hoursAgo(hours: Long): Instant = now.minus(Duration.ofHours(hours))

    val quakes: List<Quake> = listOf(
        Quake("s1", 3.4, "Vrancea, Romania", 45.71, 26.58, 128.0, hoursAgo(2)),
        Quake("s2", 2.6, "Vrancea, Romania", 45.62, 26.47, 92.0, hoursAgo(9)),
        Quake("s3", 4.1, "Vrancea, Romania", 45.68, 26.61, 141.0, hoursAgo(30)),
        Quake("s4", 2.2, "Banat, Romania", 45.75, 21.83, 9.0, hoursAgo(40)),
        Quake("s5", 2.9, "Black Sea, off Constanța", 43.98, 29.41, 17.0, hoursAgo(55)),
        Quake("s6", 3.0, "Northern Bulgaria", 43.21, 25.62, 12.0, hoursAgo(70)),
        Quake("s7", 2.4, "Făgăraș, Romania", 45.73, 24.69, 8.0, hoursAgo(96)),
        Quake("s8", 3.7, "Vrancea, Romania", 45.55, 26.35, 118.0, hoursAgo(130)),
        Quake("s9", 2.1, "Crișana, Romania", 46.95, 22.10, 6.0, hoursAgo(150)),
        Quake("s10", 2.8, "Serbia", 43.72, 20.69, 10.0, hoursAgo(170)),
        Quake("s11", 3.2, "Republic of Moldova", 46.80, 28.70, 15.0, hoursAgo(200)),
        Quake("s12", 4.6, "Vrancea, Romania", 45.66, 26.52, 135.0, hoursAgo(260)),
    )

    /** 500 generated quakes for the "add 500 items" stress test in the Lab 3 guide. */
    fun manyQuakes(count: Int = 500): List<Quake> = (1..count).map { i ->
        quakes[i % quakes.size].copy(
            id = "gen$i",
            magnitude = 2.0 + (i * 37 % 30) / 10.0,
            time = now.minus(Duration.ofMinutes(i * 47L)),
        )
    }
}
