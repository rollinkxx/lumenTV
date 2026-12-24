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
    val BackgroundDeep = Color(0xFF05080F)
    val Surface = Color(0xFF141C2E)
    val SurfaceVariant = Color(0xFF1E2A44)
    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFF9AA8C4)
    val Outline = Color(0xFF35476B)
    val Danger = Color(0xFFFF6B6B)
    val Sky = Color(0xFF59B8FF)
    val Teal = Color(0xFF37D6B0)
    val Violet = Color(0xFFA98BFF)
    val Rose = Color(0xFFFF8FA3)
    val Lime = Color(0xFFB6E36A)
}

private val LumenTypography = Typography(
    headlineMedium = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 13.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
)

private val PhoneColorScheme = darkColorScheme(
    primary = LumenColors.Gold,
    onPrimary = Color(0xFF241703),
    primaryContainer = LumenColors.GoldDeep,
    onPrimaryContainer = LumenColors.TextPrimary,
    secondary = LumenColors.Sky,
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

private val CategoryAccents = listOf(
    LumenColors.Gold,
    LumenColors.Sky,
    LumenColors.Teal,
    LumenColors.Violet,
    LumenColors.Rose,
    LumenColors.Lime,
)

/** Stable colour for an initial avatar, independent of the channel logo. */
fun avatarAccent(name: String): Color {
    val index = (name.hashCode() and 0x7FFFFFFF) % CategoryAccents.size
    return CategoryAccents[index]
}

/** Stable accent per category so the same tile keeps the same colour. */
fun categoryAccent(categoryId: String): Color {
    val index = (categoryId.hashCode() and 0x7FFFFFFF) % CategoryAccents.size
    return CategoryAccents[index]
}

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
