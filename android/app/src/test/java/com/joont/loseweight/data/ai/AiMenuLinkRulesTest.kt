package com.joont.loseweight.data.ai

import com.joont.loseweight.data.local.FoodEntryEntity
import com.joont.loseweight.data.local.FoodItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class AiMenuLinkRulesTest {
    private fun entry(id: String, name: String, foodId: String? = null) = FoodEntryEntity(
        id = id,
        loggedEpochDay = 20_000,
        mealType = "DINNER",
        foodId = foodId,
        nameSnapshot = name,
        grams = 410.0,
        kcal = 530,
        proteinG = 22.5,
        fatG = 12.0,
        carbsG = 78.0,
        portionLabel = null,
        note = "AI 记录",
        loggedAtMillis = 1,
        createdAtMillis = 1,
        updatedAtMillis = 1,
        source = "ai_estimate",
    )

    private fun food(id: String, name: String) = FoodItemEntity(
        id = id,
        name = name,
        aliases = "",
        category = "DISH",
        kcalPer100g = 129.3,
        proteinPer100g = 5.5,
        fatPer100g = 2.9,
        carbsPer100g = 19.0,
        isBuiltin = false,
        isArchived = false,
        source = "ai_estimate",
        sourceVersion = "ai-record-v1",
        createdAtMillis = 1,
        updatedAtMillis = 1,
    )

    @Test
    fun `只关联尚未挂菜品且名称匹配的估算记录`() {
        val first = entry("e1", "红烧爆椒牛肉面")
        val second = entry("e2", " other ")
        val linked = entry("e3", "红烧爆椒牛肉面", foodId = "old")
        val journal = UndoJournal(
            version = 2,
            dataEpoch = "epoch",
            foodIds = listOf("e1", "e2", "e3"),
            foodEntries = listOf(first, second, linked),
            menuLinked = true,
        )

        val links = AiMenuLinkRules.links(
            journal,
            listOf(food("dish-1", "红烧爆椒牛肉面"), food("dish-2", "OTHER")),
        )

        assertEquals(mapOf("e1" to "dish-1", "e2" to "dish-2"), links)
    }

    @Test
    fun `回填只改 foodId 并保留营养快照与撤销日志其余内容`() {
        val original = entry("e1", "红烧爆椒牛肉面")
        val journal = UndoJournal(
            version = 2,
            dataEpoch = "epoch",
            foodIds = listOf("e1"),
            foodEntries = listOf(original),
            menuFoodIds = listOf("dish-1"),
            menuLinked = true,
        )

        val updated = AiMenuLinkRules.applyLinks(journal, mapOf("e1" to "dish-1"))
        val saved = updated.foodEntries.single()

        assertEquals("dish-1", saved.foodId)
        assertEquals(original.copy(foodId = "dish-1"), saved)
        assertEquals(journal.menuFoodIds, updated.menuFoodIds)
        assertSame(journal, AiMenuLinkRules.applyLinks(journal, emptyMap()))
    }

    @Test
    fun `找不到同名菜品时保持未关联`() {
        val original = entry("e1", "红烧爆椒牛肉面")
        val journal = UndoJournal(version = 2, foodIds = listOf("e1"), foodEntries = listOf(original))

        val links = AiMenuLinkRules.links(journal, listOf(food("dish-2", "八宝粥")))
        val updated = AiMenuLinkRules.applyLinks(journal, links)

        assertEquals(emptyMap<String, String>(), links)
        assertNull(updated.foodEntries.single().foodId)
        assertSame(journal, updated)
    }
}
