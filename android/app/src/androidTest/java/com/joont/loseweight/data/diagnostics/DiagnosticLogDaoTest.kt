package com.joont.loseweight.data.diagnostics

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.joont.loseweight.data.local.AppDatabase
import com.joont.loseweight.data.local.DiagnosticLogEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiagnosticLogDaoTest {
    @Test
    fun pruneAndTrimKeepOnlyAllowedRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.diagnosticLogDao()
            for (index in 1..6) {
                dao.insert(DiagnosticLogEntity(
                    createdAtMillis = index * 10L,
                    level = "WARN",
                    area = "AI",
                    code = "AI_RESPONSE_PARSE_FAILED",
                    stage = "RESPONSE_PARSE",
                    detail = "CASE_$index",
                    errorType = null,
                    appVersion = "0.2.7",
                ))
            }

            assertEquals(2, dao.pruneBefore(30))
            assertEquals(4, dao.count())
            assertEquals(1, dao.trimToNewest(3))

            val remaining = dao.listSince(Long.MIN_VALUE)
            assertEquals(listOf(40L, 50L, 60L), remaining.map { it.createdAtMillis })
        } finally {
            db.close()
        }
    }
}
