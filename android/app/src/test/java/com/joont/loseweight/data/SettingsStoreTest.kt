package com.joont.loseweight.data

import com.joont.loseweight.domain.ai.AiContextScope
import com.joont.loseweight.domain.ai.AiUserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStoreTest {
    @Test
    fun withoutAiConfigurationRemovesServiceAndPreferenceFieldsButKeepsHealthSettings() {
        val source = AppPreferences(
            displayName = "测试",
            waterGoalMl = 2000,
            aiBaseUrl = "https://example.invalid/v1",
            aiModel = "test-model",
            aiModelCatalogJson = "[]",
            aiContextScope = AiContextScope.STANDARD.name,
            aiFoodCandidatesEnabled = true,
            aiPreferencesEnabled = false,
            aiPreferencesJson = AiUserPreferences.encode(AiUserPreferences.Empty.copy(dietNote = "少油")),
            aiConsentFingerprint = "fingerprint",
            aiConversationId = "conversation",
        )

        val sanitized = source.withoutAiConfiguration()

        assertEquals("测试", sanitized.displayName)
        assertEquals(2000, sanitized.waterGoalMl)
        assertEquals(AppPreferences().aiBaseUrl, sanitized.aiBaseUrl)
        assertEquals("", sanitized.aiModel)
        assertEquals("", sanitized.aiModelCatalogJson)
        assertEquals(AiContextScope.DETAILED.name, sanitized.aiContextScope)
        assertFalse(sanitized.aiFoodCandidatesEnabled)
        assertTrue(sanitized.aiPreferencesEnabled)
        assertEquals("", sanitized.aiPreferencesJson)
        assertEquals("", sanitized.aiConsentFingerprint)
        assertEquals("default", sanitized.aiConversationId)
    }

    @Test
    fun mealComboRoundTripSanitizesNamesItemsAndInvalidGrams() {
        val source = listOf(
            SavedMealCombo(
                id = "combo-1",
                name = "  早餐搭配  ",
                items = listOf(
                    SavedMealItem("food-a", "  馒头  ", 120.0, " 一个 "),
                    SavedMealItem("food-b", "坏数据", 0.0, null),
                ),
            ),
        )

        val decoded = decodeMealCombos(encodeMealCombos(source))

        assertEquals(1, decoded.size)
        assertEquals("combo-1", decoded[0].id)
        assertEquals("早餐搭配", decoded[0].name)
        assertEquals(1, decoded[0].items.size)
        assertEquals("food-a", decoded[0].items[0].foodId)
        assertEquals("馒头", decoded[0].items[0].name)
        assertEquals(120.0, decoded[0].items[0].grams, 0.0)
        assertEquals("一个", decoded[0].items[0].portionLabel)
    }

    @Test
    fun missingMalformedOrEmptyMealCombosDecodeAsEmpty() {
        assertTrue(decodeMealCombos(null).isEmpty())
        assertTrue(decodeMealCombos("not-json").isEmpty())
        assertTrue(decodeMealCombos(encodeMealCombos(emptyList())).isEmpty())
        assertTrue(decodeMealCombos("[{\"id\":\"x\",\"name\":\"空组合\",\"items\":[]}]").isEmpty())
    }
}
