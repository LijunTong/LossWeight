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
class MigrationV3Test {
    @Test
    fun migrateV2ToV3PreservesExistingMessagesAndCreatesFeedbackTables() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-v3-test.db"
        context.deleteDatabase(name)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val v2 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE ai_message (id TEXT PRIMARY KEY NOT NULL, conversation_id TEXT NOT NULL, role TEXT NOT NULL, text TEXT NOT NULL, structured_json TEXT, applied_at_millis INTEGER, applied_entry_ids_json TEXT, created_at_millis INTEGER NOT NULL)",
                        )
                        db.execSQL(
                            "INSERT INTO ai_message VALUES ('m1','default','assistant','old',NULL,NULL,NULL,10)",
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        v2.writableDatabase.close()
        v2.close()

        val v3 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        MIGRATION_2_3.migrate(db)
                    }
                })
                .build(),
        )
        val db = v3.writableDatabase
        db.query("SELECT text FROM ai_message WHERE id = 'm1'").use {
            assertTrue(it.moveToFirst())
            assertEquals("old", it.getString(0))
        }
        db.query(
            "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('ai_insight_feedback','ai_food_avoidance')",
        ).use {
            assertEquals(2, it.count)
        }
        db.execSQL(
            "INSERT INTO ai_insight_feedback(message_id, slot, draft_prepared_at_millis, rating, rated_at_millis) VALUES ('m1','PRIMARY',20,'HELPFUL',30)",
        )
        db.execSQL(
            "INSERT OR REPLACE INTO ai_insight_feedback(message_id, slot, draft_prepared_at_millis, rating, rated_at_millis) VALUES ('m1','PRIMARY',20,'NOT_SUITABLE',40)",
        )
        db.query("SELECT COUNT(*), MAX(rating) FROM ai_insight_feedback").use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.getInt(0))
            assertEquals("NOT_SUITABLE", it.getString(1))
        }
        db.close()
        v3.close()
        context.deleteDatabase(name)
    }
}
