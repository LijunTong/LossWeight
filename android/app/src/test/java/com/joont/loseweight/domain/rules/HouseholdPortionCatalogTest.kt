package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseholdPortionCatalogTest {
    @Test
    fun configuredPorridgeOffersHouseholdBowlSizes() {
        val presets = HouseholdPortionCatalog.presetsFor("ai_cn_080")
        assertEquals(listOf("半碗", "小碗", "一碗", "大碗"), presets.map { it.label })
        assertEquals(250.0, presets.first { it.label == "一碗" }.grams, 0.0)
        assertTrue(presets.all { it.grams in 1.0..2000.0 })
    }

    @Test
    fun configuredRiceAndNoodlesUseTheirOwnGramMapping() {
        assertEquals(300.0, HouseholdPortionCatalog.presetsFor("ai_cn_057").first { it.label == "一碗" }.grams, 0.0)
        assertEquals(350.0, HouseholdPortionCatalog.presetsFor("ai_cn_064").first { it.label == "一碗" }.grams, 0.0)
    }

    @Test
    fun unconfiguredDishDoesNotInventHouseholdSizes() {
        assertTrue(HouseholdPortionCatalog.presetsFor("ai_cn_001").isEmpty())
        assertTrue(HouseholdPortionCatalog.presetsFor("ai_west_001").isEmpty())
    }

    @Test
    fun changingPresetChangesGramsAndNutritionTogether() {
        val small = NutritionCalculator.forEntry(110.0, 3.0, 1.0, 23.0, 250.0)
        val large = NutritionCalculator.forEntry(110.0, 3.0, 1.0, 23.0, 375.0)
        assertTrue(large.kcal > small.kcal)
        assertTrue(large.carbsG > small.carbsG)
    }
}
