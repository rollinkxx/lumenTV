package com.rollinkxx.lumentv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Card as TvCard
import coil.compose.AsyncImage
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.data.model.CategoryInfo
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.CountryInfo
import com.rollinkxx.lumentv.ui.theme.LumenColors

@Composable
fun ChannelTile(
    channel: Channel,
    isTv: Boolean,
    isFavorite: Boolean,
    hasFailed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val tileModifier = if (focusRequester != null) modifier.focusRequester(focusRequester) else modifier
    if (isTv) {
        TvCard(onClick = onClick, modifier = tileModifier) {
            ChannelTileContent(channel, isTv, isFavorite, hasFailed)
        }
    } else {
        Card(
            onClick = onClick,
            modifier = tileModifier,
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = LumenColors.Surface),
        ) {
            ChannelTileContent(channel, isTv, isFavorite, hasFailed)
        }
    }
}

@Composable
private fun ColumnScope.ChannelTileContent(
    channel: Channel,
    isTv: Boolean,
    isFavorite: Boolean,
    hasFailed: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isTv) 96.dp else 64.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LumenColors.SurfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (channel.logo.isNullOrBlank()) {
                Text(
                    text = channel.name.take(2).uppercase(),
                    color = LumenColors.TextSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
            } else {
                AsyncImage(
                    model = channel.logo,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isTv) 80.dp else 52.dp)
                        .padding(6.dp),
                )
            }
            if (hasFailed) {
                Surface(
                    color = LumenColors.Danger,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = stringResource(R.string.channel_stream_failed),
                        tint = Color.White,
                        modifier = Modifier.padding(2.dp).size(12.dp),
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
            val quality = channel.primaryStream?.quality
            if (!quality.isNullOrBlank()) {
                Surface(color = LumenColors.SurfaceVariant, shape = RoundedCornerShape(4.dp)) {
                    Text(
                        text = quality,
                        color = LumenColors.TextSecondary,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = stringResource(R.string.favorite_remove),
                    tint = LumenColors.Gold,
                    modifier = Modifier.size(14.dp),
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
    val tileModifier = if (focusRequester != null) modifier.focusRequester(focusRequester) else modifier
    if (isTv) {
        TvCard(onClick = onClick, modifier = tileModifier) {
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isTv) 112.dp else 88.dp)
            .background(
                Brush.linearGradient(
                    colors = listOf(LumenColors.SurfaceVariant, LumenColors.Surface),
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
                .size(if (isTv) 20.dp else 14.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color.White, LumenColors.Gold, LumenColors.GoldDeep),
                    ),
                ),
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
    val tileModifier = if (focusRequester != null) modifier.focusRequester(focusRequester) else modifier
    if (isTv) {
        TvCard(onClick = onClick, modifier = tileModifier) {
            CountryTileContent(country, isTv)
        }
    } else {
        Card(
            onClick = onClick,
            modifier = tileModifier,
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = LumenColors.Surface),
        ) {
            CountryTileContent(country, isTv)
        }
    }
}

@Composable
private fun ColumnScope.CountryTileContent(country: CountryInfo, isTv: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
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
