package com.joont.loseweight.data.ai

import com.joont.loseweight.domain.ai.AiChatMessage
import com.joont.loseweight.domain.ai.AiConnectionTestResult
import com.joont.loseweight.domain.ai.AiCompletionResult
import com.joont.loseweight.domain.ai.AiImageInput
import com.joont.loseweight.domain.ai.AiModelsResult
import com.joont.loseweight.domain.ai.AiProvider
import com.joont.loseweight.domain.ai.AiProviderConfig
import com.joont.loseweight.domain.ai.AiStreamEvent
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

class OpenAiCompatibleProviderTest {
    private lateinit var server: HttpServer
    private var status = 200
    private var body = ""
    private var lastAuthorization = ""
    private var lastBody = ""
    private var lastSession = ""
    private var lastUserAgent = ""
    private var streamBody: String? = null
    private var rejectReasoning = false
    private var chatAttempts = 0
    private var sawReasoningLow = false

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v1/models") { exchange ->
            lastAuthorization = exchange.requestHeaders.getFirst("Authorization").orEmpty()
            respond(exchange)
        }
        server.createContext("/v1/chat/completions") { exchange ->
            handleChat(exchange)
        }
        server.createContext("/go/v1/models") { exchange ->
            lastAuthorization = exchange.requestHeaders.getFirst("Authorization").orEmpty()
            lastSession = exchange.requestHeaders.getFirst("x-opencode-session").orEmpty()
            lastUserAgent = exchange.requestHeaders.getFirst("User-Agent").orEmpty()
            respond(exchange)
        }
        server.createContext("/go/openai/v1/chat/completions") { exchange ->
            handleChat(exchange)
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `生产环境拒绝 HTTP 和用户信息 URL`() = runBlocking {
        val provider = OpenAiCompatibleProvider()
        val config = AiProviderConfig("http://example.com/v1", "model", "key")
        assertEquals(AiModelsResult.Failure(AiProvider.ErrorKind.CONFIG), provider.listModels(config))
        val userInfo = AiProviderConfig("https://user:pass@example.com/v1", "model", "key")
        assertEquals(AiCompletionResult.Failure(AiProvider.ErrorKind.CONFIG), provider.complete(userInfo, emptyList()))
    }

    @Test
    fun `模型列表携带认证头并解析名称`() = runBlocking {
        body = """{"data":[{"id":"model-a"},{"id":"model-b"}]}"""
        val result = provider().listModels(config()) as AiModelsResult.Success
        assertEquals(listOf("model-a", "model-b"), result.models)
        assertEquals("Bearer test-key", lastAuthorization)
    }

    @Test
    fun `聊天请求返回文本且不重试`() = runBlocking {
        body = """{"choices":[{"message":{"content":"{\"kind\":\"ANSWER\",\"text\":\"ok\"}"}}]}"""
        val result = provider().complete(config(), listOf(AiChatMessage("user", "你好")))
        val success = result as AiCompletionResult.Success
        assertTrue(success.content.contains("ANSWER"))
        assertTrue(lastBody.contains("\"model\":\"model-a\""))
        assertTrue(lastBody.contains("\"reasoning_effort\":\"low\""))
    }

    @Test
    fun `照片请求只携带本次图片数据并走非流式返回`() = runBlocking {
        body = """{"choices":[{"message":{"content":"{\"kind\":\"ANSWER\",\"text\":\"看不太清。\"}"}}]}"""

        val result = provider().completeWithImage(
            config(),
            prompt = "只识别这张照片，不要读取历史聊天。",
            image = AiImageInput("image/jpeg", "AAAA"),
        )

        assertTrue(result is AiCompletionResult.Success)
        assertTrue(lastBody.contains("\"type\":\"image_url\""))
        assertTrue(lastBody.contains("\"url\":\"data:image/jpeg;base64,AAAA\""))
        assertTrue(lastBody.contains("只识别这张照片"))
        assertTrue(!lastBody.contains("体重") && !lastBody.contains("历史摘要"))
        assertTrue(!lastBody.contains("\"stream\":true"))
    }

    @Test
    fun `流式聊天按 SSE 增量返回并最终完成`() = runBlocking {
        streamBody = listOf(
            """data: {"model":"model-a","choices":[{"delta":{"content":"你好"}}]}""",
            """data: {"model":"model-a","choices":[{"delta":{"content":"，今天"}}]}""",
            """data: {"model":"model-a","choices":[{"delta":{"content":"也要好好吃饭"}}]}""",
            "data: [DONE]",
            "",
        ).joinToString("\n")
        val events = provider().stream(config(), listOf(AiChatMessage("user", "你好"))).toList()
        assertEquals(
            listOf("你好", "，今天", "也要好好吃饭"),
            events.filterIsInstance<AiStreamEvent.Delta>().map { it.text },
        )
        assertEquals(
            AiStreamEvent.Completed("你好，今天也要好好吃饭", "model-a"),
            events.last(),
        )
        assertTrue(lastBody.contains("\"stream\":true"))
        assertTrue(lastBody.contains("\"reasoning_effort\":\"low\""))
    }

    @Test
    fun `超长 SSE 单行按响应过长拒绝且不产生完成事件`() = runBlocking {
        streamBody = "data: " + "x".repeat(1_000_001) + "\ndata: [DONE]\n\n"

        val events = provider().stream(config(), listOf(AiChatMessage("user", "你好"))).toList()

        assertEquals(listOf(AiStreamEvent.Failure(AiProvider.ErrorKind.RESPONSE_TOO_LONG)), events)
    }

    @Test
    fun `SSE 行以 CRLF 分隔并忽略完成后的空行`() = runBlocking {
        streamBody = listOf(
            """data: {"model":"model-a","choices":[{"delta":{"content":"ok"}}]}""",
            "data: [DONE]",
            "",
        ).joinToString("\r\n")

        val events = provider().stream(config(), listOf(AiChatMessage("user", "你好"))).toList()

        assertEquals(AiStreamEvent.Completed("ok", "model-a"), events.last())
    }

    @Test
    fun `服务商不支持思考强度时自动去掉字段重试`() = runBlocking {
        rejectReasoning = true
        body = """{"choices":[{"message":{"content":"ok"}}]}"""

        val result = provider().complete(config(), listOf(AiChatMessage("user", "你好")))

        assertTrue(result is AiCompletionResult.Success)
        assertTrue(sawReasoningLow)
        assertEquals(2, chatAttempts)
        assertTrue(!lastBody.contains("\"reasoning_effort\""))
    }

    @Test
    fun `流式请求同样兼容不支持思考强度的服务商`() = runBlocking {
        rejectReasoning = true
        streamBody = listOf(
            """data: {"model":"model-a","choices":[{"delta":{"content":"ok"}}]}""",
            "data: [DONE]",
            "",
        ).joinToString("\n")

        val events = provider().stream(config(), listOf(AiChatMessage("user", "你好"))).toList()

        assertTrue(events.last() is AiStreamEvent.Completed)
        assertTrue(sawReasoningLow)
        assertEquals(2, chatAttempts)
        assertTrue(!lastBody.contains("\"reasoning_effort\""))
    }

    @Test
    fun `固定连接测试不携带健康上下文`() = runBlocking {
        body = """{"choices":[{"message":{"content":"OK"}}]}"""
        val result = provider().test(config())
        assertEquals(AiConnectionTestResult.Success("model-a"), result)
        assertTrue(lastBody.contains("Reply with OK"))
        assertTrue(!lastBody.contains("体重") && !lastBody.contains("kcal"))
    }

    @Test
    fun `OpenCode Go 使用独立模型地址与稳定会话头`() = runBlocking {
        val config = AiProviderConfig(
            baseUrl = "http://127.0.0.1:${server.address.port}/go/openai/v1",
            model = "model-a",
            apiKey = "test-key",
            modelsBaseUrl = "http://127.0.0.1:${server.address.port}/go/v1",
            sessionId = "ses_test",
        )
        body = """{"data":[{"id":"model-a"}]}"""
        assertTrue(provider().listModels(config) is AiModelsResult.Success)
        assertEquals("ses_test", lastSession)
        assertEquals("LossWeight-Android", lastUserAgent)

        body = """{"choices":[{"message":{"content":"{\"kind\":\"ANSWER\",\"text\":\"ok\"}"}}]}"""
        assertTrue(provider().complete(config, listOf(AiChatMessage("user", "你好"))) is AiCompletionResult.Success)
        assertEquals("ses_test", lastSession)
    }

    @Test
    fun `订阅权益错误与普通认证错误分开提示`() = runBlocking {
        status = 403
        body = """{"type":"error","error":{"type":"EntitlementError","message":"OpenCode Go subscription required."}}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.SUBSCRIPTION_REQUIRED),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
    }

    @Test
    fun `认证与限流和服务器错误映射稳定`() = runBlocking {
        status = 401; body = "{}"
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.AUTH),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
        status = 429; body = "{}"
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.RATE_LIMIT),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
        status = 500; body = "{}"
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.SERVER),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
    }

    @Test
    fun `模型不可用错误不被归类为响应格式错误`() = runBlocking {
        status = 400
        body = """{"error":{"message":"The model `missing-model` does not exist or you do not have access to it.","type":"invalid_request_error","code":"model_not_found"}}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )

        body = """{"error":{"message":"模型不存在或当前账号无权使用。"}}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )

        body = """{"error":{"message":"当前模型 gpt-4 不存在，请更换后重试。"}}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
    }

    @Test
    fun `普通请求参数错误不再显示为响应格式错误`() = runBlocking {
        status = 400
        body = """{"error":{"message":"Invalid value for 'temperature'.","type":"invalid_request_error"}}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.BAD_REQUEST),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
    }

    @Test
    fun `找不到模型与找不到接口分开归类`() = runBlocking {
        status = 404
        body = """{"error":{"message":"The model `missing-model` does not exist","code":"model_not_found"}}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )

        body = """{"error":{"message":"Not Found"}}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.NOT_FOUND),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
    }

    @Test
    fun `无法明确归类的失败使用通用错误`() = runBlocking {
        status = 409
        body = """{"error":{"message":"Conflicting request state"}}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.UNKNOWN),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
    }

    @Test
    fun `HTTP 200 的错误对象也按错误类型归类`() = runBlocking {
        status = 200
        body = """{"error":{"message":"The model `missing-model` does not exist","code":"model_not_found"}}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )

        body = """{"error":{"message":"Something went wrong"}}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.UNKNOWN),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
    }

    @Test
    fun `HTTP 200 的模型不存在文本也能归类`() = runBlocking {
        status = 200
        body = """{"code":20012,"message":"Model does not exist.","data":null}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
    }

    @Test
    fun `模型列表中的模型不可用错误按错误类型返回`() = runBlocking {
        status = 400
        body = """{"error":{"message":"The requested model is not available.","code":"model_not_available"}}"""
        assertEquals(
            AiModelsResult.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE),
            provider().listModels(config()),
        )

        status = 200
        body = """{"error":{"message":"The requested model is not available.","code":"model_not_available"}}"""
        assertEquals(
            AiModelsResult.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE),
            provider().listModels(config()),
        )
    }

    @Test
    fun `SSE 中的订阅权益错误立即失败且不产生完成事件`() = runBlocking {
        streamBody = listOf(
            """data: {"type":"error","error":{"type":"EntitlementError","message":"OpenCode Go subscription required."}}""",
            "",
        ).joinToString("\n")

        val events = provider().stream(config(), listOf(AiChatMessage("user", "你好"))).toList()

        assertEquals(
            listOf(AiStreamEvent.Failure(AiProvider.ErrorKind.SUBSCRIPTION_REQUIRED)),
            events,
        )
    }

    @Test
    fun `SSE 中的模型不可用错误不被归类为响应格式错误`() = runBlocking {
        streamBody = listOf(
            """data: {"type":"error","error":{"type":"ModelError","message":"The model `missing-model` does not exist","code":"model_not_found"}}""",
            "",
        ).joinToString("\n")

        val events = provider().stream(config(), listOf(AiChatMessage("user", "你好"))).toList()

        assertEquals(
            listOf(AiStreamEvent.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE)),
            events,
        )
    }

    @Test
    fun `SSE 中无法归类的错误使用通用错误`() = runBlocking {
        streamBody = listOf(
            """data: {"type":"error","error":{"message":"upstream failed unexpectedly"}}""",
            "",
        ).joinToString("\n")

        val events = provider().stream(config(), listOf(AiChatMessage("user", "你好"))).toList()

        assertEquals(listOf(AiStreamEvent.Failure(AiProvider.ErrorKind.UNKNOWN)), events)
    }

    @Test
    fun `非流式响应中的错误对象按错误类型归类`() = runBlocking {
        body = """{"error":{"message":"The model `missing-model` does not exist","code":"model_not_found"}}"""

        val events = provider().stream(config(), listOf(AiChatMessage("user", "你好"))).toList()

        assertEquals(
            listOf(AiStreamEvent.Failure(AiProvider.ErrorKind.MODEL_UNAVAILABLE)),
            events,
        )
    }

    @Test
    fun `空白回复与真正的格式错误分开归类`() = runBlocking {
        body = """{"choices":[{"message":{"content":"   "}}]}"""
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.EMPTY_RESPONSE),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )

        body = "not json"
        assertEquals(
            AiCompletionResult.Failure(AiProvider.ErrorKind.INVALID_RESPONSE),
            provider().complete(config(), listOf(AiChatMessage("user", "x"))),
        )
    }

    @Test
    fun `流式回复为空与格式错误分开归类`() = runBlocking {
        streamBody = "data: [DONE]\n\n"
        assertEquals(
            listOf(AiStreamEvent.Failure(AiProvider.ErrorKind.EMPTY_RESPONSE)),
            provider().stream(config(), listOf(AiChatMessage("user", "你好"))).toList(),
        )

        streamBody = "data: {not-json}\n\n"
        assertEquals(
            listOf(AiStreamEvent.Failure(AiProvider.ErrorKind.INVALID_RESPONSE)),
            provider().stream(config(), listOf(AiChatMessage("user", "你好"))).toList(),
        )
    }

    private fun provider() = OpenAiCompatibleProvider(allowHttpForTests = true)
    private fun config() = AiProviderConfig("http://127.0.0.1:${server.address.port}/v1", "model-a", "test-key")

    private fun handleChat(exchange: com.sun.net.httpserver.HttpExchange) {
        lastAuthorization = exchange.requestHeaders.getFirst("Authorization").orEmpty()
        lastSession = exchange.requestHeaders.getFirst("x-opencode-session").orEmpty()
        lastUserAgent = exchange.requestHeaders.getFirst("User-Agent").orEmpty()
        lastBody = exchange.requestBody.bufferedReader().use { it.readText() }
        chatAttempts++
        if (lastBody.contains("\"reasoning_effort\":\"low\"")) sawReasoningLow = true
        if (rejectReasoning && lastBody.contains("\"reasoning_effort\"")) {
            val bytes = """{"error":{"message":"Unsupported parameter: reasoning_effort"}}""".toByteArray()
            exchange.sendResponseHeaders(400, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
            return
        }
        respond(exchange)
    }

    private fun respond(exchange: com.sun.net.httpserver.HttpExchange) {
        val response = streamBody ?: body
        if (streamBody != null) exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
        val bytes = response.toByteArray()
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}
