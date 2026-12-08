package io.github.cosmf.tremor

import io.github.cosmf.tremor.data.OfflineFirstQuakeRepository
import io.github.cosmf.tremor.data.local.FeltReportEntity
import io.github.cosmf.tremor.data.local.QuakeEntity
import io.github.cosmf.tremor.model.Intensity
import io.github.cosmf.tremor.model.UploadState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.UnknownHostException
import java.time.Duration

/** Fast JVM tests of the offline-first rules, with a fake DAO and a fake catalogue (no device, no network). */
class OfflineFirstQuakeRepositoryTest {

    private val dao = FakeTremorDao()
    private val api = FakeEmscApi()
    private val reportApi = FakeReportApi()
    private var now = NOW
    private var clientIds = 0
    private val repository = OfflineFirstQuakeRepository(dao, api, reportApi, clock = { now }, newClientId = { "client-${++clientIds}" })

    @Test
    fun `refresh writes the catalogue into the store and the observers see it`() = runTest {
        api.features = listOf(feature("a", 2.5, NOW.minus(Duration.ofHours(3))), feature("b", 3.9, NOW.minus(Duration.ofHours(1))))

        assertEquals(2, repository.refresh())
        assertEquals(listOf("b", "a"), repository.observeQuakes(0.0).first().map { it.id })
        val status = repository.observeSyncStatus().first()
        assertEquals(NOW, status.lastSuccessAt)
        assertNull(status.lastError)
    }

    @Test
    fun `a refresh counts only new events and a revised event replaces the old one`() = runTest {
        api.features = listOf(feature("a", 2.5), feature("b", 3.0))
        repository.refresh()
        api.features = listOf(feature("a", 2.7), feature("c", 2.1))

        assertEquals(1, repository.refresh())
        assertEquals(2.7, repository.observeQuake("a").first()!!.magnitude, 0.0)
        assertEquals(3, dao.quakes.value.size)
    }

    @Test
    fun `a failed refresh keeps the stored quakes and records why, without forgetting the last success`() = runTest {
        api.features = listOf(feature("a", 2.5))
        repository.refresh()
        now = NOW.plus(Duration.ofHours(2))
        api.failure = UnknownHostException("www.seismicportal.eu")

        try {
            repository.refresh()
            fail("the failure must reach the caller")
        } catch (expected: UnknownHostException) {
        }
        assertEquals(listOf("a"), repository.observeQuakes(0.0).first().map { it.id })
        val status = repository.observeSyncStatus().first()
        assertEquals(NOW, status.lastSuccessAt)
        assertEquals(now, status.lastAttemptAt)
        assertEquals("No connection", status.lastError)
    }

    @Test
    fun `204 No Content means no events, not an error`() = runTest {
        api.noContent = true
        assertEquals(0, repository.refresh())
        assertNull(repository.observeSyncStatus().first().lastError)
    }

    @Test
    fun `old quakes are pruned, but felt reports are never touched by a refresh`() = runTest {
        val old = NOW.minus(Duration.ofDays(70)).toEpochMilli()
        dao.upsertQuakes(listOf(QuakeEntity("old", 3.0, "ml", "ROMANIA", 45.7, 26.6, 120.0, old, null, old)))
        dao.insertReport(FeltReportEntity(clientId = "x", quakeId = "old", intensity = "WEAK", comment = "", createdEpochMs = old, uploadState = "PENDING"))
        api.features = listOf(feature("new", 2.4))

        repository.refresh()
        assertEquals(setOf("new"), dao.quakes.value.keys)
        assertEquals(1, dao.reports.value.size)
    }

    @Test
    fun `a submitted report is stored as pending, with its own client id`() = runTest {
        repository.submitReport("a", Intensity.MODERATE, "windows rattled")

        val stored = dao.pendingReports().single()
        assertEquals("client-1", stored.clientId)
        assertEquals("MODERATE", stored.intensity)
        assertEquals(1, repository.observePendingReportCount().first())
        val report = repository.observeReports("a").first().single()
        assertEquals(UploadState.PENDING, report.uploadState)
        assertTrue(report.comment == "windows rattled")
    }

    @Test
    fun `the upload sends pending reports oldest first and marks each one sent`() = runTest {
        repository.submitReport("a", Intensity.WEAK, "first")
        now = NOW.plus(Duration.ofMinutes(1))
        repository.submitReport("a", Intensity.STRONG, "second")

        assertEquals(2, repository.uploadPendingReports())
        assertEquals(listOf("first", "second"), reportApi.received.map { it.comment })
        assertEquals(listOf("client-1", "client-2"), reportApi.received.map { it.clientId })
        assertEquals(0, repository.observePendingReportCount().first())
        assertTrue(repository.observeReports("a").first().all { it.uploadState == UploadState.SENT })
    }

    @Test
    fun `when the connection drops mid-upload, the unsent reports stay pending for the next try`() = runTest {
        repository.submitReport("a", Intensity.WEAK, "first")
        repository.submitReport("a", Intensity.WEAK, "second")
        reportApi.acceptBeforeFailing = 1

        try {
            repository.uploadPendingReports()
            fail("the failure must reach the worker, so it can retry")
        } catch (expected: java.io.IOException) {
        }
        assertEquals(1, repository.observePendingReportCount().first())
        assertEquals(listOf("client-2"), dao.pendingReports().map { it.clientId })
    }
}
