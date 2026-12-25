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

    /** Floating channel drawer. */
    val Panel = Color(0xFF0F1E2E)

    /** Drawer header above the variant row. */
    val Header = Color(0xFF0E1B2A)

    /** One channel row inside the drawer. */
    val Row = Color(0xFF122131)

    /** Inactive variant pill and other raised chips. */
    val PanelRaised = Color(0xFF16283C)
    val Outline = Color(0xFF1E3A5F)

    val Primary = Color(0xFF0FA3D9)
    val PrimaryDark = Color(0xFF0B7FA9)
    val PrimaryDeep = Color(0xFF0A6B8F)
    val Cyan = Color(0xFF0FA3D9)
    val Accent = Color(0xFF38BDF8)
    val Teal = Color(0xFF0E7490)
    val SelectedRow = Color(0xFF1D4ED8)
    val SelectedRowBorder = Color(0xFF3B82F6)
    val Power = Color(0xFFE23B3B)

    val Green = Color(0xFF4ADE80)
    val Blue = Color(0xFF0070FF)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF94A3B8)
    val TextLight = Color(0xFFD4E4FA)
    val LightBlue = Color(0xFF7DD3FC)
    val SoftRed = Color(0xFFFCA5A5)
    val Danger = Color(0xFFEF4444)

    /** Row chevron. */
    val Chevron = Color(0xFF64748B)
    val Scrim = Color(0xE6000000)
}

/** Corner radii shared by every surface: 8, 10, 12, 24, 28 dp and a pill. */
object LumenShapes {
    val Small = RoundedCornerShape(8.dp)
    val Medium = RoundedCornerShape(10.dp)
    val Large = RoundedCornerShape(12.dp)
    val XLarge = RoundedCornerShape(24.dp)

    /** Floating drawer, variant pills and dialogs. */
    val Drawer = RoundedCornerShape(24.dp)
    val VariantPill = RoundedCornerShape(12.dp)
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
