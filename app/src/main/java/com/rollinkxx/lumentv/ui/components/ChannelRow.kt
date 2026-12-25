package com.rollinkxx.lumentv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes

/**
 * One channel line: 54x40 logo, name, server badge, subtitle, now-playing badge,
 * favourite marker, chevron and the edit-mode remove button.
 */
@Composable
fun ChannelRow(
    channel: Channel,
    isTv: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    streaming: Boolean = false,
    hasFailed: Boolean = false,
    isDeviceVerified: Boolean = false,
    editMode: Boolean = false,
    onRemove: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val server = channel.streams.firstOrNull { !it.source.isNullOrBlank() }?.source
        ?: channel.source
    val subtitle = listOfNotNull(
        channel.countryName ?: channel.country,
        channel.categories.firstOrNull(),
    ).joinToString(" · ")

    Surface(
        onClick = onClick,
        shape = LumenShapes.Medium,
        color = when {
            streaming -> LumenColors.Primary.copy(alpha = 0.22f)
            focused && isTv -> LumenColors.PanelRaised
            else -> Color.Transparent
        },
        border = if (focused && isTv) {
            BorderStroke(1.5.dp, LumenColors.Accent)
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(38.dp)
                    .clip(LumenShapes.Pill)
                    .background(
                        if (streaming || focused) {
                            Brush.verticalGradient(listOf(LumenColors.Cyan, LumenColors.Accent))
                        } else {
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                        },
                    ),
            )
            Spacer(Modifier.width(7.dp))
            ChannelLogo(
                channel = channel,
                container = 40.dp,
                textSize = 14.sp,
                modifier = Modifier.width(54.dp).height(40.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = channel.name,
                    color = LumenColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!server.isNullOrBlank()) {
                        Surface(
                            color = LumenColors.Blue.copy(alpha = 0.22f),
                            shape = LumenShapes.Pill,
                        ) {
                            Text(
                                text = server.uppercase(),
                                color = LumenColors.LightBlue,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                    }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            color = LumenColors.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            if (streaming) {
                Surface(
                    color = LumenColors.Green.copy(alpha = 0.2f),
                    shape = LumenShapes.Pill,
                ) {
                    Text(
                        text = stringResource(R.string.player_stream_current),
                        color = LumenColors.Green,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            if (isDeviceVerified) {
                DeviceBadge(compact = true)
                Spacer(Modifier.width(6.dp))
            }
            if (hasFailed) {
                Surface(color = LumenColors.Danger.copy(alpha = 0.85f), shape = LumenShapes.Pill) {
                    Text(
                        text = stringResource(R.string.channel_failed_short),
                        color = Color.White,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = stringResource(R.string.favorite_remove),
                    tint = LumenColors.Green,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            if (editMode && onRemove != null) {
                Surface(
                    onClick = onRemove,
                    shape = LumenShapes.Small,
                    color = LumenColors.Danger.copy(alpha = 0.18f),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.favorite_remove),
                            tint = LumenColors.SoftRed,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = LumenColors.TextSecondary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
