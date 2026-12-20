package com.joont.loseweight.domain.ai

enum class AiProviderPreset(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val modelsBaseUrl: String? = null,
    val requiresSessionHeader: Boolean = false,
    val subscriptionRequired: Boolean = false,
    val keyUrl: String? = null,
    val description: String,
    val usageNotice: String? = null,
) {
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        baseUrl = "https://api.openai.com/v1",
        keyUrl = "https://platform.openai.com/api-keys",
        description = "OpenAI 官方 API。",
    ),
    DEEPSEEK(
        id = "deepseek",
        displayName = "DeepSeek",
        baseUrl = "https://api.deepseek.com",
        keyUrl = "https://platform.deepseek.com/api_keys",
        description = "DeepSeek 官方 OpenAI 兼容 API。",
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1",
        keyUrl = "https://openrouter.ai/keys",
        description = "通过一个 Key 使用 OpenRouter 提供的多个模型。",
    ),
    SILICON_FLOW(
        id = "siliconflow",
        displayName = "硅基流动",
        baseUrl = "https://api.siliconflow.cn/v1",
        keyUrl = "https://cloud.siliconflow.cn/account/ak",
        description = "硅基流动的 OpenAI 兼容 API。",
    ),
    OPENCODE_GO(
        id = "opencode_go",
        displayName = "OpenCode Go（订阅）",
        baseUrl = "https://opencode.ai/inference/go/openai/v1",
        modelsBaseUrl = "https://opencode.ai/inference/go/v1",
        requiresSessionHeader = true,
        subscriptionRequired = true,
        keyUrl = "https://opencode.ai/console/go#api",
        description = "OpenCode Go 订阅的 OpenAI 兼容入口。",
        usageNotice = "OpenCode Go 面向编码代理流量；这里属于非编码用途，可能受其使用政策或流量限制影响。需要有效的 Go、Go Plus 或 Go Teams 订阅 Key。",
    ),
    CUSTOM(
        id = "custom",
        displayName = "自定义",
        baseUrl = "",
        description = "填写任意兼容 OpenAI Chat Completions 的 HTTPS 服务地址。",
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
