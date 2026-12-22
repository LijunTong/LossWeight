package com.joont.loseweight.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExitBackGuardTest {
    @Test
    fun `首次返回只记录不退出`() {
        val guard = ExitBackGuard()

        assertFalse(guard.onBack(1_000))
    }

    @Test
    fun `窗口内第二次返回退出`() {
        val guard = ExitBackGuard()

        assertFalse(guard.onBack(1_000))
        assertTrue(guard.onBack(3_000))
    }

    @Test
    fun `超过窗口重新计数`() {
        val guard = ExitBackGuard()

        assertFalse(guard.onBack(1_000))
        assertFalse(guard.onBack(3_001))
        assertTrue(guard.onBack(4_500))
    }

    @Test
    fun `退出判定后再次返回需要重新两次`() {
        val guard = ExitBackGuard()

        assertFalse(guard.onBack(1_000))
        assertTrue(guard.onBack(2_000))
        assertFalse(guard.onBack(2_100))
        assertTrue(guard.onBack(2_900))
    }

    @Test
    fun `离开主页面后重新计数`() {
        val guard = ExitBackGuard()

        assertFalse(guard.onBack(1_000))
        guard.reset()
        assertFalse(guard.onBack(1_200))
        assertTrue(guard.onBack(1_800))
    }
}
