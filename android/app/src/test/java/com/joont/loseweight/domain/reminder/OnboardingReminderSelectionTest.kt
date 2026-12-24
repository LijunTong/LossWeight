package com.joont.loseweight.domain.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingReminderSelectionTest {
    @Test
    fun `推荐项是全部提醒的子集且不替用户开启腰围与周回顾`() {
        assertTrue(OnboardingReminderSelection.recommended.isNotEmpty())
        assertTrue(OnboardingReminderSelection.allKinds.containsAll(OnboardingReminderSelection.recommended))
        assertEquals(setOf("BREAKFAST", "LUNCH", "DINNER", "WATER"), OnboardingReminderSelection.recommended)
    }

    @Test
    fun `勾选只改变一项且忽略未知类别`() {
        val selected = OnboardingReminderSelection.toggle(OnboardingReminderSelection.recommended, "WEIGHT")
        assertTrue("WEIGHT" in selected)
        assertTrue("BREAKFAST" in selected)
        val removed = OnboardingReminderSelection.toggle(selected, "WEIGHT")
        assertEquals(OnboardingReminderSelection.recommended, removed)
        assertEquals(removed, OnboardingReminderSelection.toggle(removed, "UNKNOWN"))
    }

    @Test
    fun `拒绝权限后不会启用任何提醒`() {
        val selected = OnboardingReminderSelection.recommended + "WEIGHT"
        assertEquals(emptySet<String>(), OnboardingReminderSelection.enabledAfterPermission(selected, notificationGranted = false))
        assertEquals(selected, OnboardingReminderSelection.enabledAfterPermission(selected + "UNKNOWN", notificationGranted = true))
    }
}
