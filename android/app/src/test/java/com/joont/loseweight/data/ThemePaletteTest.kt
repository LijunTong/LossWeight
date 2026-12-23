package com.joont.loseweight.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePaletteTest {
    @Test fun everyPresetAndCustomColorSurvivesSanitize() {
        for (preset in ThemePalette.presets) assertEquals(preset, ThemePalette.sanitize(preset))
        assertEquals("CUSTOM_5C6BC0", ThemePalette.encodeCustom(ThemePalette.DEFAULT_CUSTOM_ARGB))
        assertEquals("CUSTOM_5C6BC0", ThemePalette.sanitize("CUSTOM_5c6bc0"))
        assertEquals(0x5C6BC0, ThemePalette.customArgb("CUSTOM_5C6BC0"))
        assertEquals(ThemePalette.DEFAULT_CUSTOM_ARGB, ThemePalette.customArgb(ThemePalette.defaultCustom))
    }

    @Test fun malformedOrUnknownPaletteFallsBackToAmber() {
        for (value in listOf(null, "", "UNKNOWN", "CUSTOM_", "CUSTOM_12345", "CUSTOM_1234567", "CUSTOM_GGGGGG", "custom_5c6bc0")) {
            assertEquals(ThemePalette.AMBER, ThemePalette.sanitize(value))
            assertNull(ThemePalette.customArgb(value))
            assertFalse(ThemePalette.isCustom(ThemePalette.sanitize(value)))
        }
        assertEquals("CUSTOM_000000", ThemePalette.encodeCustom(0))
        assertEquals("CUSTOM_FFFFFF", ThemePalette.encodeCustom(-1))
    }

    @Test fun labelsDescribeEveryPalette() {
        assertEquals("琥珀", ThemePalette.label(ThemePalette.AMBER))
        assertEquals("陶土", ThemePalette.label(ThemePalette.CLAY))
        assertEquals("青绿", ThemePalette.label(ThemePalette.TEAL))
        assertEquals("鼠尾草", ThemePalette.label(ThemePalette.SAGE))
        assertEquals("海盐蓝", ThemePalette.label(ThemePalette.OCEAN))
        assertEquals("葡萄紫", ThemePalette.label(ThemePalette.GRAPE))
        assertEquals("莓果粉", ThemePalette.label(ThemePalette.BERRY))
        assertEquals("松针绿", ThemePalette.label(ThemePalette.PINE))
        assertEquals("自定义", ThemePalette.label(ThemePalette.encodeCustom(0x123456)))
        assertTrue(ThemePalette.isCustom(ThemePalette.encodeCustom(0x123456)))
    }
}
