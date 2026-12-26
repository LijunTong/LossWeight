package com.joont.loseweight.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.joont.loseweight.data.ai.AiKeyVault
import com.joont.loseweight.data.ai.AiPhotoPreviewStore
import com.joont.loseweight.data.local.AppDatabase
import com.joont.loseweight.data.local.DailyStepsEntity
import com.joont.loseweight.data.local.ExerciseCatalogEntity
import com.joont.loseweight.data.local.FoodItemEntity
import com.joont.loseweight.domain.model.ExerciseIntensity
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HealthRepositoryHistoryTest {
    private fun repository(db: AppDatabase, context: Context) = HealthRepository(
        context = context,
        db = db,
        settings = SettingsStore(context),
        stepCounterStore = StepCounterStore(context),
        aiKeyVault = object : AiKeyVault {
            override fun hasKey(): Boolean = false
            override fun saveKey(value: String) = Unit
            override fun readKey(): String? = null
            override fun clear() = Unit
        },
        aiPhotoPreviewStore = AiPhotoPreviewStore(context),
    )

    private fun inMemoryDb(context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    @Test
    fun editingFoodEntryMovesDayAndKeepsIdentity() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = inMemoryDb(context)
        try {
            val repo = repository(db, context)
            db.foodDao().upsertItems(
                listOf(
                    FoodItemEntity(
                        id = "history-food", name = "测试食物", aliases = "", category = "OTHER",
                        kcalPer100g = 100.0, proteinPer100g = 10.0, fatPer100g = 5.0, carbsPer100g = 20.0,
                        isBuiltin = false, isArchived = false, source = "user_input",
                        sourceVersion = "manual-v1", createdAtMillis = 1, updatedAtMillis = 1,
                    ),
                ),
            )
            val day1 = LocalDate.of(2026, 12, 20)
            val day2 = LocalDate.of(2026, 12, 22)
            val createdAt = 1_000L
            val logged1 = 2_000L
            val targetLogged = 3_000L
            val updatedAt = 4_000L

            assertNull(
                repo.addFoodEntry(
                    entryId = "history-entry", foodId = "history-food", grams = 100.0, meal = "LUNCH",
                    day = day1.toEpochDay(), nowMillis = createdAt, portionLabel = null, loggedAtMillis = logged1,
                ),
            )
            assertEquals(
                "份量需在 1–2000 克之间。",
                repo.updateFoodEntry(
                    id = "history-entry", grams = 0.5, meal = "DINNER", nowMillis = updatedAt,
                    epochDay = day2.toEpochDay(), loggedAtMillis = targetLogged,
                ),
            )
            assertNull(
                repo.updateFoodEntry(
                    id = "history-entry", grams = 200.0, meal = "DINNER", nowMillis = updatedAt,
                    epochDay = day2.toEpochDay(), loggedAtMillis = targetLogged,
                ),
            )

            assertTrue(db.foodEntryDao().getForDay(day1.toEpochDay()).isEmpty())
            val moved = db.foodEntryDao().getForDay(day2.toEpochDay()).single()
            assertEquals("history-entry", moved.id)
            assertEquals("history-food", moved.foodId)
            assertEquals("DINNER", moved.mealType)
            assertEquals(200.0, moved.grams, 0.0)
            assertEquals(200, moved.kcal)
            assertEquals(20.0, moved.proteinG, 0.001)
            assertEquals(10.0, moved.fatG, 0.001)
            assertEquals(40.0, moved.carbsG, 0.001)
            assertEquals(targetLogged, moved.loggedAtMillis)
            assertEquals(createdAt, moved.createdAtMillis)
            assertEquals(updatedAt, moved.updatedAtMillis)
            assertEquals(listOf(moved), repo.entriesFlow.first())
        } finally {
            db.close()
        }
    }

    @Test
    fun historicalEntriesCanMoveAcrossDays() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = inMemoryDb(context)
        try {
            val repo = repository(db, context)
            db.exerciseDao().upsertCatalog(
                listOf(ExerciseCatalogEntity("walk", "快走", 3.5, "cardio", true, "test")),
            )
            val day1 = LocalDate.of(2026, 12, 10)
            val day2 = LocalDate.of(2026, 12, 11)
            val createdAt = 10_000L
            val updatedAt = 20_000L
            val logged1 = 11_000L
            val logged2 = 21_000L

            assertNull(
                repo.addExercise(
                    typeId = "walk", durationMin = 30, intensity = ExerciseIntensity.MODERATE,
                    day = day1.toEpochDay(), nowMillis = createdAt, manualKcal = 220, loggedAtMillis = logged1,
                ),
            )
            val exercise = db.exerciseDao().getRange(day1.toEpochDay(), day1.toEpochDay()).single()
            assertNull(
                repo.updateExercise(
                    id = exercise.id, typeId = "walk", durationMin = 45, intensity = ExerciseIntensity.HIGH,
                    manualKcal = 300, nowMillis = updatedAt, epochDay = day2.toEpochDay(), loggedAtMillis = logged2,
                ),
            )
            assertTrue(db.exerciseDao().getRange(day1.toEpochDay(), day1.toEpochDay()).isEmpty())
            val movedExercise = db.exerciseDao().getRange(day2.toEpochDay(), day2.toEpochDay()).single()
            assertEquals(exercise.id, movedExercise.id)
            assertEquals(45, movedExercise.durationMin)
            assertEquals(300, movedExercise.kcalEstimated)
            assertEquals("HIGH", movedExercise.intensity)
            assertEquals(logged2, movedExercise.loggedAtMillis)
            assertEquals(createdAt, movedExercise.createdAtMillis)
            assertEquals(updatedAt, movedExercise.updatedAtMillis)

            repo.addWater(day1.toEpochDay(), 250, createdAt, logged1)
            val water = db.bodyMetricDao().getWaterRange(day1.toEpochDay(), day1.toEpochDay()).single()
            assertNull(repo.updateWater(water.id, day2.toEpochDay(), 350, logged2))
            assertTrue(db.bodyMetricDao().getWaterRange(day1.toEpochDay(), day1.toEpochDay()).isEmpty())
            val movedWater = db.bodyMetricDao().getWaterRange(day2.toEpochDay(), day2.toEpochDay()).single()
            assertEquals(water.id, movedWater.id)
            assertEquals(350, movedWater.amountMl)
            assertEquals(logged2, movedWater.loggedAtMillis)

            assertNull(repo.saveWeight(day1.toEpochDay(), 70.0, createdAt, confirmedAnomaly = true))
            val weight = db.weightDao().getByDay(day1.toEpochDay())!!
            assertNull(
                repo.updateWeight(
                    id = weight.id, day = day2.toEpochDay(), kg = 71.5, nowMillis = updatedAt,
                    note = " 调整 ", confirmedAnomaly = true, measuredAtMillis = logged2,
                ),
            )
            assertNull(db.weightDao().getByDay(day1.toEpochDay()))
            val movedWeight = db.weightDao().getByDay(day2.toEpochDay())!!
            assertEquals(weight.id, movedWeight.id)
            assertEquals(71.5, movedWeight.weightKg, 0.0)
            assertEquals("调整", movedWeight.note)
            assertEquals(logged2, movedWeight.measuredAtMillis)
            assertEquals(createdAt, movedWeight.createdAtMillis)

            assertNull(repo.saveWaist(day1.toEpochDay(), 80.0, createdAt))
            val waist = db.bodyMetricDao().getWaistByDay(day1.toEpochDay())!!
            assertNull(repo.updateWaist(waist.id, day2.toEpochDay(), 78.5, updatedAt))
            assertNull(db.bodyMetricDao().getWaistByDay(day1.toEpochDay()))
            val movedWaist = db.bodyMetricDao().getWaistByDay(day2.toEpochDay())!!
            assertEquals(waist.id, movedWaist.id)
            assertEquals(78.5, movedWaist.waistCm, 0.0)
        } finally {
            db.close()
        }
    }

    @Test
    fun stepsFlowHandlesEmptyAndZero() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = inMemoryDb(context)
        try {
            val repo = repository(db, context)
            val day = LocalDate.of(2026, 12, 5).toEpochDay()
            val otherDay = LocalDate.of(2026, 12, 6).toEpochDay()

            assertTrue(repo.stepsFlow.first().isEmpty())
            repo.saveSteps(day, 0, 1_000L)
            assertEquals(DailyStepsEntity(day, 0, "manual", 1_000L), repo.stepsFlow.first().single())
            repo.saveSteps(day, 8_432, 2_000L)
            repo.saveSteps(otherDay, 3_000, 3_000L)

            val all = repo.stepsFlow.first()
            assertEquals(2, all.size)
            assertEquals(DailyStepsEntity(day, 8_432, "manual", 2_000L), all.first())
            assertEquals(3_000, all.last().steps)
            assertFalse(all.any { it.steps < 0 })
        } finally {
            db.close()
        }
    }

    @Test
    fun movingStepsClearsSourceDayAndRejectsOccupiedTarget() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = inMemoryDb(context)
        try {
            val repo = repository(db, context)
            val day = LocalDate.of(2026, 12, 8).toEpochDay()
            val otherDay = LocalDate.of(2026, 12, 9).toEpochDay()

            repo.saveSteps(day, 1_234, 1_000L)
            assertNull(repo.moveSteps(day, otherDay, 2_000, 2_000L))
            val moved = repo.stepsFlow.first().single()
            assertEquals(DailyStepsEntity(otherDay, 2_000, "manual", 2_000L), moved)

            repo.saveSteps(day, 500, 3_000L)
            assertEquals(
                "这一天已有步数记录，请直接编辑那一条。",
                repo.moveSteps(otherDay, day, 600, 4_000L),
            )
            val unchanged = repo.stepsFlow.first()
            assertEquals(2, unchanged.size)
            assertEquals(DailyStepsEntity(day, 500, "manual", 3_000L), unchanged.first())
            assertEquals(moved, unchanged.last())

            assertNull(repo.moveSteps(day, day, 700, 5_000L))
            assertEquals(
                DailyStepsEntity(day, 700, "manual", 5_000L),
                repo.stepsFlow.first().first { it.epochDay == day },
            )
            assertEquals("步数需在 0–200000 步之间。", repo.moveSteps(day, otherDay, -1, 6_000L))
        } finally {
            db.close()
        }
    }
}
