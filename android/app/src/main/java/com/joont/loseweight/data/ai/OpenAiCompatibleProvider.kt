package com.joont.loseweight.data.ai

import com.joont.loseweight.domain.ai.AiChatMessage
import com.joont.loseweight.domain.ai.AiCompletionResult
import com.joont.loseweight.domain.ai.AiConnectionTestResult
import com.joont.loseweight.domain.ai.AiImageInput
import com.joont.loseweight.domain.ai.AiModelsResult
import com.joont.loseweight.domain.ai.AiProvider
import com.joont.loseweight.domain.ai.AiProviderConfig
import com.joont.loseweight.domain.ai.AiStreamEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

class OpenAiCompatibleProvider(
    private val allowHttpForTests: Boolean = false,
    private val connectTimeoutMs: Int = 8_000,
    private val readTimeoutMs: Int = 30_000,
) : AiProvider {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun listModels(config: AiProviderConfig): AiModelsResult = withContext(Dispatchers.IO) {
        val endpoint = endpoint(config.modelsBaseUrl ?: config.baseUrl, "/models")
            ?: return@withContext AiModelsResult.Failure(AiProvider.ErrorKind.CONFIG)
        when (val raw = request(config, endpoint, method = "GET", body = null)) {
            is RawResult.Failure -> AiModelsResult.Failure(raw.kind)
            is RawResult.Success -> {
                val root = parseJsonObject(raw.body)
                    ?: return@withContext AiModelsResult.Failure(AiProvider.ErrorKind.INVALID_RESPONSE)
                errorEnvelopeKind(root)?.let { return@withContext AiModelsResult.Failure(it) }
                val dto = runCatching { json.decodeFromString<ModelsDto>(raw.body) }.getOrNull()
                    ?: return@withContext AiModelsResult.Failure(AiProvider.ErrorKind.INVALID_RESPONSE)
                val models = dto.data.mapNotNull { it.id?.takeIf(String::isNotBlank) }.distinct()
                if (models.isEmpty() && isModelUnavailable(raw.body.lowercase())) {
                    AiModelsResult.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE)
                } else {
                    AiModelsResult.Success(models)
                }
            }
        }
    }

    override suspend fun complete(
        config: AiProviderConfig,
        messages: List<AiChatMessage>,
    ): AiCompletionResult = withContext(Dispatchers.IO) {
        val endpoint = endpoint(config.baseUrl, "/chat/completions") ?: return@withContext AiCompletionResult.Failure(AiProvider.ErrorKind.CONFIG)
        if (config.model.isBlank()) return@withContext AiCompletionResult.Failure(AiProvider.ErrorKind.CONFIG)
        var includeReasoning = true
        while (true) {
            val payload = json.encodeToString(
                ChatRequest(
                    model = config.model,
                    messages = messages.map { ChatMessageDto(it.role, it.content) },
                    temperature = 0.2,
                    reasoningEffort = if (includeReasoning) DEFAULT_REASONING_EFFORT else null,
                ),
            )
            when (val raw = request(config, endpoint, method = "POST", body = payload)) {
                is RawResult.Failure -> {
                    if (includeReasoning && raw.reasoningRejected) {
                        includeReasoning = false
                        continue
                    }
                    return@withContext AiCompletionResult.Failure(raw.kind)
                }
                is RawResult.Success -> {
                    val root = parseJsonObject(raw.body)
                        ?: return@withContext AiCompletionResult.Failure(AiProvider.ErrorKind.INVALID_RESPONSE)
                    errorEnvelopeKind(root)?.let { return@withContext AiCompletionResult.Failure(it) }
                    val dto = runCatching { json.decodeFromString<ChatResponseDto>(raw.body) }.getOrNull()
                        ?: return@withContext AiCompletionResult.Failure(AiProvider.ErrorKind.INVALID_RESPONSE)
                    val content = dto.choices.firstOrNull()?.message?.content?.trim().orEmpty()
                    if (content.isBlank()) {
                        val kind = when {
                            isModelUnavailable(raw.body.lowercase()) -> AiProvider.ErrorKind.MODEL_UNAVAILABLE
                            dto.choices.isEmpty() -> AiProvider.ErrorKind.INVALID_RESPONSE
                            else -> AiProvider.ErrorKind.EMPTY_RESPONSE
                        }
                        return@withContext AiCompletionResult.Failure(kind)
                    }
                    return@withContext AiCompletionResult.Success(content, dto.model?.takeIf(String::isNotBlank) ?: config.model)
                }
            }
        }
        AiCompletionResult.Failure(AiProvider.ErrorKind.UNKNOWN)
    }

    override suspend fun completeWithImage(
        config: AiProviderConfig,
        prompt: String,
        image: AiImageInput,
    ): AiCompletionResult = withContext(Dispatchers.IO) {
        if (image.mimeType !in setOf("image/jpeg", "image/png", "image/webp") || image.base64.isBlank()) {
            return@withContext AiCompletionResult.Failure(AiProvider.ErrorKind.BAD_REQUEST)
        }
        val endpoint = endpoint(config.baseUrl, "/chat/completions")
            ?: return@withContext AiCompletionResult.Failure(AiProvider.ErrorKind.CONFIG)
        if (config.model.isBlank()) return@withContext AiCompletionResult.Failure(AiProvider.ErrorKind.CONFIG)
        var includeReasoning = true
        while (true) {
            val payload = json.encodeToString(
                VisionChatRequest(
                    model = config.model,
                    messages = listOf(
                        VisionMessageDto(
                            role = "user",
                            content = listOf(
                                VisionContentPart(type = "text", text = prompt),
                                VisionContentPart(
                                    type = "image_url",
                                    imageUrl = VisionImageUrl("data:${image.mimeType};base64,${image.base64}"),
                                ),
                            ),
                        ),
                    ),
                    temperature = 0.2,
                    reasoningEffort = if (includeReasoning) DEFAULT_REASONING_EFFORT else null,
                ),
            )
            when (val raw = request(config, endpoint, method = "POST", body = payload)) {
                is RawResult.Failure -> {
                    if (includeReasoning && raw.reasoningRejected) {
                        includeReasoning = false
                        continue
                    }
                    return@withContext AiCompletionResult.Failure(raw.kind)
                }
                is RawResult.Success -> {
                    val root = parseJsonObject(raw.body)
                        ?: return@withContext AiCompletionResult.Failure(AiProvider.ErrorKind.INVALID_RESPONSE)
                    errorEnvelopeKind(root)?.let { return@withContext AiCompletionResult.Failure(it) }
                    val dto = runCatching { json.decodeFromString<ChatResponseDto>(raw.body) }.getOrNull()
                        ?: return@withContext AiCompletionResult.Failure(AiProvider.ErrorKind.INVALID_RESPONSE)
                    val content = dto.choices.firstOrNull()?.message?.content?.trim().orEmpty()
                    if (content.isBlank()) {
                        val kind = when {
                            isModelUnavailable(raw.body.lowercase()) -> AiProvider.ErrorKind.MODEL_UNAVAILABLE
                            dto.choices.isEmpty() -> AiProvider.ErrorKind.INVALID_RESPONSE
                            else -> AiProvider.ErrorKind.EMPTY_RESPONSE
                        }
                        return@withContext AiCompletionResult.Failure(kind)
                    }
                    return@withContext AiCompletionResult.Success(content, dto.model?.takeIf(String::isNotBlank) ?: config.model)
                }
            }
        }
        AiCompletionResult.Failure(AiProvider.ErrorKind.UNKNOWN)
    }

    override fun stream(
        config: AiProviderConfig,
        messages: List<AiChatMessage>,
    ): Flow<AiStreamEvent> = flow {
        val endpoint = endpoint(config.baseUrl, "/chat/completions")
        if (endpoint == null || config.model.isBlank() || config.apiKey.isBlank()) {
            emit(AiStreamEvent.Failure(AiProvider.ErrorKind.CONFIG))
            return@flow
        }
        val opened = openStreamConnection(config, endpoint, messages)
        if (opened is StreamConnectionResult.Failure) {
            emit(AiStreamEvent.Failure(opened.kind))
            return@flow
        }
        val connection = (opened as StreamConnectionResult.Ready).connection
        try {
            val contentType = connection.contentType.orEmpty()
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                if (contentType.contains("text/event-stream", ignoreCase = true)) {
                    val content = StringBuilder()
                    var responseModel = config.model
                    var overflow = false
                    var sawData = false
                    var sawChunk = false
                    val lineReader = BoundedLineReader(reader)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = when (val next = lineReader.readLine(MAX_SSE_LINE_CHARS)) {
                            is LineRead.Line -> next.value
                            LineRead.End -> break
                            LineRead.TooLong -> {
                                overflow = true
                                break
                            }
                        }
                        val trimmed = line.trimStart()
                        if (!trimmed.startsWith("data:")) continue
                        val data = trimmed.removePrefix("data:").trim()
                        if (data.isBlank()) continue
                        if (data == "[DONE]") break
                        sawData = true
                        parseJsonObject(data)?.let { root ->
                            errorEnvelopeKind(root)?.let { kind ->
                                emit(AiStreamEvent.Failure(kind))
                                return@use
                            }
                        }
                        val chunk = runCatching { json.decodeFromString<StreamChunkDto>(data) }.getOrNull() ?: continue
                        sawChunk = true
                        responseModel = chunk.model?.takeIf(String::isNotBlank) ?: responseModel
                        val piece = chunk.choices.firstOrNull()?.delta?.content.orEmpty()
                        if (piece.isEmpty()) continue
                        if (content.length + piece.length > MAX_RESPONSE_CHARS) {
                            overflow = true
                            break
                        }
                        content.append(piece)
                        emit(AiStreamEvent.Delta(piece))
                    }
                    when {
                        overflow -> emit(AiStreamEvent.Failure(AiProvider.ErrorKind.RESPONSE_TOO_LONG))
                        content.isNotBlank() -> emit(AiStreamEvent.Completed(content.toString(), responseModel))
                        sawData && !sawChunk -> emit(AiStreamEvent.Failure(AiProvider.ErrorKind.INVALID_RESPONSE))
                        else -> emit(AiStreamEvent.Failure(AiProvider.ErrorKind.EMPTY_RESPONSE))
                    }
                } else {
                    val rawText = readLimited(reader, MAX_RESPONSE_CHARS)
                        ?: return@use emit(AiStreamEvent.Failure(AiProvider.ErrorKind.RESPONSE_TOO_LONG))
                    val root = parseJsonObject(rawText)
                        ?: return@use emit(AiStreamEvent.Failure(AiProvider.ErrorKind.INVALID_RESPONSE))
                    errorEnvelopeKind(root)?.let { return@use emit(AiStreamEvent.Failure(it)) }
                    val dto = runCatching { json.decodeFromString<ChatResponseDto>(rawText) }.getOrNull()
                        ?: return@use emit(AiStreamEvent.Failure(AiProvider.ErrorKind.INVALID_RESPONSE))
                    val content = dto.choices.firstOrNull()?.message?.content?.trim().orEmpty()
                    if (content.isBlank()) {
                        val kind = when {
                            isModelUnavailable(rawText.lowercase()) -> AiProvider.ErrorKind.MODEL_UNAVAILABLE
                            dto.choices.isEmpty() -> AiProvider.ErrorKind.INVALID_RESPONSE
                            else -> AiProvider.ErrorKind.EMPTY_RESPONSE
                        }
                        emit(AiStreamEvent.Failure(kind))
                    } else {
                        val responseModel = dto.model?.takeIf(String::isNotBlank) ?: config.model
                        emit(AiStreamEvent.Delta(content))
                        emit(AiStreamEvent.Completed(content, responseModel))
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(AiStreamEvent.Failure(AiProvider.ErrorKind.NETWORK))
        } finally {
            connection.disconnect()
        }
    }.flowOn(Dispatchers.IO)

    private sealed interface StreamConnectionResult {
        data class Ready(val connection: HttpURLConnection) : StreamConnectionResult
        data class Failure(val kind: AiProvider.ErrorKind) : StreamConnectionResult
    }

    private suspend fun openStreamConnection(
        config: AiProviderConfig,
        endpoint: URL,
        messages: List<AiChatMessage>,
    ): StreamConnectionResult {
        var includeReasoning = true
        while (true) {
            var connection: HttpURLConnection? = null
            try {
                currentCoroutineContext().ensureActive()
                val payload = json.encodeToString(
                    ChatRequest(
                        model = config.model,
                        messages = messages.map { ChatMessageDto(it.role, it.content) },
                        temperature = 0.2,
                        stream = true,
                        reasoningEffort = if (includeReasoning) DEFAULT_REASONING_EFFORT else null,
                    ),
                )
                connection = endpoint.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.connectTimeout = connectTimeoutMs
                connection.readTimeout = readTimeoutMs
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("Accept", "text/event-stream")
                connection.setRequestProperty("Authorization", "Bearer ${config.apiKey}")
                connection.setRequestProperty("User-Agent", "LossWeight-Android")
                config.sessionId?.takeIf(String::isNotBlank)?.let { sessionId ->
                    connection.setRequestProperty("x-opencode-session", sessionId)
                }
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                currentCoroutineContext().ensureActive()
                val code = connection.responseCode
                if (code !in 200..299) {
                    val errorBody = runCatching {
                        connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { reader -> readLimited(reader, MAX_ERROR_CHARS) }
                    }.getOrNull()
                    connection.disconnect()
                    connection = null
                    if (includeReasoning && isReasoningRejected(code, errorBody)) {
                        includeReasoning = false
                        continue
                    }
                    return StreamConnectionResult.Failure(errorKind(code, errorBody))
                }
                return StreamConnectionResult.Ready(connection)
            } catch (e: CancellationException) {
                connection?.disconnect()
                throw e
            } catch (_: Exception) {
                connection?.disconnect()
                return StreamConnectionResult.Failure(AiProvider.ErrorKind.NETWORK)
            }
        }
    }

    override suspend fun test(config: AiProviderConfig): AiConnectionTestResult =
        when (
            val result = complete(
                config,
                listOf(AiChatMessage("user", "Reply with OK. Do not include anything else.")),
            )
        ) {
            is AiCompletionResult.Success -> AiConnectionTestResult.Success(result.model)
            is AiCompletionResult.Failure -> AiConnectionTestResult.Failure(result.kind)
        }

    private sealed interface RawResult {
        data class Success(val body: String) : RawResult
        data class Failure(
            val kind: AiProvider.ErrorKind,
            val reasoningRejected: Boolean = false,
        ) : RawResult
    }

    private suspend fun request(
        config: AiProviderConfig,
        endpoint: URL,
        method: String,
        body: String?,
    ): RawResult {
        var connection: HttpURLConnection? = null
        return try {
            currentCoroutineContext().ensureActive()
            if (config.apiKey.isBlank()) return RawResult.Failure(AiProvider.ErrorKind.CONFIG)
            connection = endpoint.openConnection() as HttpURLConnection
            connection.requestMethod = method
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            connection.setRequestProperty("User-Agent", "LossWeight-Android")
            config.sessionId?.takeIf(String::isNotBlank)?.let { sessionId ->
                connection.setRequestProperty("x-opencode-session", sessionId)
            }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            currentCoroutineContext().ensureActive()
            val code = connection.responseCode
            if (code !in 200..299) {
                val errorBody = runCatching {
                    connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { reader -> readLimited(reader, MAX_ERROR_CHARS) }
                }.getOrNull()
                return RawResult.Failure(
                    kind = errorKind(code, errorBody),
                    reasoningRejected = isReasoningRejected(code, errorBody),
                )
            }
            val stream = connection.inputStream
            val text = stream.bufferedReader(Charsets.UTF_8).use { reader ->
                readLimited(reader, MAX_RESPONSE_CHARS)
            } ?: return RawResult.Failure(AiProvider.ErrorKind.RESPONSE_TOO_LONG)
            RawResult.Success(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RawResult.Failure(AiProvider.ErrorKind.NETWORK)
        } finally {
            connection?.disconnect()
        }
    }

    private fun errorKind(code: Int, errorBody: String?): AiProvider.ErrorKind {
        val normalized = errorBody.orEmpty().lowercase()
        return when {
            isSubscriptionRequired(normalized) -> AiProvider.ErrorKind.SUBSCRIPTION_REQUIRED
            isModelUnavailable(normalized) -> AiProvider.ErrorKind.MODEL_UNAVAILABLE
            code == 401 || code == 403 -> AiProvider.ErrorKind.AUTH
            code == 408 -> AiProvider.ErrorKind.NETWORK
            code == 404 -> AiProvider.ErrorKind.NOT_FOUND
            code == 429 -> AiProvider.ErrorKind.RATE_LIMIT
            code in 500..599 -> AiProvider.ErrorKind.SERVER
            code == 400 || code == 422 -> AiProvider.ErrorKind.BAD_REQUEST
            else -> AiProvider.ErrorKind.UNKNOWN
        }
    }

    private fun parseJsonObject(raw: String): JsonObject? =
        runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()

    /** 有些服务即使返回 HTTP 200，也会在正文或 SSE 数据里给出错误对象。 */
    private fun errorEnvelopeKind(payload: JsonObject): AiProvider.ErrorKind? {
        val errorNode = payload["error"]
        val type = (payload["type"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        if ((errorNode == null || errorNode is JsonNull) && type != "error") return null
        val normalized = payload.toString().lowercase()
        return when {
            isSubscriptionRequired(normalized) -> AiProvider.ErrorKind.SUBSCRIPTION_REQUIRED
            isModelUnavailable(normalized) -> AiProvider.ErrorKind.MODEL_UNAVAILABLE
            containsAny(normalized, AUTH_ERROR_MARKERS) -> AiProvider.ErrorKind.AUTH
            containsAny(normalized, RATE_LIMIT_ERROR_MARKERS) -> AiProvider.ErrorKind.RATE_LIMIT
            else -> AiProvider.ErrorKind.UNKNOWN
        }
    }

    private fun isSubscriptionRequired(normalized: String): Boolean =
        "entitlementerror" in normalized || "subscription required" in normalized

    private fun isModelUnavailable(normalized: String): Boolean =
        containsAny(normalized, MODEL_UNAVAILABLE_MARKERS) || MODEL_UNAVAILABLE_REGEX.containsMatchIn(normalized)

    private fun containsAny(text: String, markers: List<String>): Boolean = markers.any { it in text }

    private fun isReasoningRejected(code: Int, errorBody: String?): Boolean {
        if (code != 400 && code != 422) return false
        if (errorBody.isNullOrBlank()) return true
        val normalized = errorBody.lowercase()
        return "reasoning_effort" in normalized ||
            "reasoning effort" in normalized ||
            ("reasoning" in normalized && ("unsupported" in normalized || "unknown" in normalized)) ||
            "unsupported parameter" in normalized ||
            "unknown field" in normalized
    }

    private fun readLimited(reader: java.io.Reader, limit: Int): String? {
        val chars = CharArray(4096)
        val out = StringBuilder()
        while (true) {
            val read = reader.read(chars)
            if (read < 0) break
            if (out.length + read > limit) return null
            out.append(chars, 0, read)
        }
        return out.toString()
    }

    private sealed interface LineRead {
        data class Line(val value: String) : LineRead
        data object End : LineRead
        data object TooLong : LineRead
    }

    /** 与 BufferedReader.readLine 一样剥离 CR/LF/CRLF，但单行长度有硬上限，避免 (data:) 超长行撑爆内存。 */
    private class BoundedLineReader(private val reader: java.io.Reader) {
        private val buffer = CharArray(4096)
        private var position = 0
        private var length = 0
        private var skipLineFeed = false

        fun readLine(limit: Int): LineRead {
            val line = StringBuilder()
            while (true) {
                if (position >= length) {
                    length = reader.read(buffer)
                    position = 0
                    if (length < 0) return if (line.isEmpty()) LineRead.End else LineRead.Line(line.toString())
                }
                val char = buffer[position++]
                if (skipLineFeed) {
                    skipLineFeed = false
                    if (char == '\n') continue
                }
                when (char) {
                    '\n' -> return LineRead.Line(line.toString())
                    '\r' -> {
                        if (position < length) {
                            if (buffer[position] == '\n') position++
                        } else {
                            skipLineFeed = true
                        }
                        return LineRead.Line(line.toString())
                    }
                    else -> {
                        if (line.length >= limit) return LineRead.TooLong
                        line.append(char)
                    }
                }
            }
        }
    }

    private fun endpoint(baseUrl: String, suffix: String): URL? {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (uri.userInfo != null || uri.fragment != null || uri.host.isNullOrBlank()) return null
        if (uri.scheme != "https" && !(allowHttpForTests && uri.scheme == "http")) return null
        return runCatching { URL(trimmed + suffix) }.getOrNull()
    }

    @Serializable private data class ModelsDto(val data: List<ModelDto> = emptyList())
    @Serializable private data class ModelDto(val id: String? = null)
    @Serializable private data class ChatMessageDto(val role: String, val content: String)
    @Serializable private data class ChatRequest(
        val model: String,
        val messages: List<ChatMessageDto>,
        val temperature: Double,
        val stream: Boolean? = null,
        @SerialName("reasoning_effort") val reasoningEffort: String? = null,
    )
    @Serializable private data class VisionChatRequest(
        val model: String,
        val messages: List<VisionMessageDto>,
        val temperature: Double,
        @SerialName("reasoning_effort") val reasoningEffort: String? = null,
    )
    @Serializable private data class VisionMessageDto(
        val role: String,
        val content: List<VisionContentPart>,
    )
    @Serializable private data class VisionContentPart(
        val type: String,
        val text: String? = null,
        @SerialName("image_url") val imageUrl: VisionImageUrl? = null,
    )
    @Serializable private data class VisionImageUrl(val url: String)
    @Serializable private data class ChatResponseDto(
        val model: String? = null,
        val choices: List<ChoiceDto> = emptyList(),
    )
    @Serializable private data class ChoiceDto(val message: MessageDto? = null)
    @Serializable private data class MessageDto(val content: String? = null)
    @Serializable private data class StreamChunkDto(
        val model: String? = null,
        val choices: List<StreamChoiceDto> = emptyList(),
    )
    @Serializable private data class StreamChoiceDto(val delta: StreamDeltaDto? = null)
    @Serializable private data class StreamDeltaDto(val content: String? = null)

    private companion object {
        const val MAX_RESPONSE_CHARS = 1_000_000
        const val MAX_ERROR_CHARS = 8_192
        const val MAX_SSE_LINE_CHARS = 1_000_000
        const val DEFAULT_REASONING_EFFORT = "low"

        val MODEL_UNAVAILABLE_REGEX = Regex(
            """(?:\bmodel\b[^\n]{0,120}?\b(?:not found|does not exist|doesn't exist|not exist|not available|unavailable|not supported|unsupported)\b|(?:该|当前|所选的)?模型[^\n]{0,60}?(?:不存在|不可用|未找到|不支持|已下线))""",
        )
        val MODEL_UNAVAILABLE_MARKERS = listOf(
            "model_not_found", "model_not_available", "model_unavailable", "model_not_exist",
            "modelnotfound", "modelnotexist", "invalid_model", "unknown_model",
            "unsupported_model", "model_not_supported",
            "model not found", "model does not exist", "model doesn't exist", "model not exist",
            "no such model", "unknown model", "invalid model", "unsupported model",
            "model not available", "model is not available", "model unavailable", "model is unavailable",
            "model not supported", "model is not supported",
            "no endpoints found for", "no available channel", "no available channels",
            "模型不存在", "模型不可用", "模型未找到", "找不到模型", "模型不支持", "无可用渠道",
        )
        val AUTH_ERROR_MARKERS = listOf(
            "authenticationerror", "permissiondeniederror", "authentication error",
            "invalid_api_key", "invalid api key", "incorrect api key", "unauthorized",
        )
        val RATE_LIMIT_ERROR_MARKERS = listOf(
            "ratelimiterror", "rate_limit", "rate limit", "too many requests",
        )
    }
}
