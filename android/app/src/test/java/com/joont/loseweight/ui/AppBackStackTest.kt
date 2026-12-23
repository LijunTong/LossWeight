package com.joont.loseweight.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBackStackTest {
    @Test
    fun `pop returns one level at a time and keeps the order`() {
        val home = AppBackStack(listOf("home"))
        val history = home.push("me").push("plan").push("review")

        assertEquals("review", history.current)
        assertTrue(history.canGoBack)

        val plan = history.pop()
        assertEquals("plan", plan.current)
        val me = plan.pop()
        assertEquals("me", me.current)
        val root = me.pop()
        assertEquals("home", root.current)
        assertFalse(root.canGoBack)
    }

    @Test
    fun `pop at the root stays on the root`() {
        val root = AppBackStack(listOf("home"))

        assertFalse(root.canGoBack)
        assertEquals(root, root.pop())
    }

    @Test
    fun `pushing the same destination twice backtracks through both visits`() {
        val first = AppBackStack(listOf("home")).push("info").push("me")
        val second = first.push("info")

        assertEquals("info", second.current)
        assertEquals("me", second.pop().current)
        assertEquals("info", second.pop().pop().current)
    }
}
