package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogTest {
    @Test
    fun catalogKeepsAllFourteenBuiltInTypesAndMetValues() {
        val expected = listOf(
            "walk" to 3.5,
            "brisk_walk" to 4.3,
            "jog" to 7.0,
            "run" to 9.8,
            "cycle" to 6.8,
            "rope" to 11.0,
            "swim" to 6.0,
            "stairs" to 8.8,
            "strength" to 5.0,
            "hiit" to 8.0,
            "badminton" to 5.5,
            "yoga" to 2.5,
            "stretch" to 2.3,
            "other" to 0.0,
        )

        assertEquals(expected, ExerciseCatalog.types.map { it.id to it.met })
        assertEquals("demo-met-3", ExerciseCatalog.VERSION)
        assertEquals("manual-entry-v1", ExerciseCatalog.MANUAL_SOURCE_VERSION)
        assertEquals("有氧", ExerciseCatalog.type("brisk_walk").category)
        assertEquals("舒缓", ExerciseCatalog.type("stretch").category)
        assertEquals("其他", ExerciseCatalog.type("other").category)
        assertTrue(ExerciseCatalog.type("strength").isStrength)
        assertFalse(ExerciseCatalog.type("brisk_walk").isStrength)
    }
}
