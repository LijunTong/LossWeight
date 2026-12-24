package com.joont.loseweight.data.backup

import com.joont.loseweight.data.local.RecipeComponentEntity
import com.joont.loseweight.data.local.FoodItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupV2Test {
    @Test
    fun `v2 备份往返保留自定义菜品组成`() {
        val component = RecipeComponentEntity(
            id = "component-1",
            dishFoodId = "dish-1",
            ingredientFoodId = "noodles",
            nameSnapshot = "面条",
            grams = 220.0,
            source = "LOCAL_COMPOSITION",
            sourceVersion = "ai-recipe-v1",
            sortOrder = 0,
        )
        val dish = FoodItemEntity(
            id = "dish-1",
            name = "炸酱面",
            aliases = "",
            category = "OTHER",
            kcalPer100g = 160.0,
            proteinPer100g = 8.0,
            fatPer100g = 6.0,
            carbsPer100g = 20.0,
            isBuiltin = false,
            isArchived = false,
            source = "ai_estimate",
            sourceVersion = "ai-recipe-v1",
            createdAtMillis = 1,
            updatedAtMillis = 1,
        )
        val encoded = BackupCodec.encode(
            BackupPayload(customFoods = listOf(dish), recipeComponents = listOf(component)),
            appVersion = "0.2.4",
            exportedAtMillis = 1_700_000_000_000,
        )
        val decoded = BackupCodec.decode(encoded) as BackupParseResult.Success
        assertEquals(3, decoded.envelope.schemaVersion)
        assertEquals(listOf(component), decoded.envelope.payload.recipeComponents)
    }

    @Test
    fun `v1 备份仍可导入并缺少新字段时使用空列表`() {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest("{}".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val v1 = """{"format":"loseweight-backup","schemaVersion":1,"appVersion":"0.2.3","exportedAt":"2023-11-14T22:13:20Z","payload":{},"integrity":{"algorithm":"SHA-256","digestOfPayload":"$digest"}}"""
        val decoded = BackupCodec.decode(v1)
        assertTrue(decoded is BackupParseResult.Success)
        assertTrue((decoded as BackupParseResult.Success).envelope.payload.recipeComponents.isEmpty())
    }
}
