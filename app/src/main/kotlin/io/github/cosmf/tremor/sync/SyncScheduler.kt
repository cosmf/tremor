package io.github.cosmf.tremor.sync

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/** What the app may ask of the background sync. An interface, so ViewModels are tested with a fake. */
interface SyncScheduler {
    /** Keep the local store fresh in the background. Safe to call on every app start. */
    fun schedulePeriodicSync()

    /** Send the pending felt reports as soon as there is a network (right away if there is one). */
    fun requestReportUpload()
}

/**
 * Lab 7: the WorkManager implementation. We describe WHEN work may run (its constraints) and let the
 * system pick the moment, batched with other apps' work, through Doze maintenance windows, and
 * across reboots. The trade-off, in short: earthquakes do not need to be fresher than a couple of
 * hours in the background (opening the app refreshes them in the foreground anyway), so the periodic
 * sync waits for a network AND a battery that is not low; a felt report is small and precious, so its
 * upload only waits for a network.
 */
class WorkManagerSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : SyncScheduler {

    // Looked up when used, not when injected: TremorApplication receives this scheduler while Hilt is
    // still injecting it, before WorkManager can be configured with the HiltWorkerFactory.
    private val workManager: WorkManager get() = WorkManager.getInstance(context)

    override fun schedulePeriodicSync() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(
            REFRESH_INTERVAL_HOURS, TimeUnit.HOURS,
            FLEX_MINUTES, TimeUnit.MINUTES,
        )
            .setConstraints(periodicConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()
        // UPDATE, not KEEP: WorkManager remembers a schedule across app updates, so with KEEP a changed
        // interval or constraint would never reach users who already have the old one. UPDATE swaps
        // the definition in place without resetting the period.
        workManager.enqueueUniquePeriodicWork(PERIODIC_SYNC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    override fun requestReportUpload() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(uploadConstraints)
            .setInputData(workDataOf(SyncWorker.KEY_UPLOAD_ONLY to true))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()
        // APPEND_OR_REPLACE: if an upload is already running it may have read the outbox before this
        // report was written, so the new request runs after it instead of being dropped.
        workManager.enqueueUniqueWork(REPORT_UPLOAD, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    companion object {
        const val PERIODIC_SYNC = "tremor-periodic-sync"
        const val REPORT_UPLOAD = "tremor-report-upload"
        const val REFRESH_INTERVAL_HOURS = 2L
        const val FLEX_MINUTES = 30L
        const val BACKOFF_SECONDS = 30L

        val periodicConstraints: Constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val uploadConstraints: Constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
    }
}
