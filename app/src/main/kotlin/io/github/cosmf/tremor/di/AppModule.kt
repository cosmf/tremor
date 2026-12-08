package io.github.cosmf.tremor.di

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.cosmf.tremor.data.OfflineFirstQuakeRepository
import io.github.cosmf.tremor.data.QuakeRepository
import io.github.cosmf.tremor.data.local.TremorDao
import io.github.cosmf.tremor.data.local.TremorDatabase
import io.github.cosmf.tremor.data.remote.EmscApi
import io.github.cosmf.tremor.data.remote.Network
import io.github.cosmf.tremor.data.remote.ReportApi
import io.github.cosmf.tremor.sensing.AccelerometerSource
import io.github.cosmf.tremor.sensing.SensorManagerAccelerometer
import io.github.cosmf.tremor.sensing.ShakeDetector
import io.github.cosmf.tremor.sensing.StaLtaShakeDetector
import io.github.cosmf.tremor.sync.SyncScheduler
import io.github.cosmf.tremor.sync.WorkManagerSyncScheduler
import okhttp3.OkHttpClient
import javax.inject.Singleton

/**
 * Lab 8: the dependency graph, which replaces the hand-written AppContainer of Labs 6 and 7.
 *
 * Hilt builds a class with an `@Inject constructor` by itself. A Room database, a Retrofit API or a class
 * with Kotlin default arguments it cannot, so these functions teach it how. Everything here lives in the
 * app-wide SingletonComponent; `@Singleton` means one instance, reused (one database, one connection pool).
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TremorDatabase = TremorDatabase.build(context)

    @Provides
    fun provideDao(database: TremorDatabase): TremorDao = database.dao()

    @Provides
    @Singleton
    fun provideHttpClient(): OkHttpClient = Network.httpClient()

    @Provides
    @Singleton
    fun provideEmscApi(client: OkHttpClient): EmscApi =
        Network.retrofit(Network.EMSC_BASE_URL, client).create(EmscApi::class.java)

    @Provides
    @Singleton
    fun provideReportApi(client: OkHttpClient): ReportApi =
        Network.retrofit(Network.REPORTS_BASE_URL, client).create(ReportApi::class.java)

    /** One repository for the whole app: the ViewModels and the sync worker share its Room-backed flows. */
    @Provides
    @Singleton
    fun provideRepository(dao: TremorDao, emscApi: EmscApi, reportApi: ReportApi): QuakeRepository =
        OfflineFirstQuakeRepository(dao = dao, emscApi = emscApi, reportApi = reportApi)
}

/** Interfaces bound to their implementations. Tests and previews use fakes instead. */
@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {

    @Binds
    abstract fun bindSyncScheduler(impl: WorkManagerSyncScheduler): SyncScheduler

    @Binds
    abstract fun bindAccelerometer(impl: SensorManagerAccelerometer): AccelerometerSource

    /**
     * The placement decision, in one line: shake detection runs ON THE PHONE. Unscoped, so every shake
     * meter gets its own detector. A cloud detector would be bound here instead (see SYSTEMS.md).
     */
    @Binds
    abstract fun bindShakeDetector(impl: StaLtaShakeDetector): ShakeDetector
}
