package com.oddoneout.brainpuzzle.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.oddoneout.brainpuzzle.R
import com.oddoneout.brainpuzzle.content.Difficulty

object Palette {
    val Violet = Color(0xFF6C4DF6)
    val VioletDark = Color(0xFF4B2FD1)
    val VioletSoft = Color(0xFFE9E3FF)
    val Coral = Color(0xFFFF6B6B)
    val Mint = Color(0xFF1FBF8F)
    val Sun = Color(0xFFFFC845)
    val Sky = Color(0xFF3FA7F5)
    val Ink = Color(0xFF2B2450)
    val InkSoft = Color(0xFF6E6890)
    val Cloud = Color(0xFFFFFFFF)
    val BgTop = Color(0xFFF1ECFF)
    val BgBottom = Color(0xFFFFF2E6)
    val Wrong = Color(0xFFEF476F)
    val Right = Color(0xFF1FBF8F)

    val background: Brush = Brush.verticalGradient(listOf(BgTop, BgBottom))

    fun difficulty(d: Difficulty): Color = when (d) {
        Difficulty.EASY -> Mint
        Difficulty.MEDIUM -> Color(0xFFFF9F1C)
        Difficulty.HARD -> Wrong
    }
}

private fun fredoka(weight: Int) = Font(
    R.font.fredoka,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Fredoka = FontFamily(fredoka(400), fredoka(500), fredoka(600), fredoka(700))

private val AppTypography = Typography().let { base ->
    fun TextStyle.f(weight: Int = 500) = copy(fontFamily = Fredoka, fontWeight = FontWeight(weight))
    Typography(
        displayLarge = base.displayLarge.f(700),
        displayMedium = base.displayMedium.f(700),
        displaySmall = base.displaySmall.f(700),
        headlineLarge = base.headlineLarge.f(700),
        headlineMedium = base.headlineMedium.f(700),
        headlineSmall = base.headlineSmall.f(600),
        titleLarge = base.titleLarge.f(600),
        titleMedium = base.titleMedium.f(600),
        titleSmall = base.titleSmall.f(600),
        bodyLarge = base.bodyLarge.f(400).copy(fontSize = 17.sp, lineHeight = 24.sp),
        bodyMedium = base.bodyMedium.f(400).copy(fontSize = 15.sp, lineHeight = 21.sp),
        bodySmall = base.bodySmall.f(400),
        labelLarge = base.labelLarge.f(600).copy(fontSize = 16.sp),
        labelMedium = base.labelMedium.f(600),
        labelSmall = base.labelSmall.f(500),
    )
}

private val AppColors = lightColorScheme(
    primary = Palette.Violet,
    onPrimary = Color.White,
    primaryContainer = Palette.VioletSoft,
    onPrimaryContainer = Palette.VioletDark,
    secondary = Palette.Coral,
    onSecondary = Color.White,
    tertiary = Palette.Mint,
    onTertiary = Color.White,
    background = Palette.BgTop,
    onBackground = Palette.Ink,
    surface = Palette.Cloud,
    onSurface = Palette.Ink,
    surfaceVariant = Color(0xFFEDE8F7),
    onSurfaceVariant = Palette.InkSoft,
    error = Palette.Wrong,
    outline = Color(0xFFD5CDEB),
)

@Composable
fun OddOneOutTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, typography = AppTypography, content = content)
}
