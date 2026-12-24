package com.joont.loseweight.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationV5Test {
    @Test
    fun migrateV4ToV5AddsFoodSourceWithoutChangingOldEntries() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-v5-test.db"
        context.deleteDatabase(name)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val v4 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE food_entry (id TEXT PRIMARY KEY NOT NULL, logged_epoch_day INTEGER NOT NULL, meal_type TEXT NOT NULL, food_id TEXT, name_snapshot TEXT NOT NULL, grams REAL NOT NULL, kcal INTEGER NOT NULL, protein_g REAL NOT NULL, fat_g REAL NOT NULL, carbs_g REAL NOT NULL, portion_label TEXT, note TEXT, logged_at_millis INTEGER NOT NULL, created_at_millis INTEGER NOT NULL, updated_at_millis INTEGER NOT NULL)",
                        )
                        db.execSQL(
                            "INSERT INTO food_entry VALUES ('f1', 20000, 'DINNER', NULL, '旧记录', 300.0, 345, 15.0, 9.0, 45.0, NULL, NULL, 10, 10, 10)",
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        v4.writableDatabase.close()
        v4.close()

        val v5 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        MIGRATION_4_5.migrate(db)
                    }
                })
                .build(),
        )
        val db = v5.writableDatabase
        db.query("SELECT name_snapshot, kcal, source FROM food_entry WHERE id = 'f1'").use {
            assertTrue(it.moveToFirst())
            assertEquals("旧记录", it.getString(0))
            assertEquals(345, it.getInt(1))
            assertNull(it.getString(2))
        }
        db.close()
        v5.close()
        context.deleteDatabase(name)
    }
}
