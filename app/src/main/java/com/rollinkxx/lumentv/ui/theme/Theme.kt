package com.rollinkxx.lumentv.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.darkColorScheme as tvDarkColorScheme

object LumenColors {
    val Background = Color(0xFF0B1626)
    val BackgroundDeep = Color(0xFF07101C)
    val Panel = Color(0xFF122131)
    val PanelRaised = Color(0xFF182A3C)
    val Primary = Color(0xFF008BBB)
    val PrimaryDark = Color(0xFF007AA5)
    val PrimaryDeep = Color(0xFF006B99)
    val Accent = Color(0xFF38BDF8)
    val Cyan = Color(0xFF00E5FF)
    val Green = Color(0xFF4ADE80)
    val Blue = Color(0xFF0070FF)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFCBD5E1)
    val TextLight = Color(0xFFD4E4FA)
    val LightBlue = Color(0xFF7DD3FC)
    val SoftRed = Color(0xFFFCA5A5)
    val Danger = Color(0xFFEF4444)
    val Outline = Color(0xFF1E3448)
    val Scrim = Color(0xE6000000)
}

/** Corner radii shared by every surface: 8, 10, 12, 24, 28 dp and a pill. */
object LumenShapes {
    val Small = RoundedCornerShape(8.dp)
    val Medium = RoundedCornerShape(10.dp)
    val Large = RoundedCornerShape(12.dp)
    val XLarge = RoundedCornerShape(24.dp)
    val Panel = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
    val Pill = RoundedCornerShape(99.dp)
    val Circle = CircleShape
}

private val LumenTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 13.sp),
    bodySmall = TextStyle(fontSize = 11.sp),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
)

private val PhoneColorScheme = darkColorScheme(
    primary = LumenColors.Primary,
    onPrimary = Color.White,
    primaryContainer = LumenColors.PrimaryDark,
    onPrimaryContainer = LumenColors.TextLight,
    secondary = LumenColors.Accent,
    onSecondary = LumenColors.BackgroundDeep,
    background = LumenColors.Background,
    onBackground = LumenColors.TextPrimary,
    surface = LumenColors.Panel,
    onSurface = LumenColors.TextPrimary,
    surfaceVariant = LumenColors.PanelRaised,
    onSurfaceVariant = LumenColors.TextSecondary,
    outline = LumenColors.Outline,
    error = LumenColors.Danger,
)

private val TvColorScheme = tvDarkColorScheme(
    primary = LumenColors.Primary,
    onPrimary = Color.White,
    background = LumenColors.Background,
    onBackground = LumenColors.TextPrimary,
    surface = LumenColors.Panel,
    onSurface = LumenColors.TextPrimary,
    surfaceVariant = LumenColors.PanelRaised,
    onSurfaceVariant = LumenColors.TextSecondary,
)

private val CategoryAccents = listOf(
    LumenColors.Primary,
    LumenColors.Accent,
    LumenColors.Green,
    LumenColors.Blue,
    LumenColors.Cyan,
    LumenColors.LightBlue,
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
