package com.rollinkxx.lumentv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.darkColorScheme as tvDarkColorScheme

object LumenColors {
    val Gold = Color(0xFFFFC24B)
    val GoldDeep = Color(0xFFE08A1E)
    val Background = Color(0xFF0A0F1A)
    val Surface = Color(0xFF141C2E)
    val SurfaceVariant = Color(0xFF1E2A44)
    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFF9AA8C4)
    val Outline = Color(0xFF35476B)
    val Danger = Color(0xFFFF6B6B)
}

private val LumenTypography = Typography(
    headlineSmall = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    bodyMedium = TextStyle(fontSize = 13.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
)

private val PhoneColorScheme = darkColorScheme(
    primary = LumenColors.Gold,
    onPrimary = Color(0xFF241703),
    primaryContainer = LumenColors.GoldDeep,
    onPrimaryContainer = LumenColors.TextPrimary,
    secondary = Color(0xFF7FB2FF),
    onSecondary = Color(0xFF04121F),
    background = LumenColors.Background,
    onBackground = LumenColors.TextPrimary,
    surface = LumenColors.Surface,
    onSurface = LumenColors.TextPrimary,
    surfaceVariant = LumenColors.SurfaceVariant,
    onSurfaceVariant = LumenColors.TextSecondary,
    outline = LumenColors.Outline,
)

private val TvColorScheme = tvDarkColorScheme(
    primary = LumenColors.Gold,
    onPrimary = Color(0xFF241703),
    background = LumenColors.Background,
    onBackground = LumenColors.TextPrimary,
    surface = LumenColors.Surface,
    onSurface = LumenColors.TextPrimary,
    surfaceVariant = LumenColors.SurfaceVariant,
    onSurfaceVariant = LumenColors.TextSecondary,
)

@Composable
fun LumenAppTheme(isTv: Boolean, content: @Composable () -> Unit) {
    if (isTv) {
        TvMaterialTheme(colorScheme = TvColorScheme) {
            MaterialTheme(
                colorScheme = PhoneColorScheme,
                typography = LumenTypography,
                content = content,
            )
        }
    } else {
        MaterialTheme(
            colorScheme = PhoneColorScheme,
            typography = LumenTypography,
            content = content,
        )
    }
}
