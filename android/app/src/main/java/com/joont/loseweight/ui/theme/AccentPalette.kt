package com.joont.loseweight.ui.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** 自定义主色派生出的强调色角色，其余中性色、状态色和营养色沿用同一套基准。 */
internal data class AccentRoles(
    val accent: Int,
    val accentDeep: Int,
    val onAccent: Int,
    val accentSoft: Int,
    val brandSurface: Int,
    val onBrand: Int,
)

internal data class AccentSeedHsl(val hue: Float, val saturation: Float, val lightness: Float)

private data class Rgb(val red: Float, val green: Float, val blue: Float) {
    fun toArgb(): Int {
        val r = (red * 255f).roundToInt().coerceIn(0, 255)
        val g = (green * 255f).roundToInt().coerceIn(0, 255)
        val b = (blue * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun toHsl(): AccentSeedHsl {
        val high = max(red, max(green, blue))
        val low = min(red, min(green, blue))
        val lightness = (high + low) / 2f
        val delta = high - low
        if (delta == 0f) return AccentSeedHsl(0f, 0f, lightness)
        val saturation = delta / (1f - abs(2f * lightness - 1f))
        val hue = when (high) {
            red -> ((green - blue) / delta + if (green < blue) 6f else 0f) / 6f
            green -> ((blue - red) / delta + 2f) / 6f
            else -> ((red - green) / delta + 4f) / 6f
        }
        return AccentSeedHsl(hue, saturation.coerceIn(0f, 1f), lightness)
    }
}

private val White = Rgb(1f, 1f, 1f)
private val DarkPaper = Rgb(0x17 / 255f, 0x1B / 255f, 0x19 / 255f)
private val DarkInk = Rgb(0x17 / 255f, 0x11 / 255f, 0x0B / 255f)
private const val TEXT_CONTRAST_TARGET = 5.05f
private const val SOFT_CONTRAST_TARGET = 4.65f

private val LightNeutralAccentRoles = AccentRoles(
    accent = 0xFF4A4A4A.toInt(),
    accentDeep = 0xFF323232.toInt(),
    onAccent = 0xFFFFFFFF.toInt(),
    accentSoft = 0xFFF0F0F0.toInt(),
    brandSurface = 0xFF4A4A4A.toInt(),
    onBrand = 0xFFFFFFFF.toInt(),
)

private val DarkNeutralAccentRoles = AccentRoles(
    accent = 0xFFBDBDBD.toInt(),
    accentDeep = 0xFF9C9C9C.toInt(),
    onAccent = 0xFF141414.toInt(),
    accentSoft = 0xFF252525.toInt(),
    brandSurface = 0xFFBDBDBD.toInt(),
    onBrand = 0xFF141414.toInt(),
)

internal fun customAccentRoles(seedArgb: Int, dark: Boolean): AccentRoles {
    val seed = Rgb(
        ((seedArgb shr 16) and 0xFF) / 255f,
        ((seedArgb shr 8) and 0xFF) / 255f,
        (seedArgb and 0xFF) / 255f,
    ).toHsl()
    if (seed.saturation < 0.08f) return if (dark) DarkNeutralAccentRoles else LightNeutralAccentRoles
    val saturation = max(seed.saturation, 0.22f)
    return if (dark) darkRoles(seed.hue, saturation, seed.lightness) else lightRoles(seed.hue, saturation, seed.lightness)
}

private fun lightRoles(hue: Float, saturation: Float, seedLightness: Float): AccentRoles {
    var lightness = min(seedLightness, 0.42f)
    var accent = hslRgb(hue, saturation, lightness)
    while (contrast(accent, White) < TEXT_CONTRAST_TARGET && lightness > 0f) {
        lightness = max(0f, lightness - 0.005f)
        accent = hslRgb(hue, saturation, lightness)
    }
    val deep = hslRgb(hue, saturation, max(0f, lightness - 0.07f))
    var mixWhite = 0.88f
    var soft = mix(accent, White, mixWhite)
    while (contrast(accent, soft) < SOFT_CONTRAST_TARGET && mixWhite < 1f) {
        mixWhite = min(1f, mixWhite + 0.01f)
        soft = mix(accent, White, mixWhite)
    }
    val accentArgb = accent.toArgb()
    val deepArgb = deep.toArgb()
    val softArgb = soft.toArgb()
    val onWhite = 0xFFFFFFFF.toInt()
    return AccentRoles(
        accent = accentArgb,
        accentDeep = deepArgb,
        onAccent = onWhite,
        accentSoft = softArgb,
        brandSurface = accentArgb,
        onBrand = onWhite,
    )
}

private fun darkRoles(hue: Float, saturation: Float, seedLightness: Float): AccentRoles {
    var lightness = max(seedLightness, 0.55f)
    var accent = hslRgb(hue, saturation, lightness)
    while (contrast(accent, DarkPaper) < TEXT_CONTRAST_TARGET && lightness < 0.96f) {
        lightness = min(0.96f, lightness + 0.005f)
        accent = hslRgb(hue, saturation, lightness)
    }
    val deep = hslRgb(hue, saturation, max(0f, lightness - 0.10f))
    var accentMix = 0.16f
    var soft = mix(DarkPaper, accent, accentMix)
    while (contrast(accent, soft) < SOFT_CONTRAST_TARGET && accentMix > 0f) {
        accentMix = max(0f, accentMix - 0.01f)
        soft = mix(DarkPaper, accent, accentMix)
    }
    val accentArgb = accent.toArgb()
    val onAccent = if (contrast(DarkInk, accent) >= 4.5f) DarkInk.toArgb() else 0xFFFFFFFF.toInt()
    return AccentRoles(
        accent = accentArgb,
        accentDeep = deep.toArgb(),
        onAccent = onAccent,
        accentSoft = soft.toArgb(),
        brandSurface = accentArgb,
        onBrand = onAccent,
    )
}

internal fun accentSeedHsl(seedArgb: Int): AccentSeedHsl = Rgb(
    ((seedArgb shr 16) and 0xFF) / 255f,
    ((seedArgb shr 8) and 0xFF) / 255f,
    (seedArgb and 0xFF) / 255f,
).toHsl()

internal fun accentSeedArgb(hue: Float, saturation: Float, lightness: Float): Int =
    hslRgb(hue, saturation, lightness.coerceIn(0f, 1f)).toArgb() and 0xFFFFFF

private fun hslRgb(hue: Float, saturation: Float, lightness: Float): Rgb {
    val h = ((hue % 1f) + 1f) % 1f
    val c = (1f - abs(2f * lightness - 1f)) * saturation
    val section = h * 6f
    val x = c * (1f - abs(section % 2f - 1f))
    val (r, g, b) = when {
        section < 1f -> Triple(c, x, 0f)
        section < 2f -> Triple(x, c, 0f)
        section < 3f -> Triple(0f, c, x)
        section < 4f -> Triple(0f, x, c)
        section < 5f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val m = lightness - c / 2f
    return Rgb(r + m, g + m, b + m)
}

private fun mix(from: Rgb, to: Rgb, amount: Float): Rgb = Rgb(
    from.red + (to.red - from.red) * amount,
    from.green + (to.green - from.green) * amount,
    from.blue + (to.blue - from.blue) * amount,
)

private fun contrast(first: Rgb, second: Rgb): Float {
    val a = luminance(first)
    val b = luminance(second)
    return (max(a, b) + 0.05f) / (min(a, b) + 0.05f)
}

private fun luminance(color: Rgb): Float {
    fun linear(channel: Float): Float = if (channel <= 0.04045f) channel / 12.92f else ((channel + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * linear(color.red) + 0.7152f * linear(color.green) + 0.0722f * linear(color.blue)
}
