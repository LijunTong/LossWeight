package com.joont.loseweight.ui

import com.joont.loseweight.data.local.PlanEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PlanSelectionTest {
    private val today = LocalDate.of(2026, 12, 18)
    private val day = today.toEpochDay()

    private fun plan(
        id: String,
        status: String,
        effectiveFrom: Long,
        targetKcal: Int,
        createdAt: Long = 1L,
        updatedAt: Long = createdAt,
    ) = PlanEntity(
        id = id,
        status = status,
        startEpochDay = day - 10,
        durationWeeks = 12,
        bmrKcal = 1400.0,
        tdeeKcal = 1900.0,
        deficitKcal = 140.0,
        targetKcal = targetKcal,
        proteinG = 100,
        fatG = 50,
        carbsG = 180,
        formulaVersion = "v1",
        parentPlanId = null,
        createdAtMillis = createdAt,
        updatedAtMillis = updatedAt,
        effectiveFromEpochDay = effectiveFrom,
    )

    @Test
    fun `新计划明天生效也用于今天 旧计划不造成空窗`() {
        val old = plan("old", "SUPERSEDED", day, 1700)
        val next = plan("next", "ACTIVE", day + 1, 1750, createdAt = 2L)
        val state = AppUiState(today = today, plans = listOf(old, next))
        assertEquals("next", state.planFor()?.id)
        assertEquals(1750, state.planFor()?.targetKcal)
    }

    @Test
    fun `没有ACTIVE计划时返回null`() {
        val old = plan("old", "SUPERSEDED", day, 1700)
        val state = AppUiState(today = today, plans = listOf(old))
        assertNull(state.planFor())
    }

    @Test
    fun `多个ACTIVE时取最新生效日`() {
        val earlier = plan("earlier", "ACTIVE", day - 3, 1800, createdAt = 1L)
        val later = plan("later", "ACTIVE", day + 1, 1760, createdAt = 2L)
        val state = AppUiState(today = today, plans = listOf(later, earlier))
        assertEquals("later", state.planFor()?.id)
    }
}
