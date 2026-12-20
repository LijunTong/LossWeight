package com.joont.loseweight.data.ai

import com.joont.loseweight.domain.ai.AiModelCatalog
import com.joont.loseweight.domain.ai.AiModelOption
import org.junit.Assert.assertEquals
import org.junit.Test

class AiModelCatalogStoreTest {
    @Test
    fun `模型名称与隐藏状态可完整编码恢复`() {
        val catalog = AiModelCatalog(
            listOf(
                AiModelOption("model-a", "日常对话"),
                AiModelOption("model-b", "备用模型", hidden = true),
            ),
        )
        assertEquals(catalog, AiModelCatalogStore.decode(AiModelCatalogStore.encode(catalog)))
    }

    @Test
    fun `损坏或空模型清单安全回退`() {
        assertEquals(AiModelCatalog(), AiModelCatalogStore.decode(""))
        assertEquals(AiModelCatalog(), AiModelCatalogStore.decode("not-json"))
    }

    @Test
    fun `异常的全隐藏清单恢复第一个模型避免切换列表为空`() {
        val raw = AiModelCatalogStore.encode(
            AiModelCatalog(listOf(AiModelOption("model-a", hidden = true), AiModelOption("model-b", hidden = true))),
        )
        val decoded = AiModelCatalogStore.decode(raw)
        assertEquals(listOf("model-a"), decoded.visible.map { it.id })
    }
}
