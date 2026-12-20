package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiModelCatalogTest {
    @Test
    fun `首次获取模型默认只勾选第一项`() {
        val catalog = AiModelCatalogRules.merge(listOf("model-a", "model-b", "model-c"), AiModelCatalog())
        assertEquals(listOf("model-a"), catalog.visible.map { it.id })
        assertEquals(listOf("model-b", "model-c"), catalog.options.filter { it.hidden }.map { it.id })
    }

    @Test
    fun `刷新模型保留名称与隐藏状态并添加新模型`() {
        val current = AiModelCatalog(
            listOf(
                AiModelOption("model-a", "日常对话"),
                AiModelOption("model-b", "不常用", hidden = true),
            ),
        )
        val merged = AiModelCatalogRules.merge(listOf("model-b", "model-a", "model-c"), current)
        assertEquals(listOf("model-b", "model-a", "model-c"), merged.options.map { it.id })
        assertEquals("日常对话", merged.options.first { it.id == "model-a" }.displayName)
        assertTrue(merged.options.first { it.id == "model-b" }.hidden)
        assertEquals("model-c", merged.options.first { it.id == "model-c" }.displayName)
    }

    @Test
    fun `模型可改名并从切换列表取消或恢复显示且至少保留一个`() {
        val initial = AiModelCatalog(listOf(AiModelOption("model-a"), AiModelOption("model-b")))
        val renamed = AiModelCatalogRules.rename(initial, "model-a", "快速模型")
        assertEquals("快速模型", renamed.visible.first().label)

        val hidden = AiModelCatalogRules.setVisible(renamed, "model-b", false)
        assertEquals(listOf("model-a"), hidden.visible.map { it.id })
        assertEquals(1, hidden.hiddenCount)

        val preserved = AiModelCatalogRules.setVisible(hidden, "model-a", false)
        assertEquals(listOf("model-a"), preserved.visible.map { it.id })

        val shownAgain = AiModelCatalogRules.setVisible(hidden, "model-b", true)
        assertEquals(listOf("model-a", "model-b"), shownAgain.visible.map { it.id })
        assertFalse(shownAgain.options.any { it.hidden })
    }
}
