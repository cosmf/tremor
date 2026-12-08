package io.github.cosmf.tremor.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Where felt reports are sent. There is no public "did you feel it" collector for Romania, so until M3
 * picks a real backend this points at a stand-in: JSONPlaceholder's POST /posts (the course's practice
 * API), which accepts the JSON and answers 201 but stores nothing. Everything on the phone's side is
 * real (the outbox, the retries, the idempotency key); only the server is a stand-in.
 */
interface ReportApi {
    @POST("posts")
    suspend fun submit(@Body report: FeltReportDto): ReportReceiptDto
}

/** One felt report as it travels over the network. No user identity and no user location. */
@Serializable
data class FeltReportDto(
    /** Generated on the phone: lets the server drop a duplicate when a retried upload repeats one. */
    val clientId: String,
    val quakeId: String,
    val intensity: String,
    val comment: String,
    /** ISO-8601 UTC. */
    val createdAt: String,
)

@Serializable
data class ReportReceiptDto(val id: Int)
