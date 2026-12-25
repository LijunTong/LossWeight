package com.joont.loseweight.domain.ai

import kotlinx.coroutines.flow.Flow

data class AiProviderConfig(
    val baseUrl: String,
    val model: String,
    val apiKey: String,
    val modelsBaseUrl: String? = null,
    val sessionId: String? = null,
)

data class AiChatMessage(val role: String, val content: String)

data class AiImageInput(val mimeType: String, val base64: String)

sealed interface AiModelsResult {
    data class Success(val models: List<String>) : AiModelsResult
    data class Failure(val kind: AiProvider.ErrorKind) : AiModelsResult
}

sealed interface AiCompletionResult {
    data class Success(val content: String, val model: String) : AiCompletionResult
    data class Failure(val kind: AiProvider.ErrorKind) : AiCompletionResult
}

sealed interface AiConnectionTestResult {
    data class Success(val model: String) : AiConnectionTestResult
    data class Failure(val kind: AiProvider.ErrorKind) : AiConnectionTestResult
}

interface AiProvider {
    enum class ErrorKind {
        CONFIG,
        AUTH,
        RATE_LIMIT,
        NOT_FOUND,
        NETWORK,
        SERVER,
        INVALID_RESPONSE,
        SUBSCRIPTION_REQUIRED,
        MODEL_UNAVAILABLE,
        BAD_REQUEST,
        EMPTY_RESPONSE,
        RESPONSE_TOO_LONG,
        UNKNOWN,
    }

    suspend fun listModels(config: AiProviderConfig): AiModelsResult
    suspend fun complete(config: AiProviderConfig, messages: List<AiChatMessage>): AiCompletionResult
    /** 只发送本次照片任务；默认实现保持旧 provider/测试替身兼容。 */
    suspend fun completeWithImage(config: AiProviderConfig, prompt: String, image: AiImageInput): AiCompletionResult =
        AiCompletionResult.Failure(AiProvider.ErrorKind.BAD_REQUEST)
    fun stream(config: AiProviderConfig, messages: List<AiChatMessage>): Flow<AiStreamEvent>
    suspend fun test(config: AiProviderConfig): AiConnectionTestResult
}
