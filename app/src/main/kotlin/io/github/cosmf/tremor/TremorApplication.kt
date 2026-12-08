package io.github.cosmf.tremor

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import dagger.hilt.android.HiltAndroidApp
import io.github.cosmf.tremor.sync.SyncScheduler
import okhttp3.OkHttpClient
import javax.inject.Inject

/**
 * The root of the Hilt graph (@HiltAndroidApp). It also gives WorkManager its configuration, so that
 * workers are built by the HiltWorkerFactory with their injected dependencies (the manifest removes
 * WorkManager's default initializer for this). On every start it makes sure the periodic sync is
 * scheduled; that is idempotent, one unique schedule however often the app starts. And it gives Coil its
 * image loader, which shares the app's OkHttp client (and so its User-Agent).
 */
@HiltAndroidApp
class TremorApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var syncScheduler: SyncScheduler

    @Inject
    lateinit var httpClient: OkHttpClient

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { httpClient })) }
        .build()

    override fun onCreate() {
        super.onCreate() // Hilt injects the fields above here
        syncScheduler.schedulePeriodicSync()
    }
}
