package com.joont.loseweight.domain.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckPolicyTest {
    @Test
    fun `首次自动检查允许执行`() {
        assertTrue(UpdateCheckPolicy.shouldCheck(lastStartedAtMillis = null, nowMillis = 1_000L, force = false))
    }

    @Test
    fun `十分钟内自动检查会被节流`() {
        assertFalse(
            UpdateCheckPolicy.shouldCheck(
                lastStartedAtMillis = 1_000L,
                nowMillis = 1_000L + UpdateCheckPolicy.AUTO_CHECK_INTERVAL_MS - 1,
                force = false,
            ),
        )
    }

    @Test
    fun `达到间隔后允许再次自动检查`() {
        assertTrue(
            UpdateCheckPolicy.shouldCheck(
                lastStartedAtMillis = 1_000L,
                nowMillis = 1_000L + UpdateCheckPolicy.AUTO_CHECK_INTERVAL_MS,
                force = false,
            ),
        )
    }

    @Test
    fun `手动检查不受节流限制`() {
        assertTrue(UpdateCheckPolicy.shouldCheck(lastStartedAtMillis = 1_000L, nowMillis = 1_001L, force = true))
    }
}
