package com.rollinkxx.lumentv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes

/** Translucent panel used by the drawer, gesture indicator and error card. */
fun Modifier.glassSurface(shape: Shape = LumenShapes.Large, alpha: Float = 0.88f): Modifier =
    clip(shape)
        .background(LumenColors.Panel.copy(alpha = alpha))
        .border(1.dp, Color.White.copy(alpha = 0.10f), shape)

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = LumenShapes.Large,
    alpha: Float = 0.88f,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.glassSurface(shape, alpha)) { content() }
}

/** Small status pill, e.g. the ratio/audio/quality badges of the player. */
@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 9.5.sp,
) {
    Surface(
        color = color,
        contentColor = LumenColors.BackgroundDeep,
        shape = LumenShapes.Pill,
        modifier = modifier,
    ) {
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** Square icon button used by the player bars and drawer headers. */
@Composable
fun GlyphButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 22.dp,
    tint: Color = Color.White,
    background: Color = Color.White.copy(alpha = 0.08f),
) {
    Surface(
        onClick = onClick,
        shape = LumenShapes.Circle,
        color = background,
        contentColor = tint,
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/** Square button whose glyph needs a custom canvas drawing. */
@Composable
fun CanvasButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    background: Color = Color.White.copy(alpha = 0.08f),
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = LumenShapes.Circle,
        color = background,
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
fun LumenLogo(modifier: Modifier = Modifier, size: Dp = 34.dp, corner: Dp = 10.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    listOf(LumenColors.Accent, LumenColors.Primary, LumenColors.Blue),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "L",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.52f).sp,
        )
    }
}

@Composable
fun BrandLockup(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    logoSize: Dp = 34.dp,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        LumenLogo(size = logoSize)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                color = LumenColors.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = LumenColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = 14.dp)
                .clip(LumenShapes.Pill)
                .background(LumenColors.Accent),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = LumenColors.TextLight,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                color = LumenColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun MetaText(text: String, modifier: Modifier = Modifier, color: Color = LumenColors.TextSecondary) {
    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.bodySmall,
        maxLines = 1,
    )
}
