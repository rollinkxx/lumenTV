package com.rollinkxx.lumentv.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.CatalogGroups
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.browse.BrowseMetrics
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes

/**
 * One channel line: 64 dp logo on white, bold name with the server count, an
 * italic metadata line, status markers and the row chevron. A selected row is
 * filled blue with a brighter border, like the reference drawer.
 */
@Composable
fun ChannelRow(
    channel: Channel,
    isTv: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    streaming: Boolean = false,
    hasFailed: Boolean = false,
    isDeviceVerified: Boolean = false,
    editMode: Boolean = false,
    onRemove: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val subtitle = listOfNotNull(
        channel.countryName ?: channel.country,
        CatalogGroups.label(channel.categories.firstOrNull()),
    ).joinToString(" · ")
    val servers = channel.streams.size

    Surface(
        onClick = onClick,
        shape = LumenShapes.Large,
        color = if (selected) LumenColors.SelectedRow else LumenColors.Row,
        contentColor = Color.White,
        border = when {
            selected -> BorderStroke(BrowseMetrics.SelectedBorder, LumenColors.SelectedRowBorder)
            focused && isTv -> BorderStroke(1.dp, LumenColors.Accent)
            else -> null
        },
        modifier = modifier
            .fillMaxWidth()
            .height(BrowseMetrics.RowHeight)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .semantics { this.selected = selected },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(BrowseMetrics.RowPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelLogo(
                channel = channel,
                container = BrowseMetrics.RowLogo,
                textSize = 20.sp,
                containerColor = Color.White,
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (servers > 0) {
                        Spacer(Modifier.width(8.dp))
                        ServerCountPill(count = servers)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = subtitle,
                        color = LumenColors.TextSecondary,
                        fontSize = 14.sp,
                        fontStyle = FontStyle.Italic,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    RowMarkers(
                        streaming = streaming,
                        hasFailed = hasFailed,
                        isDeviceVerified = isDeviceVerified,
                        isGeo = channel.isGeo,
                        country = channel.country,
                        isFavorite = isFavorite,
                        editMode = editMode,
                        onRemove = onRemove,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = LumenColors.Chevron,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** Teal pill with the number of feeds the channel offers. */
@Composable
private fun ServerCountPill(count: Int) {
    Surface(color = LumenColors.Teal, shape = LumenShapes.Medium) {
        Text(
            text = stringResource(R.string.server_count, count),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun RowMarkers(
    streaming: Boolean,
    hasFailed: Boolean,
    isDeviceVerified: Boolean,
    isGeo: Boolean,
    country: String?,
    isFavorite: Boolean,
    editMode: Boolean,
    onRemove: (() -> Unit)?,
) {
    if (streaming) {
        Surface(color = LumenColors.Green.copy(alpha = 0.2f), shape = LumenShapes.Pill) {
            Text(
                text = stringResource(R.string.player_stream_current),
                color = LumenColors.Green,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.width(6.dp))
    }
    if (isDeviceVerified) {
        DeviceBadge(
            compact = true,
            modifier = Modifier.testTag(TestTags.DEVICE_BADGE),
        )
        Spacer(Modifier.width(6.dp))
    }
    if (isGeo) {
        GeoBadge(
            country = country,
            modifier = Modifier.testTag(TestTags.GEO_BADGE),
        )
        Spacer(Modifier.width(6.dp))
    }
    if (hasFailed) {
        Surface(color = LumenColors.Danger.copy(alpha = 0.85f), shape = LumenShapes.Pill) {
            Text(
                text = stringResource(R.string.channel_failed_short),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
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
            modifier = Modifier.size(32.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.favorite_remove),
                    tint = LumenColors.SoftRed,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
