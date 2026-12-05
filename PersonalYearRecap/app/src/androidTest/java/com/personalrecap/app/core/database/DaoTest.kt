package com.personalrecap.app.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.personalrecap.app.core.database.entity.NotificationStatsEntity
import com.personalrecap.app.core.database.entity.UsageSessionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DaoTest {
    private lateinit var db: AppDatabase

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After fun tearDown() = db.close()

    @Test fun duplicateSessionsAreIgnored() = runTest {
        val dao = db.usageSessionDao()
        val s = UsageSessionEntity(packageName = "a.b", startMs = 1_000, endMs = 2_000)
        dao.insertAll(listOf(s))
        dao.insertAll(listOf(s.copy(endMs = 3_000)))
        assertEquals(1, dao.getRange(0, 10_000).size)
    }

    @Test fun retentionDeletesOldSessionsOnly() = runTest {
        val dao = db.usageSessionDao()
        dao.insertAll(
            listOf(
                UsageSessionEntity(packageName = "a", startMs = 100, endMs = 200),
                UsageSessionEntity(packageName = "a", startMs = 5_000, endMs = 6_000),
            )
        )
        assertEquals(1, dao.deleteBefore(1_000))
        assertEquals(1, dao.getRange(0, 10_000).size)
    }

    @Test fun notificationIncrementIsAtomicUpsert() = runTest {
        val dao = db.notificationStatsDao()
        repeat(3) {
            if (dao.increment(10, "pkg", 1) == 0) dao.insertIfAbsent(NotificationStatsEntity(10, "pkg", 1))
        }
        assertEquals(3, dao.observeRange(10, 10).first().single().count)
    }

    @Test fun clearAllTablesRemovesData() = runTest {
        db.notificationStatsDao().insertIfAbsent(NotificationStatsEntity(1, "p", 5))
        db.clearAllTables()
        assertEquals(0, db.notificationStatsDao().observeRange(0, 100).first().size)
    }
}
