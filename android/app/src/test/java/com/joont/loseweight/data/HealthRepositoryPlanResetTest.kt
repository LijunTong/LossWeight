package com.joont.loseweight.data

import com.joont.loseweight.data.local.UserProfileEntity
import com.joont.loseweight.domain.model.ActivityLevel
import com.joont.loseweight.domain.model.EnergySex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HealthRepositoryPlanResetTest {
    private val profile = UserProfileEntity(
        ageYears = 31,
        heightCm = 165.0,
        sexForEnergy = EnergySex.FEMALE.name,
        activityLevel = ActivityLevel.LIGHT.name,
        startWeightKg = 70.0,
        currentWeightGoalKg = 60.0,
        updatedAtMillis = 1,
    )

    @Test
    fun `重置计划优先使用最新体重并保留档案目标`() {
        val input = planInputForReset(profile, latestWeightKg = 67.5)!!

        assertEquals(31, input.age)
        assertEquals(165.0, input.heightCm, 0.0)
        assertEquals(67.5, input.weightKg, 0.0)
        assertEquals(60.0, input.goalWeightKg, 0.0)
        assertEquals(EnergySex.FEMALE, input.sex)
        assertEquals(ActivityLevel.LIGHT, input.activity)
    }

    @Test
    fun `没有体重记录时回退到档案起点并拒绝损坏枚举`() {
        assertEquals(70.0, planInputForReset(profile, null)!!.weightKg, 0.0)
        assertNull(planInputForReset(profile.copy(sexForEnergy = "BROKEN"), 67.5))
        assertNull(planInputForReset(profile.copy(activityLevel = "BROKEN"), 67.5))
    }
}
