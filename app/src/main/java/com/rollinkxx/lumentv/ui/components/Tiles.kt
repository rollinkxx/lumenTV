package com.rollinkxx.lumentv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border as TvBorder
import androidx.tv.material3.Card as TvCard
import androidx.tv.material3.CardDefaults as TvCardDefaults
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.model.CategoryInfo
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.CountryInfo
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.avatarAccent
import com.rollinkxx.lumentv.ui.theme.categoryAccent

@Composable
fun ChannelTile(
    channel: Channel,
    isTv: Boolean,
    isFavorite: Boolean,
    hasFailed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDeviceVerified: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    val tileModifier = modifier
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)

    if (isTv) {
        TvCard(
            onClick = onClick,
            modifier = tileModifier,
            scale = TvCardDefaults.scale(focusedScale = 1.06f),
            border = TvCardDefaults.border(
                focusedBorder = TvBorder(
                    BorderStroke(2.dp, LumenColors.Gold),
                    0.dp,
                ),
            ),
        ) {
            ChannelTileContent(channel, isTv, isFavorite, hasFailed, isDeviceVerified)
        }
    } else {
        Card(
            onClick = onClick,
            modifier = tileModifier,
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = LumenColors.Surface),
        ) {
            ChannelTileContent(channel, isTv, isFavorite, hasFailed, isDeviceVerified)
        }
    }
}

@Composable
private fun ColumnScope.ChannelTileContent(
    channel: Channel,
    isTv: Boolean,
    isFavorite: Boolean,
    hasFailed: Boolean,
    isDeviceVerified: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isTv) 104.dp else 76.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(LumenColors.SurfaceVariant, LumenColors.Surface),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            ChannelLogo(channel, isTv)
            if (hasFailed) {
                Surface(
                    color = LumenColors.Danger,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = stringResource(R.string.channel_stream_failed),
                        tint = Color.White,
                        modifier = Modifier.padding(3.dp).size(12.dp),
                    )
                }
            }
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = stringResource(R.string.favorite_remove),
                    tint = LumenColors.Gold,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(16.dp),
                )
            }
            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (isDeviceVerified) {
                    DeviceBadge(
                        compact = !isTv,
                        modifier = Modifier.testTag(TestTags.DEVICE_BADGE),
                    )
                }
                if (channel.isVerified) {
                    VerifiedBadge(
                        compact = !isTv,
                        modifier = Modifier.testTag(TestTags.VERIFIED_BADGE),
                    )
                } else if (channel.isGeo) {
                    GeoBadge(
                        country = channel.country,
                        modifier = Modifier.testTag(TestTags.GEO_BADGE),
                    )
                }
            }
        }
        Text(
            text = channel.name,
            color = LumenColors.TextPrimary,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            val subtitle = channel.countryName ?: channel.country
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = LumenColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            val quality = channel.primaryStream?.quality
            if (!quality.isNullOrBlank()) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    color = LumenColors.SurfaceVariant,
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Text(
                        text = quality,
                        color = LumenColors.Sky,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelLogo(channel: Channel, isTv: Boolean) {
    val accent = avatarAccent(channel.name)
    var logoFailed by remember(channel.logo) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(if (isTv) 82.dp else 60.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials(channel.name),
            color = accent,
            fontWeight = FontWeight.Bold,
            fontSize = if (isTv) 24.sp else 18.sp,
        )
        if (!channel.logo.isNullOrBlank() && !logoFailed) {
            val context = LocalContext.current
            val logoSize = if (isTv) 164 else 120
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(channel.logo)
                    .size(logoSize)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(if (isTv) 12.dp else 9.dp),
                onState = { state ->
                    if (state is AsyncImagePainter.State.Error) logoFailed = true
                },
            )
        }
    }
}

private fun initials(name: String): String {
    val words = name.split(Regex("\\s+")).filter { it.isNotBlank() }
    return if (words.size >= 2) {
        (words[0].first() + words[1].first().toString()).uppercase()
    } else {
        name.take(2).uppercase()
    }
}

@Composable
fun GeoBadge(country: String?, modifier: Modifier = Modifier) {
    Surface(
        color = LumenColors.Gold.copy(alpha = 0.94f),
        contentColor = LumenColors.BackgroundDeep,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(
                if (country == "ID") R.string.geo_badge else R.string.geo_badge_limited,
            ),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun DeviceBadge(compact: Boolean, modifier: Modifier = Modifier) {
    Surface(
        color = LumenColors.Lime.copy(alpha = 0.95f),
        contentColor = LumenColors.BackgroundDeep,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
            if (!compact) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = LumenColors.BackgroundDeep,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = stringResource(R.string.device_badge),
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun VerifiedBadge(compact: Boolean, modifier: Modifier = Modifier) {
    Surface(
        color = LumenColors.Teal.copy(alpha = 0.92f),
        contentColor = LumenColors.BackgroundDeep,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                horizontal = if (compact) 4.dp else 6.dp,
                vertical = 2.dp,
            ),
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = stringResource(R.string.verified_badge),
                tint = LumenColors.BackgroundDeep,
                modifier = Modifier.size(if (compact) 12.dp else 13.dp),
            )
            if (!compact) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.verified_badge),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
fun CategoryTile(
    category: CategoryInfo,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val tileModifier = modifier
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
    if (isTv) {
        TvCard(
            onClick = onClick,
            modifier = tileModifier,
            scale = TvCardDefaults.scale(focusedScale = 1.06f),
            border = TvCardDefaults.border(
                focusedBorder = TvBorder(
                    BorderStroke(2.dp, LumenColors.Gold),
                    0.dp,
                ),
            ),
        ) {
            CategoryTileContent(category, isTv)
        }
    } else {
        Card(
            onClick = onClick,
            modifier = tileModifier,
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = LumenColors.Surface),
        ) {
            CategoryTileContent(category, isTv)
        }
    }
}

@Composable
private fun ColumnScope.CategoryTileContent(category: CategoryInfo, isTv: Boolean) {
    val accent = categoryAccent(category.id)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isTv) 112.dp else 88.dp)
            .background(
                Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = 0.32f), LumenColors.Surface),
                ),
            )
            .padding(14.dp),
    ) {
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                text = category.name,
                color = LumenColors.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.channel_count, category.count),
                color = LumenColors.TextSecondary,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(if (isTv) 22.dp else 16.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color.White, accent, accent))),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(if (isTv) 46.dp else 36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(accent),
        )
    }
}

@Composable
fun CountryTile(
    country: CountryInfo,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val tileModifier = modifier
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
    if (isTv) {
        TvCard(
            onClick = onClick,
            modifier = tileModifier,
            scale = TvCardDefaults.scale(focusedScale = 1.06f),
            border = TvCardDefaults.border(
                focusedBorder = TvBorder(
                    BorderStroke(2.dp, LumenColors.Gold),
                    0.dp,
                ),
            ),
        ) {
            CountryTileContent(country, isTv)
        }
    } else {
        Card(
            onClick = onClick,
            modifier = tileModifier,
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = LumenColors.Surface),
        ) {
            CountryTileContent(country, isTv)
        }
    }
}

@Composable
private fun ColumnScope.CountryTileContent(country: CountryInfo, isTv: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = LumenColors.SurfaceVariant,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = country.code,
                color = LumenColors.Gold,
                fontWeight = FontWeight.Bold,
                fontSize = if (isTv) 16.sp else 13.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = country.name,
                color = LumenColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.channel_count, country.count),
                color = LumenColors.TextSecondary,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
fun LumenChip(
    text: String,
    selected: Boolean,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = LumenColors.Gold,
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                val scale = if (focused && isTv) 1.08f else 1f
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(50),
        color = if (selected) accent else LumenColors.SurfaceVariant,
        contentColor = if (selected) LumenColors.BackgroundDeep else LumenColors.TextPrimary,
        border = if (focused && isTv) BorderStroke(2.dp, accent) else null,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
