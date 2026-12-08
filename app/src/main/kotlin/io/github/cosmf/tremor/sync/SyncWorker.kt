package io.github.cosmf.tremor.sync

import androidx.hilt.work.HiltWorker
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.cosmf.tremor.data.QuakeRepository
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

/**
 * Lab 7: the background sync. It first drains the outbox of felt reports, then (unless this run is
 * upload-only) refreshes the earthquake cache. The two steps are independent: a failing report
 * collector does not stop the refresh, and the other way round.
 *
 * It never talks to the UI: it writes into Room, and the screens, which observe Room, update by
 * themselves. Lab 8: WorkManager builds the worker, so it cannot pass the repository in; with
 * @HiltWorker and @AssistedInject, WorkManager supplies the Context and parameters (the "assisted"
 * arguments) and Hilt the repository, through the HiltWorkerFactory set up in TremorApplication.
 */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: QuakeRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val uploadOnly = inputData.getBoolean(KEY_UPLOAD_ONLY, false)
        var failure: Exception? = null

        val reportsSent = try {
            repository.uploadPendingReports()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failure = e
            0
        }

        val newQuakes = if (uploadOnly) {
            0
        } else {
            try {
                repository.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = failure ?: e
                0
            }
        }

        // Only when there is news. A sync that changed nothing stays silent: a notification every two
        // hours saying "nothing happened" would teach people to ignore the one that matters.
        if (reportsSent > 0 || newQuakes > 0) {
            SyncNotifier.notifySynced(applicationContext, newQuakes = newQuakes, reportsSent = reportsSent)
        }

        return when {
            failure == null -> Result.success(workDataOf(KEY_NEW_QUAKES to newQuakes, KEY_REPORTS_SENT to reportsSent))
            // Retry with backoff only when trying again later can help; the reports stay PENDING either
            // way, and the next periodic sync picks them up.
            failure.isTransient() && runAttemptCount < MAX_ATTEMPTS -> Result.retry()
            else -> Result.failure()
        }
    }

    companion object {
        const val KEY_UPLOAD_ONLY = "uploadOnly"
        const val KEY_NEW_QUAKES = "newQuakes"
        const val KEY_REPORTS_SENT = "reportsSent"
        const val MAX_ATTEMPTS = 5
    }
}

/** Worth retrying: no network now, or a server that is overloaded or briefly down. */
private fun Throwable.isTransient(): Boolean =
    this is IOException || (this is HttpException && (code() >= 500 || code() == 429))
