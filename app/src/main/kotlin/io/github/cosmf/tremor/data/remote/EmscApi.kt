package io.github.cosmf.tremor.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * The EMSC seismic portal's FDSN event web service (seismicportal.eu): free, no API key, and good
 * coverage of small Romanian events. (USGS was tried first: it lists only the larger events here.)
 *
 * Retrofit turns this interface into an HTTP client. `suspend` means the call runs off the main thread
 * and resumes the caller with the result, or throws.
 */
interface EmscApi {
    /**
     * Events inside a latitude/longitude box, newest first. FDSN services answer 204 No Content when
     * nothing matches, so this returns the raw [Response] and the body may be null.
     */
    @GET("fdsnws/event/1/query?format=json&orderby=time")
    suspend fun events(
        @Query("start") start: String,
        @Query("minlat") minLatitude: Double,
        @Query("maxlat") maxLatitude: Double,
        @Query("minlon") minLongitude: Double,
        @Query("maxlon") maxLongitude: Double,
        @Query("minmag") minMagnitude: Double,
        @Query("limit") limit: Int,
    ): Response<EmscEventsDto>
}

/** What Tremor asks for: M2+ events in a box around Romania (and its neighbours), last 30 days. */
object RomaniaQuery {
    const val MIN_LATITUDE = 43.0
    const val MAX_LATITUDE = 49.0
    const val MIN_LONGITUDE = 20.0
    const val MAX_LONGITUDE = 30.5
    const val MIN_MAGNITUDE = 2.0
    const val LIMIT = 200
    val WINDOW: Duration = Duration.ofDays(30)
}

private val fdsnTime: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss").withZone(ZoneOffset.UTC)

/** Recent events for [RomaniaQuery]. Throws [HttpException] for an error status; 204 means "none". */
suspend fun EmscApi.recentEvents(now: Instant): List<EmscFeatureDto> {
    val response = events(
        start = fdsnTime.format(now.minus(RomaniaQuery.WINDOW)),
        minLatitude = RomaniaQuery.MIN_LATITUDE,
        maxLatitude = RomaniaQuery.MAX_LATITUDE,
        minLongitude = RomaniaQuery.MIN_LONGITUDE,
        maxLongitude = RomaniaQuery.MAX_LONGITUDE,
        minMagnitude = RomaniaQuery.MIN_MAGNITUDE,
        limit = RomaniaQuery.LIMIT,
    )
    if (!response.isSuccessful) throw HttpException(response)
    return response.body()?.features.orEmpty()
}

/**
 * The NETWORK models: exactly the parts of the catalogue's GeoJSON that Tremor uses. Kept separate
 * from the domain model, so a change in the server's JSON never ripples into the UI.
 */
@Serializable
data class EmscEventsDto(val features: List<EmscFeatureDto> = emptyList())

@Serializable
data class EmscFeatureDto(val id: String, val properties: EmscPropertiesDto)

@Serializable
data class EmscPropertiesDto(
    val time: String,
    @SerialName("lastupdate") val lastUpdate: String? = null,
    @SerialName("flynn_region") val region: String? = null,
    val lat: Double,
    val lon: Double,
    val depth: Double? = null,
    val mag: Double? = null,
    @SerialName("magtype") val magnitudeType: String? = null,
)
