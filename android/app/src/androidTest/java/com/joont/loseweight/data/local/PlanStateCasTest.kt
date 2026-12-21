package com.joont.loseweight.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlanStateCasTest {
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            AppDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun planStatusIsOnlyUpdatedFromExpectedState() = runBlocking {
        val planDao = database.planDao()
        planDao.insert(plan(id = "plan-1", status = "ACTIVE"))

        assertEquals(1, planDao.updateStatusIfCurrent("plan-1", "ACTIVE", "SUPERSEDED", 200L))
        assertEquals("SUPERSEDED", planDao.getById("plan-1")?.status)
        assertEquals(0, planDao.updateStatusIfCurrent("plan-1", "ACTIVE", "SUPERSEDED", 300L))
        assertEquals(200L, planDao.getById("plan-1")?.updatedAtMillis)
        assertNull(planDao.getActive())
    }

    @Test
    fun adjustmentIsOnlyDecidedOnceFromProposed() = runBlocking {
        val adjustmentDao = database.planAdjustmentDao()
        adjustmentDao.save(adjustment(id = "adjustment-1", status = "PROPOSED"))

        assertEquals(
            1,
            adjustmentDao.decideIfCurrent("adjustment-1", "PROPOSED", "SKIPPED", null, null, 200L),
        )
        val decided = adjustmentDao.getById("adjustment-1")
        assertEquals("SKIPPED", decided?.status)
        assertEquals(200L, decided?.decidedAtMillis)

        assertEquals(
            0,
            adjustmentDao.decideIfCurrent("adjustment-1", "PROPOSED", "ACCEPTED", "plan-2", null, 300L),
        )
        val unchanged = adjustmentDao.getById("adjustment-1")
        assertEquals("SKIPPED", unchanged?.status)
        assertNull(unchanged?.toPlanId)
        assertEquals(200L, unchanged?.decidedAtMillis)
    }

    private fun plan(id: String, status: String) = PlanEntity(
        id = id,
        status = status,
        startEpochDay = 100L,
        durationWeeks = 8,
        bmrKcal = 1400.0,
        tdeeKcal = 1900.0,
        deficitKcal = 400.0,
        targetKcal = 1500,
        proteinG = 90,
        fatG = 50,
        carbsG = 140,
        formulaVersion = "test",
        parentPlanId = null,
        createdAtMillis = 100L,
        updatedAtMillis = 100L,
        effectiveFromEpochDay = 100L,
    )

    private fun adjustment(id: String, status: String) = PlanAdjustmentEntity(
        id = id,
        fromPlanId = "plan-1",
        toPlanId = null,
        evaluatedOnEpochDay = 120L,
        ruleCode = "FAT_LOSS_ON_TRACK",
        recommendation = "test",
        deltaKcal = 0,
        evidenceJson = "{}",
        status = status,
        userNote = null,
        createdAtMillis = 100L,
        decidedAtMillis = null,
    )
}
