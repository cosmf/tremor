package io.github.cosmf.tremor

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.cosmf.tremor.data.local.FeltReportEntity
import io.github.cosmf.tremor.data.local.QuakeEntity
import io.github.cosmf.tremor.data.local.SyncStatusEntity
import io.github.cosmf.tremor.data.local.TremorDao
import io.github.cosmf.tremor.data.local.TremorDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * INSTRUMENTED test of the real DAO: it runs the actual SQL on a device or emulator, against an
 * in-memory Room database. This is the only way to know the @Query strings are right.
 * Run: ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class TremorDaoTest {

    private lateinit var db: TremorDatabase
    private lateinit var dao: TremorDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TremorDatabase::class.java).build()
        dao = db.dao()
    }

    @After
    fun tearDown() = db.close()

    private fun quake(id: String, magnitude: Double, time: Long) =
        QuakeEntity(id, magnitude, "ml", "ROMANIA", 45.7, 26.6, 120.0, time, null, 0)

    private fun report(clientId: String, created: Long) =
        FeltReportEntity(clientId = clientId, quakeId = "a", intensity = "WEAK", comment = "", createdEpochMs = created, uploadState = "PENDING")

    @Test
    fun quakes_are_filtered_by_magnitude_and_ordered_newest_first() = runBlocking {
        dao.upsertQuakes(listOf(quake("a", 2.0, 100), quake("b", 4.5, 300), quake("c", 3.2, 200)))

        assertEquals(listOf("b", "c", "a"), dao.observeQuakes(0.0).first().map { it.id })
        assertEquals(listOf("b", "c"), dao.observeQuakes(3.0).first().map { it.id })
    }

    @Test
    fun upsert_replaces_a_revised_event_and_old_events_are_pruned() = runBlocking {
        dao.upsertQuakes(listOf(quake("a", 2.0, 100), quake("b", 3.0, 300)))
        dao.upsertQuakes(listOf(quake("a", 2.4, 100)))

        assertEquals(2.4, dao.observeQuake("a").first()!!.magnitude, 0.0)
        assertEquals(1, dao.deleteQuakesOlderThan(200))
        assertEquals(listOf("b"), dao.quakeIds())
    }

    @Test
    fun the_outbox_keeps_reports_pending_until_they_are_marked_sent() = runBlocking {
        val first = dao.insertReport(report("c1", created = 1))
        dao.insertReport(report("c2", created = 2))
        assertEquals(2, dao.observePendingReportCount().first())

        dao.markReportSent(first, sentEpochMs = 10)
        assertEquals(listOf("c2"), dao.pendingReports().map { it.clientId })
        assertEquals("SENT", dao.observeReports("a").first().first { it.id == first }.uploadState)
    }

    @Test
    fun sync_status_is_a_single_row() = runBlocking {
        assertNull(dao.syncStatus())
        dao.upsertSyncStatus(SyncStatusEntity(lastSuccessEpochMs = 1, lastAttemptEpochMs = 1, lastError = null))
        dao.upsertSyncStatus(SyncStatusEntity(lastSuccessEpochMs = 1, lastAttemptEpochMs = 2, lastError = "No connection"))

        assertEquals("No connection", dao.syncStatus()?.lastError)
        assertEquals(2L, dao.observeSyncStatus().first()?.lastAttemptEpochMs)
    }
}
