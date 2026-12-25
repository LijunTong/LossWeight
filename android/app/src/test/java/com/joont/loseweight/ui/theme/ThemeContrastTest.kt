package com.joont.loseweight.ui.theme

import androidx.compose.ui.graphics.Color
import com.joont.loseweight.data.ThemePalette
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ThemeContrastTest {
    private val palettes = ThemePalette.presets

    @Test fun readableTextAndControlsMeetContrastForEveryTheme() {
        for (palette in palettes) {
            for (dark in listOf(false, true)) {
                val c = lwColors(palette, dark)
                val mode = if (dark) "dark" else "light"
                assertContrast("$palette-$mode ink/bg", c.ink, c.bg, 7.0)
                assertContrast("$palette-$mode inkSoft/paper", c.inkSoft, c.paper, 4.5)
                assertContrast("$palette-$mode muted/bg", c.muted, c.bg, 4.5)
                assertContrast("$palette-$mode accent/paper", c.accent, c.paper, 4.5)
                assertContrast("$palette-$mode onAccent/accent", c.onAccent, c.accent, 4.5)
                assertContrast("$palette-$mode accent/accentSoft", c.accent, c.accentSoft, 4.5)
                assertContrast("$palette-$mode accent/surfaceSoft", c.accent, c.surfaceSoft, 4.5)
                assertContrast("$palette-$mode onBrand/brandSurface", c.onBrand, c.brandSurface, 4.5)
                assertContrast("$palette-$mode success/paper", c.success, c.paper, 4.5)
                assertContrast("$palette-$mode success/successSoft", c.success, c.successSoft, 4.5)
                assertContrast("$palette-$mode warning/paper", c.warning, c.paper, 4.5)
                assertContrast("$palette-$mode warning/warningSoft", c.warning, c.warningSoft, 4.5)
                assertContrast("$palette-$mode danger/paper", c.danger, c.paper, 4.5)
                assertContrast("$palette-$mode danger/dangerSoft", c.danger, c.dangerSoft, 4.5)
                assertContrast("$palette-$mode infoInk/infoSoft", c.infoInk, c.infoSoft, 4.5)
                assertContrast("$palette-$mode warmInk/warmSoft", c.warmInk, c.warmSoft, 4.5)
            }
        }
    }

    @Test fun customAccentSeedsKeepReadableTextAndControlsInBothModes() {
        val seeds = mutableListOf(ThemePalette.DEFAULT_CUSTOM_ARGB, 0x000000, 0xFFFFFF, 0x808080, 0xFF8000)
        for (r in 0..255 step 51) {
            for (g in 0..255 step 51) {
                for (b in 0..255 step 51) seeds += (r shl 16) or (g shl 8) or b
            }
        }
        for (seed in seeds) {
            for (dark in listOf(false, true)) {
                val c = lwColors(ThemePalette.encodeCustom(seed), dark)
                val mode = if (dark) "dark" else "light"
                val label = "#${seed.toString(16).uppercase().padStart(6, '0')}-$mode"
                assertContrast("$label ink/bg", c.ink, c.bg, 7.0)
                assertContrast("$label accent/paper", c.accent, c.paper, 4.5)
                assertContrast("$label onAccent/accent", c.onAccent, c.accent, 4.5)
                assertContrast("$label accent/accentSoft", c.accent, c.accentSoft, 4.5)
                assertContrast("$label accent/surfaceSoft", c.accent, c.surfaceSoft, 4.5)
                assertContrast("$label onBrand/brandSurface", c.onBrand, c.brandSurface, 4.5)
            }
        }
    }

    private fun assertContrast(label: String, foreground: Color, background: Color, minimum: Double) {
        val actual = contrast(foreground, background)
        assertTrue("$label contrast ${"%.2f".format(actual)} < $minimum", actual >= minimum)
    }

    private fun contrast(foreground: Color, background: Color): Double {
        val first = luminance(foreground)
        val second = luminance(background)
        val lighter = maxOf(first, second)
        val darker = minOf(first, second)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val v = value.toDouble()
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
}
