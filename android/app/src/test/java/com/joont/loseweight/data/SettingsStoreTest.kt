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
}
