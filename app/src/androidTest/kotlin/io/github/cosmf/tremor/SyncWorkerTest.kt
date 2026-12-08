package io.github.cosmf.tremor

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import io.github.cosmf.tremor.data.OfflineFirstQuakeRepository
import io.github.cosmf.tremor.data.local.TremorDatabase
import io.github.cosmf.tremor.data.remote.EmscApi
import io.github.cosmf.tremor.data.remote.EmscEventsDto
import io.github.cosmf.tremor.data.remote.EmscFeatureDto
import io.github.cosmf.tremor.data.remote.EmscPropertiesDto
import io.github.cosmf.tremor.data.remote.FeltReportDto
import io.github.cosmf.tremor.data.remote.ReportApi
import io.github.cosmf.tremor.data.remote.ReportReceiptDto
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.sync.SyncWorker
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.io.IOException
import java.time.Instant

/**
 * INSTRUMENTED test of the worker: WorkManager's TestListenableWorkerBuilder runs doWork() directly
 * (no scheduling, no waiting). The repository is swapped for one over an in-memory Room database and
 * fake remotes, so the test is fast and needs no network.
 * Run: ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class SyncWorkerTest {

    private lateinit var db: TremorDatabase
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, TremorDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    private class FakeCatalogue(private val online: Boolean) : EmscApi {
        override suspend fun events(
            start: String, minLatitude: Double, maxLatitude: Double, minLongitude: Double,
            maxLongitude: Double, minMagnitude: Double, limit: Int,
        ): Response<EmscEventsDto> {
            if (!online) throw IOException("offline")
            val properties = EmscPropertiesDto(time = Instant.now().toString(), region = "ROMANIA", lat = 45.7, lon = 26.6, depth = 120.0, mag = 3.1, magnitudeType = "ml")
            return Response.success(EmscEventsDto(listOf(EmscFeatureDto("q1", properties))))
        }
    }

    private class FakeCollector(private val online: Boolean) : ReportApi {
        override suspend fun submit(report: FeltReportDto): ReportReceiptDto {
            if (!online) throw IOException("offline")
            return ReportReceiptDto(1)
        }
    }

    private fun useRepository(online: Boolean) = OfflineFirstQuakeRepository(db.dao(), FakeCatalogue(online), FakeCollector(online))
        .also { AppContainer.repository = it }

    @Test
    fun a_sync_sends_the_outbox_and_refreshes_the_store() = runBlocking {
        useRepository(online = true).submitReport("q1", Intensity.WEAK, "")

        val result = TestListenableWorkerBuilder<SyncWorker>(context).build().doWork()

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(0, db.dao().pendingReports().size)
        assertEquals(listOf("q1"), db.dao().quakeIds())
    }

    @Test
    fun with_no_network_the_sync_asks_for_a_retry_and_keeps_the_report() = runBlocking {
        useRepository(online = false).submitReport("q1", Intensity.WEAK, "")

        val result = TestListenableWorkerBuilder<SyncWorker>(context).build().doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
        assertEquals(1, db.dao().pendingReports().size)
    }

    @Test
    fun an_upload_only_run_does_not_touch_the_catalogue() = runBlocking {
        useRepository(online = true).submitReport("q1", Intensity.WEAK, "")

        val worker = TestListenableWorkerBuilder<SyncWorker>(context)
            .setInputData(workDataOf(SyncWorker.KEY_UPLOAD_ONLY to true))
            .build()
        val result = worker.doWork()

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(0, db.dao().pendingReports().size)
        assertTrue(db.dao().quakeIds().isEmpty())
    }
}
