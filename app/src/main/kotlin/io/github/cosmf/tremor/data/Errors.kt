package io.github.cosmf.tremor.data

import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** A short, user-facing reason for a failed network call: stored in the sync status, shown on screen. */
fun Throwable.toUserMessage(): String = when (this) {
    is UnknownHostException, is ConnectException -> "No connection"
    is SocketTimeoutException -> "The catalogue did not answer in time"
    is HttpException -> "The catalogue answered with an error (HTTP ${code()})"
    is SerializationException -> "The catalogue sent data the app could not read"
    is IOException -> "Network error"
    else -> "Unexpected error"
}
