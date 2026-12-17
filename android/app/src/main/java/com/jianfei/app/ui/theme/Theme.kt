package com.jianfei.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Pine = Color(0xFF174D3B)
val PineDeep = Color(0xFF10392C)
val Leaf = Color(0xFF2E6B50)
val Sage = Color(0xFFDDE9CD)
val Mist = Color(0xFFE8EEE2)
val Clay = Color(0xFFB96B4B)
val Apricot = Color(0xFFFBE3D4)
val Cream = Color(0xFFF5F3E9)
val Paper = Color(0xFFFFFEF8)
val Ink = Color(0xFF183D32)
val Muted = Color(0xFF6C7F76)
val Line = Color(0xFFE0E5D8)
val Sun = Color(0xFFF3C96B)

private val colors = lightColorScheme(
    primary = Pine, onPrimary = Color.White, primaryContainer = PineDeep, onPrimaryContainer = Color.White,
    secondary = Clay, onSecondary = Color.White, secondaryContainer = Apricot, onSecondaryContainer = Ink,
    tertiary = Leaf, onTertiary = Color.White, background = Cream, onBackground = Ink,
    surface = Paper, onSurface = Ink, surfaceVariant = Mist, onSurfaceVariant = Muted,
    outline = Line, outlineVariant = Line, error = Color(0xFFB3261E), onError = Color.White,
)

private val typography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun JianfeiTheme(content: @Composable () -> Unit) {
    // 第一版是明确的暖纸色主题；系统深色不强行反相，避免把浅色图表直接搬到深底。
    MaterialTheme(colorScheme = colors, typography = typography, shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(30.dp),
    ), content = content)
}
