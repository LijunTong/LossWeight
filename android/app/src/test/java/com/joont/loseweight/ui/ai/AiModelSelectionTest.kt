package com.joont.loseweight.ui.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class AiModelSelectionTest {
    @Test
    fun `模型列表返回后优先保留当前模型否则选择第一项`() {
        assertEquals("model-b", preferredModel("model-b", listOf("model-a", "model-b")))
        assertEquals("model-a", preferredModel("removed-model", listOf("model-a", "model-b")))
        assertEquals("model-a", preferredModel("", listOf("model-a", "model-b")))
        assertEquals("", preferredModel("manual-model", emptyList()))
    }
}
