package com.joont.loseweight.ui

import com.joont.loseweight.data.local.UserProfileEntity
import com.joont.loseweight.domain.model.ActivityLevel
import com.joont.loseweight.domain.model.EnergySex
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileEditChangesTest {
    private val profile = UserProfileEntity(
        ageYears = 31,
        heightCm = 165.0,
        sexForEnergy = EnergySex.FEMALE.name,
        activityLevel = ActivityLevel.LIGHT.name,
        startWeightKg = 70.0,
        currentWeightGoalKg = 60.0,
        updatedAtMillis = 1,
    )

    private fun changed(
        age: String = "31",
        height: String = "165",
        weight: String = "68.5",
        goal: String = "60",
        sex: EnergySex? = EnergySex.FEMALE,
        activity: ActivityLevel = ActivityLevel.LIGHT,
    ) = profileEditHasChanges(
        profile = profile,
        initialWeightKg = 68.5,
        initialSex = EnergySex.FEMALE,
        age = age,
        height = height,
        weight = weight,
        goal = goal,
        sex = sex,
        activity = activity,
        initialActivity = ActivityLevel.LIGHT,
    )

    @Test
    fun `进入档案未修改时不触发预算重算`() {
        assertFalse(changed())
        assertFalse(changed(height = "165.0", weight = "68.50", goal = "60.0"))
    }

    @Test
    fun `任一有效字段变化或清空字段都会进入重算流程`() {
        assertTrue(changed(age = "32"))
        assertTrue(changed(weight = "68.6"))
        assertTrue(changed(sex = EnergySex.MALE))
        assertTrue(changed(activity = ActivityLevel.MODERATE))
        assertTrue(changed(height = ""))
    }
}
