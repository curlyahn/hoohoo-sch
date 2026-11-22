package com.yunhu.schedule.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Dot과 같은 미니멀 다크 + 하늘색 포인트 */
object Yh {
    val Ink = Color(0xFF0B0B0C)
    val Surface = Color(0xFF151517)
    val Surface2 = Color(0xFF1E1E21)
    val Line = Color(0xFF26262A)
    val Text = Color(0xFFF4F4F2)
    val Muted = Color(0xFF8B8B90)
    val Faint = Color(0xFF55555A)
    val Sky = Color(0xFF7CC8FF)
    val OnSky = Color(0xFF0B0B0C)
    val Coral = Color(0xFFFF6B5B)
    val Amber = Color(0xFFFFC24B)

    /** 과목별 블록 색 (이름으로 고정) */
    private val courseColors = listOf(
        Color(0xFF2E4A62), Color(0xFF3D3A63), Color(0xFF2F5546), Color(0xFF5A4030),
        Color(0xFF55304A), Color(0xFF34504F), Color(0xFF4B4A2C), Color(0xFF3A3F55),
    )

    fun courseColor(name: String): Color =
        courseColors[(name.hashCode() and 0x7fffffff) % courseColors.size]
}

private val scheme = darkColorScheme(
    primary = Yh.Sky,
    onPrimary = Yh.OnSky,
    secondary = Yh.Sky,
    onSecondary = Yh.OnSky,
    background = Yh.Ink,
    onBackground = Yh.Text,
    surface = Yh.Surface,
    onSurface = Yh.Text,
    surfaceVariant = Yh.Surface2,
    onSurfaceVariant = Yh.Muted,
    surfaceContainer = Yh.Surface,
    surfaceContainerHigh = Yh.Surface2,
    surfaceContainerHighest = Yh.Surface2,
    surfaceContainerLow = Yh.Surface,
    outline = Yh.Line,
    outlineVariant = Yh.Line,
    error = Yh.Coral,
)

private val base = FontFamily.Default

private val typography = Typography(
    displaySmall = TextStyle(fontFamily = base, fontWeight = FontWeight.Black, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.03).em),
    headlineSmall = TextStyle(fontFamily = base, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = (-0.02).em),
    titleMedium = TextStyle(fontFamily = base, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = base, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = base, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = base, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = base, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.06.em),
    labelSmall = TextStyle(fontFamily = base, fontWeight = FontWeight.Medium, fontSize = 11.sp),
)

@Composable
fun YhTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
