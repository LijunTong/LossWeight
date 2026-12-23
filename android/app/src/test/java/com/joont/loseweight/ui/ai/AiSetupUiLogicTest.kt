package com.joont.loseweight.ui.ai

import com.joont.loseweight.data.AppPreferences
import com.joont.loseweight.data.resolveAiContextScope
import com.joont.loseweight.data.sanitizeAiContextScope
import com.joont.loseweight.domain.ai.AiContextScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSetupUiLogicTest {
    @Test
    fun `默认健康摘要为近 14 天并迁移旧默认`() {
        assertEquals(AiContextScope.DETAILED.name, AppPreferences().aiContextScope)
        assertEquals(AiContextScope.DETAILED.name, resolveAiContextScope(null, savedVersion = 0))
        assertEquals(AiContextScope.DETAILED.name, resolveAiContextScope("STANDARD", savedVersion = 0))
        assertEquals(AiContextScope.DETAILED.name, resolveAiContextScope("GUIDED", savedVersion = 0))
        assertEquals(AiContextScope.STANDARD.name, resolveAiContextScope("STANDARD", savedVersion = 1))
        assertEquals(AiContextScope.DETAILED.name, resolveAiContextScope("DETAILED", savedVersion = 1))
        assertEquals(AiContextScope.STANDARD.name, sanitizeAiContextScope("STANDARD"))
    }

    @Test
    fun `获取模型成功后展开模型管理列表`() {
        assertTrue(expandModelCatalogAfterFetch(wasLoading = true, isLoading = false, hasError = false, optionCount = 3))
        assertFalse(expandModelCatalogAfterFetch(wasLoading = true, isLoading = true, hasError = false, optionCount = 3))
        assertFalse(expandModelCatalogAfterFetch(wasLoading = true, isLoading = false, hasError = true, optionCount = 3))
        assertFalse(expandModelCatalogAfterFetch(wasLoading = true, isLoading = false, hasError = false, optionCount = 0))
        assertFalse(expandModelCatalogAfterFetch(wasLoading = false, isLoading = false, hasError = false, optionCount = 3))
    }

    @Test
    fun `获取模型列表导致配置齐全时仍停留在配置页`() {
        assertTrue(
            shouldShowAiSetup(hasKey = false, hasBaseUrl = false, hasModel = false, editingServices = false),
        )
        assertTrue(
            shouldShowAiSetup(hasKey = true, hasBaseUrl = true, hasModel = false, editingServices = false),
        )
        assertTrue(
            shouldShowAiSetup(hasKey = true, hasBaseUrl = true, hasModel = true, editingServices = true),
        )
        assertTrue(
            shouldShowAiSetup(hasKey = false, hasBaseUrl = true, hasModel = true, editingServices = true),
        )
        assertFalse(
            shouldShowAiSetup(hasKey = true, hasBaseUrl = true, hasModel = true, editingServices = false),
        )
    }
}
