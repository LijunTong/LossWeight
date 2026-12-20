package com.joont.loseweight.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
val Hairline: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.hairline
val CardShadow: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.cardShadow
val Amber: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.accent
val AmberDeep: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.accentDeep
val AmberInk: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.onAccent
val AccentSoft: Color @Composable @ReadOnlyComposable get() = LwTheme.colors.accentSoft

// 品牌与数据色：暂不随主题变化，逐屏重做时再收敛。
val Green950 = Color(0xFF0B1512)
val Green900 = Color(0xFF122019)
val Green800 = Color(0xFF1A2F27)
val Green700 = Color(0xFF2E5145)
val Green600 = Color(0xFF4F8574)
val Green100 = Color(0xFF20352D)
val Green50 = Color(0xFF19241F)
val Lime = Color(0xFFD8E8AB)
val LimeStrong = Color(0xFFC5DD88)
val LimeInk = Color(0xFF263D22)

val Apricot = Color(0xFFE58F6F)
val ApricotStrong = Color(0xFFF0A176)
val ApricotSoft = Color(0xFF3A241C)
val ApricotInk = Color(0xFFF3C4A9)
val Mist = Color(0xFF1E2E33)
val MistStrong = Color(0xFF8FB8BF)
val MistInk = Color(0xFFA9CDD3)
val Butter = Color(0xFF3A3220)
val ButterInk = Color(0xFFE8D49A)
val Warning = Color(0xFFE0AE5E)
val Danger = Color(0xFFE5806F)
val DangerSoft = Color(0xFF3A211D)

val Protein = Color(0xFF8FD0BC)
val ProteinDeep = Color(0xFF5FA994)
val Carbs = Color(0xFFB9CF82)
val CarbsDeep = Color(0xFF8FA85A)
val Fat = Color(0xFFEFA57D)
val FatDeep = Color(0xFFC97A4E)

val SageTint = Color(0xFFA8C6A0)
val SageDeep = Color(0xFF7FA079)
val Coral = Color(0xFFE58F6F)

// 语义别名，供页面表达保持在同一套色彩里。
val Pine = Green700
val PineDeep = Green950
val Leaf = Green600
val Sage = SageTint
val Cream: Color @Composable @ReadOnlyComposable get() = Bg
val Clay = FatDeep
val Sun = Color(0xFFF5D887)

val DisplayFont = FontFamily.Serif
val UiFont = FontFamily.SansSerif
val MonoFont = FontFamily.Monospace

// 原生控件尺寸与形状：普通交互用明确圆角，胶囊留给标签、选择 chip 与悬浮底部导航。
object Dimens {
    val TouchMin = 48.dp
    val Icon = 24.dp
    val ButtonHeight = 52.dp
    val CompactHeight = 36.dp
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
    val FloatingNav = RoundedCornerShape(18.dp)
    val FloatingNavIndicator = RoundedCornerShape(12.dp)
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
        secondary = ApricotStrong,
        onSecondary = c.onAccent,
        secondaryContainer = ApricotSoft,
        onSecondaryContainer = ApricotInk,
        tertiary = MistInk,
        onTertiary = c.bg,
        tertiaryContainer = Mist,
        onTertiaryContainer = MistInk,
        error = Danger,
        onError = c.bgDeep,
        errorContainer = DangerSoft,
        onErrorContainer = Danger,
    )
}

private val typography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFont, fontSize = 44.sp, lineHeight = 54.sp,
        fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFont, fontSize = 34.sp, lineHeight = 44.sp,
        fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFont, fontSize = 27.sp, lineHeight = 36.sp,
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
