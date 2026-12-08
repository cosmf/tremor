package io.github.cosmf.tremor

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import io.github.cosmf.tremor.sync.SyncScheduler
import javax.inject.Inject

/**
 * The root of the Hilt graph (@HiltAndroidApp). It also gives WorkManager its configuration, so that
 * workers are built by the HiltWorkerFactory with their injected dependencies (the manifest removes
 * WorkManager's default initializer for this). On every start it makes sure the periodic sync is
 * scheduled; that is idempotent, one unique schedule however often the app starts.
 */
@HiltAndroidApp
class TremorApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var syncScheduler: SyncScheduler

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate() // Hilt injects the fields above here
        syncScheduler.schedulePeriodicSync()
    }
}
