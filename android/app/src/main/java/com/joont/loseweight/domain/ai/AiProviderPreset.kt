package com.joont.loseweight.domain.ai

enum class AiProviderPreset(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val modelsBaseUrl: String? = null,
    val requiresSessionHeader: Boolean = false,
    val subscriptionRequired: Boolean = false,
    val keyUrl: String? = null,
) {
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        baseUrl = "https://api.openai.com/v1",
        keyUrl = "https://platform.openai.com/api-keys",
    ),
    DEEPSEEK(
        id = "deepseek",
        displayName = "DeepSeek",
        baseUrl = "https://api.deepseek.com",
        keyUrl = "https://platform.deepseek.com/api_keys",
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1",
        keyUrl = "https://openrouter.ai/keys",
    ),
    SILICON_FLOW(
        id = "siliconflow",
        displayName = "硅基流动",
        baseUrl = "https://api.siliconflow.cn/v1",
        keyUrl = "https://cloud.siliconflow.cn/account/ak",
    ),
    OPENCODE_GO(
        id = "opencode_go",
        displayName = "OpenCode Go（订阅）",
        baseUrl = "https://opencode.ai/inference/go/openai/v1",
        modelsBaseUrl = "https://opencode.ai/inference/go/v1",
        requiresSessionHeader = true,
        subscriptionRequired = true,
        keyUrl = "https://opencode.ai/console/go#api",
    ),
    CUSTOM(
        id = "custom",
        displayName = "自定义",
        baseUrl = "",
    );

    companion object {
        val selectable: List<AiProviderPreset> = entries

        fun fromId(value: String?): AiProviderPreset? =
            entries.firstOrNull { it.id == value?.trim()?.lowercase() }

        fun fromBaseUrl(baseUrl: String): AiProviderPreset {
            val normalized = baseUrl.trim().trimEnd('/')
            return entries.firstOrNull { it != CUSTOM && it.baseUrl.trimEnd('/') == normalized } ?: CUSTOM
        }
    }
}
