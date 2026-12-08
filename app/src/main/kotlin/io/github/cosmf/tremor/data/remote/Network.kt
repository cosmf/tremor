package io.github.cosmf.tremor.data.remote

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * How the HTTP clients are built. Hilt (di/AppModule) calls these once: one OkHttpClient is shared by
 * Retrofit and Coil (one connection pool, one set of timeouts); each remote has its own base URL, so its
 * own Retrofit.
 */
object Network {
    const val EMSC_BASE_URL = "https://www.seismicportal.eu/"
    const val REPORTS_BASE_URL = "https://jsonplaceholder.typicode.com/"

    /**
     * Tremor names itself in every request, with a link to its source. The OpenStreetMap tile servers
     * require that (not a library default), and it tells EMSC who is calling.
     */
    const val USER_AGENT = "Tremor (+https://github.com/cosmf/tremor)"

    /** Lenient JSON: the catalogue sends many fields that Tremor does not model. */
    val json = Json { ignoreUnknownKeys = true }

    /** Short timeouts: on a congested network after a quake, failing fast beats hanging. */
    fun httpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build()) }
        .build()

    fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
