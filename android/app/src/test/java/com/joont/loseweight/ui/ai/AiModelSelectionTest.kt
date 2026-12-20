package com.joont.loseweight.ui.ai

import org.junit.Assert.assertEquals
import org.junit.Test
import com.joont.loseweight.domain.ai.AiModelOption

class AiModelSelectionTest {
    @Test
    fun `模型列表返回后优先保留当前模型否则选择第一项`() {
        assertEquals("model-b", preferredModel("model-b", listOf("model-a", "model-b")))
        assertEquals("model-a", preferredModel("removed-model", listOf("model-a", "model-b")))
        assertEquals("model-a", preferredModel("", listOf("model-a", "model-b")))
        assertEquals("", preferredModel("manual-model", emptyList()))
    }

    @Test
    fun `输入框模型标签优先使用本机显示名称`() {
        val options = listOf(AiModelOption("deepseek-v4.1-flash", "快速版"))
        assertEquals("快速版", compactModelLabel("deepseek-v4.1-flash", options))
        assertEquals("Dail", compactModelLabel("custom-model", listOf(AiModelOption("custom-model", "Daily chat"))))
        assertEquals("deep", compactModelLabel("deepseek-v4.1-flash"))
    }
}
