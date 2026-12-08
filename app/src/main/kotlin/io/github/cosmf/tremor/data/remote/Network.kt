package io.github.cosmf.tremor.data.remote

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Builds the HTTP clients, once. One OkHttpClient is shared (one connection pool, one set of
 * timeouts); each remote has its own base URL, so each gets its own Retrofit instance.
 * Lab 8 moves this wiring into Hilt.
 */
object Network {
    private const val EMSC_BASE_URL = "https://www.seismicportal.eu/"
    private const val REPORTS_BASE_URL = "https://jsonplaceholder.typicode.com/"

    /** Lenient JSON: the catalogue sends many fields that Tremor does not model. */
    val json = Json { ignoreUnknownKeys = true }

    /** Short timeouts: on a congested network after a quake, failing fast beats hanging. */
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    val emscApi: EmscApi by lazy { retrofit(EMSC_BASE_URL).create(EmscApi::class.java) }

    val reportApi: ReportApi by lazy { retrofit(REPORTS_BASE_URL).create(ReportApi::class.java) }

    private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
