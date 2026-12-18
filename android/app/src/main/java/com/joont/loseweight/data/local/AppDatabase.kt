package com.joont.loseweight.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        ScreeningStateEntity::class,
        ConsentStateEntity::class,
        PlanEntity::class,
        PlanAdjustmentEntity::class,
        FoodItemEntity::class,
        FoodPortionEntity::class,
        FavoriteFoodEntity::class,
        FoodEntryEntity::class,
        ExerciseCatalogEntity::class,
        ExerciseEntryEntity::class,
        DailyStepsEntity::class,
        WeightEntryEntity::class,
        WaistEntryEntity::class,
        WaterEntryEntity::class,
        MetaEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun screeningDao(): ScreeningDao
    abstract fun consentDao(): ConsentDao
    abstract fun planDao(): PlanDao
    abstract fun planAdjustmentDao(): PlanAdjustmentDao
    abstract fun foodDao(): FoodDao
    abstract fun foodEntryDao(): FoodEntryDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun weightDao(): WeightDao
    abstract fun bodyMetricDao(): BodyMetricDao
    abstract fun metaDao(): MetaDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val DATABASE_NAME = "loseweight.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DATABASE_NAME)
                .build()
    }
}
