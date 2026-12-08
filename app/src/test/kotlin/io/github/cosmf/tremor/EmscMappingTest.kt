package io.github.cosmf.tremor

import io.github.cosmf.tremor.data.remote.EmscEventsDto
import io.github.cosmf.tremor.data.remote.Network
import io.github.cosmf.tremor.data.toQuakeOrNull
import io.github.cosmf.tremor.data.toUserMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.UnknownHostException
import java.time.Instant

class EmscMappingTest {

    /** The shape of a real seismicportal.eu answer (one feature taken from a December 2026 query). */
    private val body = """
        {"type":"FeatureCollection","metadata":{"count":2},"features":[
          {"type":"Feature","geometry":{"type":"Point","coordinates":[26.9626,46.2099,-14.6]},
           "id":"20261207_0000016","properties":{"source_id":"2100779","source_catalog":"EMSC-RTS",
           "lastupdate":"2026-12-07T02:34:28.339568Z","time":"2026-12-07T00:51:40.88Z",
           "flynn_region":"ROMANIA","lat":46.2099,"lon":26.9626,"depth":14.6,"evtype":"ke",
           "auth":"EMSC","mag":2.5,"magtype":"ml","unid":"20261207_0000016"}},
          {"type":"Feature","geometry":{"type":"Point","coordinates":[26.5,45.7,-130.0]},
           "id":"no-magnitude","properties":{"time":"2026-12-06T10:00:00Z","lat":45.7,"lon":26.5,"depth":130.0}}
        ]}
    """.trimIndent()

    @Test
    fun `a catalogue answer parses and maps to the domain model`() {
        val features = Network.json.decodeFromString<EmscEventsDto>(body).features
        val quake = features.first().toQuakeOrNull()!!

        assertEquals("20261207_0000016", quake.id)
        assertEquals(2.5, quake.magnitude, 0.0)
        assertEquals("ml", quake.magnitudeType)
        assertEquals("Romania", quake.displayName)
        assertEquals(14.6, quake.depthKm, 0.0)
        assertEquals(Instant.parse("2026-12-07T00:51:40.88Z"), quake.time)
        assertEquals(Instant.parse("2026-12-07T02:34:28.339568Z"), quake.updatedAt)
    }

    @Test
    fun `an event without a magnitude is skipped instead of failing the refresh`() {
        val features = Network.json.decodeFromString<EmscEventsDto>(body).features
        assertNull(features[1].toQuakeOrNull())
    }

    @Test
    fun `no network becomes a short message for the screen`() {
        assertEquals("No connection", UnknownHostException("www.seismicportal.eu").toUserMessage())
    }
}
