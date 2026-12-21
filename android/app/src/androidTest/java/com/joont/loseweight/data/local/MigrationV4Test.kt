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
class MigrationV4Test {
    @Test
    fun migrateV3ToV4CreatesDiagnosticLogTableWithoutTouchingMessages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-v4-test.db"
        context.deleteDatabase(name)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val v3 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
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
        v3.writableDatabase.close()
        v3.close()

        val v4 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        MIGRATION_3_4.migrate(db)
                    }
                })
                .build(),
        )
        val db = v4.writableDatabase
        db.query("SELECT text FROM ai_message WHERE id = 'm1'").use {
            assertTrue(it.moveToFirst())
            assertEquals("old", it.getString(0))
        }
        db.query(
            "SELECT name FROM sqlite_master WHERE type='table' AND name='diagnostic_log'",
        ).use {
            assertEquals(1, it.count)
        }
        db.execSQL(
            """
            INSERT INTO diagnostic_log(
                created_at_millis, level, area, code, stage, detail, error_type, app_version
            ) VALUES (100, 'WARN', 'AI', 'AI_RESPONSE_PARSE_FAILED', 'RESPONSE_PARSE',
                'AI 返回的不是有效 JSON', NULL, '0.2.7')
            """.trimIndent(),
        )
        db.query("SELECT COUNT(*) FROM diagnostic_log").use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.getInt(0))
        }
        db.close()
        v4.close()
        context.deleteDatabase(name)
    }
}
