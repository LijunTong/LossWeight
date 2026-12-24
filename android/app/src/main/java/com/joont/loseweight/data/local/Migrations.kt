package com.joont.loseweight.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ai_message` (
                `id` TEXT NOT NULL,
                `conversation_id` TEXT NOT NULL,
                `role` TEXT NOT NULL,
                `text` TEXT NOT NULL,
                `structured_json` TEXT,
                `applied_at_millis` INTEGER,
                `applied_entry_ids_json` TEXT,
                `created_at_millis` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_message_conversation_id` ON `ai_message` (`conversation_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_message_created_at_millis` ON `ai_message` (`created_at_millis`)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `recipe_component` (
                `id` TEXT NOT NULL,
                `dish_food_id` TEXT NOT NULL,
                `ingredient_food_id` TEXT,
                `name_snapshot` TEXT NOT NULL,
                `grams` REAL NOT NULL,
                `source` TEXT NOT NULL,
                `source_version` TEXT,
                `sort_order` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipe_component_dish_food_id` ON `recipe_component` (`dish_food_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipe_component_ingredient_food_id` ON `recipe_component` (`ingredient_food_id`)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ai_insight_feedback` (
                `message_id` TEXT NOT NULL,
                `slot` TEXT NOT NULL,
                `draft_prepared_at_millis` INTEGER,
                `rating` TEXT,
                `rated_at_millis` INTEGER,
                PRIMARY KEY(`message_id`, `slot`)
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ai_food_avoidance` (
                `food_id` TEXT NOT NULL,
                `created_at_millis` INTEGER NOT NULL,
                `source_message_id` TEXT,
                PRIMARY KEY(`food_id`)
            )
            """.trimIndent(),
        )
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `diagnostic_log` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `created_at_millis` INTEGER NOT NULL,
                `level` TEXT NOT NULL,
                `area` TEXT NOT NULL,
                `code` TEXT NOT NULL,
                `stage` TEXT NOT NULL,
                `detail` TEXT,
                `error_type` TEXT,
                `app_version` TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_diagnostic_log_created_at_millis` ON `diagnostic_log` (`created_at_millis`)",
        )
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `food_entry` ADD COLUMN `source` TEXT")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `icon` TEXT NOT NULL DEFAULT 'OTHER'")
    }
}
