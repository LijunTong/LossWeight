package com.joont.loseweight.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationV2Test {
    @Test
    fun migrateV1ToV2PreservesProfileAndCreatesNewTables() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-v2-test.db"
        context.deleteDatabase(name)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val v1 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE user_profile (id INTEGER PRIMARY KEY NOT NULL, age_years INTEGER NOT NULL)")
                        db.execSQL("INSERT INTO user_profile (id, age_years) VALUES (1, 30)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        v1.writableDatabase.close()
        v1.close()

        val v2 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        MIGRATION_1_2.migrate(db)
                    }
                })
                .build(),
        )
        val db = v2.writableDatabase
        db.query("SELECT age_years FROM user_profile WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(30, it.getInt(0))
        }
        db.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('ai_message','recipe_component')").use {
            assertEquals(2, it.count)
        }
        db.close()
        v2.close()
        context.deleteDatabase(name)
    }
}
