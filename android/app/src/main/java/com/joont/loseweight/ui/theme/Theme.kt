package com.joont.loseweight.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// 语义色：跟随系统深浅色切换（LwColors.kt 定义两套色板）。
// 页面只读这些语义名，不写死色值，也不关心当前是浅色还是深色。
val Bg: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.bg
val BgDeep: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.bgDeep
val Paper: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.paper
val SurfaceSoft: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.surfaceSoft
val SurfaceSink: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.surfaceSink
val Ink: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.ink
val InkSoft: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.inkSoft
val Muted: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.muted
val Faint: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.faint
val Line: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.line
val LineStrong: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.lineStrong
val Hairline: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.hairline
val CardShadow: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.cardShadow
val Amber: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.accent
val AmberDeep: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.accentDeep
val AmberInk: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.onAccent
val AccentSoft: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.accentSoft
val BrandSurface: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.brandSurface
val OnBrand: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.onBrand
val Success: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.success
val SuccessSoft: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.successSoft
val Warning: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warning
val WarningSoft: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warningSoft
val Danger: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.danger
val DangerSoft: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.dangerSoft
val Info: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.info
val InfoSoft: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.infoSoft
val InfoInk: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.infoInk
val Warm: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warm
val WarmSoft: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warmSoft
val WarmInk: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warmInk
val Highlight: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.highlight
val HighlightStrong: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.highlightStrong
val HighlightInk: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.highlightInk
val Protein: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.protein
val ProteinDeep: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.proteinDeep
val Carbs: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.carbs
val CarbsDeep: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.carbsDeep
val Fat: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.fat
val FatDeep: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.fatDeep

// 启动页保留固定品牌底色，不跟随用户选择的强调色。
val Green950 = Color(0xFF0B1512)
val Green900 = Color(0xFF122019)

// 兼容旧调用名，让它们统一落入新的语义令牌。
val Green800: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.accentDeep
val Green700: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.accentDeep
val Green600: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.accent
val Lime: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.highlight
val LimeStrong: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.highlightStrong
val LimeInk: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.highlightInk
val Apricot: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warm
val ApricotStrong: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warm
val ApricotSoft: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warmSoft
val ApricotInk: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warmInk
val Mist: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.infoSoft
val MistStrong: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.info
val MistInk: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.infoInk
val Butter: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warningSoft
val ButterInk: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warning
val SageTint: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.success
val SageDeep: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.success
val Sage: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.success
val Cream: Color @Composable @ReadOnlyComposable get() = Bg
val Clay: Color @Composable @ReadOnlyComposable get() = FatDeep
val Sun: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.warning

val DisplayFont = FontFamily.Serif
val UiFont = FontFamily.SansSerif
val MonoFont = FontFamily.Monospace

// 原生控件尺寸与形状：普通交互用明确圆角，胶囊留给标签、选择 chip 与悬浮底部导航。
object Dimens {
    val TouchMin = 48.dp
    val Icon = 24.dp
    val ButtonHeight = 44.dp
    val StandardActionHeight = TouchMin
    val CompactHeight = 36.dp
    val CompactPillHeight = 32.dp
    val SelectChipHeight = 40.dp
    /** 独立表单输入框的浮动标签预留；输入区本身始终不少于 48dp 热区。 */
    val FormFieldLabelAllowance = 10.dp
    val FieldHeight = TouchMin
    val SearchHeight = TouchMin
    val ActionIcon = 20.dp
    val IconButton = 48.dp
    val FloatingNavHeight = 56.dp
    val FloatingNavBottomGap = 8.dp
    val FloatingNavSideInset = 20.dp
    val FloatingNavPlusOverhang = 8.dp
    val FloatingNavPlusSize = 48.dp
    val FloatingNavQuickMenuGap = 24.dp
    val FloatingNavQuickMenuBottom = FloatingNavHeight + FloatingNavBottomGap + FloatingNavPlusOverhang + FloatingNavQuickMenuGap
    val FloatingNavClearance = FloatingNavHeight + FloatingNavBottomGap + FloatingNavPlusOverhang + 32.dp
}

object AppShapes {
    val Control = RoundedCornerShape(12.dp)
    val Compact = RoundedCornerShape(9.dp)
    val Card = RoundedCornerShape(20.dp)
    val CardInset = RoundedCornerShape(16.dp)
    val CardCompact = RoundedCornerShape(14.dp)
    val FloatingNav = RoundedCornerShape(18.dp)
    val FloatingNavIndicator = RoundedCornerShape(12.dp)
}

object AppCardPadding {
    val Hero = PaddingValues(18.dp)
    val Standard = PaddingValues(16.dp)
    val Group = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
    val Inset = PaddingValues(12.dp)
}

object AppSpacing {
    val PageHorizontal = 20.dp
    val FlowHorizontal = 22.dp
    val Section = 12.dp
    val DetailBottom = 24.dp
}

@Composable
private fun lwColorScheme(c: LwColors, dark: Boolean): ColorScheme {
    val base = if (dark) {
        darkColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            primaryContainer = c.accentSoft,
            onPrimaryContainer = c.ink,
            background = c.bg,
            onBackground = c.ink,
            surface = c.paper,
            onSurface = c.ink,
            surfaceVariant = c.surfaceSink,
            onSurfaceVariant = c.muted,
            outline = c.line,
            outlineVariant = c.hairline,
            surfaceContainer = c.paper,
            surfaceContainerLow = c.surfaceSoft,
            surfaceContainerHigh = c.surfaceSink,
        )
    } else {
        lightColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            primaryContainer = c.accentSoft,
            onPrimaryContainer = c.ink,
            background = c.bg,
            onBackground = c.ink,
            surface = c.paper,
            onSurface = c.ink,
            surfaceVariant = c.surfaceSink,
            onSurfaceVariant = c.muted,
            outline = c.line,
            outlineVariant = c.hairline,
            surfaceContainer = c.paper,
            surfaceContainerLow = c.surfaceSoft,
            surfaceContainerHigh = c.surfaceSink,
        )
    }
    return base.copy(
        secondary = c.warm,
        onSecondary = c.onAccent,
        secondaryContainer = c.warmSoft,
        onSecondaryContainer = c.warmInk,
        tertiary = c.info,
        onTertiary = if (dark) c.bgDeep else c.onAccent,
        tertiaryContainer = c.infoSoft,
        onTertiaryContainer = c.infoInk,
        error = c.danger,
        onError = if (dark) c.bgDeep else c.onAccent,
        errorContainer = c.dangerSoft,
        onErrorContainer = c.danger,
    )
}

private val typography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFont, fontSize = 44.sp, lineHeight = 54.sp,
        fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFont, fontSize = 30.sp, lineHeight = 38.sp,
        fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFont, fontSize = 24.sp, lineHeight = 32.sp,
        fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = UiFont, fontSize = 20.sp, lineHeight = 28.sp,
        fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = UiFont, fontSize = 16.sp, lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontFamily = UiFont, fontSize = 15.sp, lineHeight = 25.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontFamily = UiFont, fontSize = 14.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontFamily = UiFont, fontSize = 12.sp, lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontFamily = UiFont, fontSize = 15.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = UiFont, fontSize = 13.sp, lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontFamily = UiFont, fontSize = 12.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp,
    ),
)

@Composable
fun LoseWeightTheme(dark: Boolean = isSystemInDarkTheme(), palette: String = "AMBER", content: @Composable () -> Unit) {
    val colors = lwColors(palette, dark)
    CompositionLocalProvider(LocalLwColors provides colors) {
        MaterialTheme(
            colorScheme = lwColorScheme(colors, dark),
            typography = typography,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp),
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(14.dp),
                large = RoundedCornerShape(18.dp),
                extraLarge = RoundedCornerShape(22.dp),
            ),
            content = content,
        )
    }
}
