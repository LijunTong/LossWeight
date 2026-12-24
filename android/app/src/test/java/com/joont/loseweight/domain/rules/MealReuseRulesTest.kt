package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MealReuseRulesTest {
    private val entries = listOf(
        MealReuseEntry(10, "DINNER", "a", 300.0, "一碗", 1000),
        MealReuseEntry(10, "DINNER", "b", 220.0, "1份", 1001),
        MealReuseEntry(11, "BREAKFAST", "c", 250.0, null, 2000),
        MealReuseEntry(12, "LUNCH", "d", 350.0, "一碗", 3000),
    )

    @Test
    fun latestMealReturnsMostRecentMealWithItsItems() {
        val latest = MealReuseRules.latestMeal(entries)!!
        assertEquals("LUNCH", latest.mealType)
        assertEquals(listOf("d"), latest.items.map { it.foodId })
    }

    @Test
    fun yesterdayReuseReturnsOriginalMealAndBothItemsInOrder() {
        val yesterday = MealReuseRules.latestMealOnDay(entries, 10)!!
        assertEquals("DINNER", yesterday.mealType)
        assertEquals(listOf("a", "b"), yesterday.items.map { it.foodId })
        assertEquals(listOf(300.0, 220.0), yesterday.items.map { it.grams })
        assertEquals(listOf("一碗", "1份"), yesterday.items.map { it.portionLabel })
    }

    @Test
    fun emptyDayHasNothingToReuse() {
        assertNull(MealReuseRules.latestMealOnDay(entries, 9))
        assertNull(MealReuseRules.latestMeal(emptyList()))
    }

    @Test
    fun cancelledOrInvalidSnapshotsAreNeverBroughtIntoMeal() {
        val invalid = listOf(
            MealReuseEntry(20, "DINNER", null, 300.0, null, 1),
            MealReuseEntry(20, "DINNER", "x", 0.0, null, 2),
            MealReuseEntry(20, "DINNER", "y", 250.0, null, 3),
        )
        assertEquals(listOf("y"), MealReuseRules.latestMealOnDay(invalid, 20)!!.items.map { it.foodId })
    }
}
