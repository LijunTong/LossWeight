package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiProviderPresetTest {
    @Test
    fun `OpenCode Go 使用独立聊天与模型地址并声明订阅属性`() {
        val preset = AiProviderPreset.OPENCODE_GO
        assertEquals("https://opencode.ai/inference/go/openai/v1", preset.baseUrl)
        assertEquals("https://opencode.ai/inference/go/v1", preset.modelsBaseUrl)
        assertTrue(preset.requiresSessionHeader)
        assertTrue(preset.subscriptionRequired)
    }

    @Test
    fun `旧配置可按服务地址识别预设且未知地址回退自定义`() {
        assertEquals(
            AiProviderPreset.DEEPSEEK,
            AiProviderPreset.fromBaseUrl("https://api.deepseek.com/"),
        )
        assertEquals(
            AiProviderPreset.CUSTOM,
            AiProviderPreset.fromBaseUrl("https://ai.example.com/v1"),
        )
    }
}
