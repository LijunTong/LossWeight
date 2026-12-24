package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiErrorMessagesTest {
    @Test
    fun `模型不可用给出换模型提示而不是格式错误`() {
        val message = aiErrorMessageFor(AiProvider.ErrorKind.MODEL_UNAVAILABLE)

        assertTrue(message.contains("模型"))
        assertTrue(message.contains("换一个模型"))
        assertNotEquals(aiErrorMessageFor(AiProvider.ErrorKind.INVALID_RESPONSE), message)
    }

    @Test
    fun `只有格式无法识别时才使用格式提示`() {
        val formatMessage = aiErrorMessageFor(AiProvider.ErrorKind.INVALID_RESPONSE)

        assertTrue(formatMessage.contains("格式"))
        AiProvider.ErrorKind.entries
            .filter { it != AiProvider.ErrorKind.INVALID_RESPONSE }
            .forEach { kind ->
                assertNotEquals(kind.name, formatMessage, aiErrorMessageFor(kind))
            }
    }

    @Test
    fun `无法归类的错误给出不指向具体原因的通用提示`() {
        val message = aiErrorMessageFor(AiProvider.ErrorKind.UNKNOWN)

        assertTrue(message.isNotBlank())
        assertFalse(message.contains("格式"))
        assertFalse(message.contains("Key"))
        assertFalse(message.contains("网络"))
        assertFalse(message.contains("限流"))
        assertNotEquals(aiErrorMessageFor(AiProvider.ErrorKind.INVALID_RESPONSE), message)
    }

    @Test
    fun `需要用户改配置的错误不提供原样重试`() {
        assertFalse(aiErrorCanRetry(AiProvider.ErrorKind.MODEL_UNAVAILABLE))
        assertFalse(aiErrorCanRetry(AiProvider.ErrorKind.BAD_REQUEST))
        assertFalse(aiErrorCanRetry(AiProvider.ErrorKind.RESPONSE_TOO_LONG))
        assertTrue(aiErrorCanRetry(AiProvider.ErrorKind.EMPTY_RESPONSE))
        assertTrue(aiErrorCanRetry(AiProvider.ErrorKind.UNKNOWN))
    }
}
