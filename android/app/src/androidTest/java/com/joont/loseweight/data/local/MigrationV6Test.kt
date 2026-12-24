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
class MigrationV6Test {
    @Test
    fun migrateV5ToV6AddsDefaultIconWithoutChangingExistingFoods() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-v6-test.db"
        context.deleteDatabase(name)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val v5 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE food_item (id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, aliases TEXT NOT NULL, category TEXT NOT NULL, kcal_per100g REAL NOT NULL, protein_per100g REAL NOT NULL, fat_per100g REAL NOT NULL, carbs_per100g REAL NOT NULL, is_builtin INTEGER NOT NULL, is_archived INTEGER NOT NULL, source TEXT, source_version TEXT, created_at_millis INTEGER NOT NULL, updated_at_millis INTEGER NOT NULL)",
                        )
                        db.execSQL(
                            "INSERT INTO food_item VALUES ('custom-1', '我的燕麦碗', '', 'OTHER', 120.0, 5.0, 4.0, 16.0, 0, 0, 'manual', NULL, 10, 10)",
                        )
                        db.execSQL(
                            "INSERT INTO food_item VALUES ('ai_cn_001', '番茄炒蛋', '', 'CN_DISH', 150.0, 11.0, 8.0, 6.0, 1, 0, 'ai_estimate', 'v5', 10, 10)",
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        v5.writableDatabase.close()
        v5.close()

        val v6 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        MIGRATION_5_6.migrate(db)
                    }
                })
                .build(),
        )
        val db = v6.writableDatabase
        db.query("SELECT id, name, kcal_per100g, source, icon FROM food_item ORDER BY id").use {
            assertTrue(it.moveToFirst())
            assertEquals("ai_cn_001", it.getString(0))
            assertEquals("番茄炒蛋", it.getString(1))
            assertEquals(150.0, it.getDouble(2), 0.0)
            assertEquals("ai_estimate", it.getString(3))
            assertEquals("OTHER", it.getString(4))
            assertTrue(it.moveToNext())
            assertEquals("custom-1", it.getString(0))
            assertEquals("我的燕麦碗", it.getString(1))
            assertEquals("OTHER", it.getString(4))
            assertTrue(!it.moveToNext())
        }
        db.close()
        v6.close()
        context.deleteDatabase(name)
    }
}
