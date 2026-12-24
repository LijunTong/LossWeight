package com.joont.loseweight.ui

import com.joont.loseweight.domain.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoodEntryRouteTest {
    @Test
    fun groupedAddPreservesEveryMealType() {
        MealType.entries.forEach { meal ->
            assertEquals(meal.name, foodEntryRoute(meal).meal)
        }
    }

    @Test
    fun addWithoutSourceMealKeepsAutomaticPreset() {
        assertNull(foodEntryRoute(null).meal)
    }
}
