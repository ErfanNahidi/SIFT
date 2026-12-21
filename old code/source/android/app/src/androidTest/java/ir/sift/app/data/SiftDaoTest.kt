package ir.sift.app.data

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SiftDaoTest {
    private lateinit var database: SiftDatabase

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            SiftDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun pagedQueryCombinesSearchSeverityBookmarkAndUnreadFilters() = runBlocking {
        val dao = database.siftDao()
        dao.upsertAll(
            listOf(
                record("SIFT-TEST-101", "needle matching record", "high", bookmarked = true),
                record("SIFT-TEST-102", "needle already read", "high", bookmarked = true, isRead = true),
                record("SIFT-TEST-103", "needle other severity", "medium", bookmarked = true),
                record("SIFT-TEST-104", "unrelated record", "high", bookmarked = true)
            )
        )

        val result = dao.observeRecords(
            query = "needle",
            severity = "high",
            bookmarksOnly = true,
            unreadOnly = true
        ).load(
            PagingSource.LoadParams.Refresh(
                key = null,
                loadSize = 10,
                placeholdersEnabled = false
            )
        )
        check(result is PagingSource.LoadResult.Page)

        assertEquals(listOf("SIFT-TEST-101"), result.data.map(SiftRecord::id))
    }

    @Test
    fun persistentSeverityOptionsCanShowOnlyCriticalRecords() = runBlocking {
        val dao = database.siftDao()
        dao.upsertAll(
            listOf(
                record("SIFT-TEST-201", "critical", "critical", bookmarked = false),
                record("SIFT-TEST-202", "high", "high", bookmarked = false),
                record("SIFT-TEST-203", "unknown", "unknown", bookmarked = false)
            )
        )

        val result = dao.observeRecords(
            query = "",
            severity = "",
            showCritical = true,
            showHigh = false,
            showMedium = false,
            showLow = false,
            showUnknown = false
        ).load(
            PagingSource.LoadParams.Refresh(
                key = null,
                loadSize = 10,
                placeholdersEnabled = false
            )
        )
        check(result is PagingSource.LoadResult.Page)

        assertEquals(listOf("SIFT-TEST-201"), result.data.map(SiftRecord::id))
    }

    private fun record(
        id: String,
        title: String,
        severity: String,
        bookmarked: Boolean,
        isRead: Boolean = false
    ) = SiftRecord(
        id = id,
        title = title,
        description = "Synthetic database test record",
        severity = severity,
        sourceId = "synthetic-test",
        publishedAt = "2026-01-01T00:00:00Z",
        updatedAt = "2026-01-01T00:00:00Z",
        isSynthetic = true,
        bookmarked = bookmarked,
        isRead = isRead
    )
}
