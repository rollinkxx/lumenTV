package com.rollinkxx.lumentv.ui.browse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.ChannelFilter
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.components.ChannelRow
import com.rollinkxx.lumentv.ui.components.LumenChip
import com.rollinkxx.lumentv.ui.components.LumenLogo
import com.rollinkxx.lumentv.ui.components.SectionLabel
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes

/**
 * Short channel count for the drawer caption: 2833 stays as is, 13562 becomes
 * "13,5 rb channel" so the subtitle never needs an ellipsis.
 */
@Composable
fun compactChannelCount(count: Int): String {
    if (count < 1_000) return stringResource(R.string.channel_count, count)
    val tenths = count / 100
    val value = "${tenths / 10},${tenths % 10}"
    return stringResource(R.string.browse_channel_count_compact, value)
}

/** Power glyph of the red shutdown button. */
@Composable
fun PowerGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.12f
        drawArc(
            color = tint,
            startAngle = -60f,
            sweepAngle = 300f,
            useCenter = false,
            topLeft = Offset(size.width * 0.12f, size.height * 0.12f),
            size = Size(size.width * 0.76f, size.height * 0.76f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = tint,
            start = Offset(size.width / 2f, size.height * 0.04f),
            end = Offset(size.width / 2f, size.height * 0.46f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Drawer header: logo on the left, the 56 dp country pill and the red power
 * button on the right, on the darker header surface.
 */
@Composable
fun BrowseHeader(
    countryLabel: String,
    onCountry: () -> Unit,
    onPower: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onCountryLayout: ((TextLayoutResult) -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(BrowseMetrics.HeaderHeight)
            .background(LumenColors.Header)
            .testTag(TestTags.BROWSE_HEADER)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            SquareIconButton(
                icon = Icons.Filled.ArrowBack,
                description = stringResource(R.string.back),
                onClick = onBack,
                tag = TestTags.BACK_BUTTON,
            )
            Spacer(Modifier.width(10.dp))
        }
        LumenLogo(size = 36.dp, corner = 12.dp)
        Spacer(Modifier.weight(1f))
        CountryPill(
            label = countryLabel,
            onClick = onCountry,
            onTextLayout = onCountryLayout,
            focusRequester = focusRequester,
        )
        Spacer(Modifier.width(12.dp))
        val powerDescription = stringResource(R.string.header_power)
        Surface(
            onClick = onPower,
            shape = LumenShapes.Circle,
            color = LumenColors.Power,
            modifier = Modifier
                .size(BrowseMetrics.PowerButton)
                .testTag(TestTags.POWER_BUTTON)
                .semantics { contentDescription = powerDescription },
        ) {
            Box(contentAlignment = Alignment.Center) {
                PowerGlyph(tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun CountryPill(
    label: String,
    onClick: () -> Unit,
    onTextLayout: ((TextLayoutResult) -> Unit)?,
    focusRequester: FocusRequester? = null,
) {
    val description = stringResource(R.string.header_country)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(BrowseMetrics.CountryPillCorner),
        color = LumenColors.Primary,
        contentColor = Color.White,
        modifier = Modifier
            .height(BrowseMetrics.CountryPillHeight)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .testTag(TestTags.COUNTRY_PILL)
            .semantics { contentDescription = description },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = onTextLayout,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun SquareIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tag: String? = null,
    size: Dp = BrowseMetrics.HeaderActionButton,
) {
    Surface(
        onClick = onClick,
        shape = LumenShapes.Large,
        color = Color.Transparent,
        contentColor = Color.White,
        border = BorderStroke(1.dp, LumenColors.Outline),
        modifier = Modifier
            .size(size)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Feed variants of the selected channel, scrolled horizontally. */
@Composable
fun VariantPillRow(
    variants: List<ChannelVariant>,
    selectedIndex: Int,
    onSelect: (ChannelVariant) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().testTag(TestTags.VARIANT_ROW),
    ) {
        items(variants, key = { variant -> variant.index }) { variant ->
            val active = variant.index == selectedIndex
            Surface(
                onClick = { onSelect(variant) },
                shape = LumenShapes.VariantPill,
                color = if (active) LumenColors.Primary else LumenColors.PanelRaised,
                contentColor = Color.White,
                border = if (active) null else BorderStroke(1.dp, LumenColors.Outline),
                modifier = Modifier
                    .height(BrowseMetrics.VariantPillHeight)
                    .testTag(
                        if (active) TestTags.VARIANT_PILL_ACTIVE else TestTags.VARIANT_PILL,
                    ),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = variant.label,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private data class RailItem(
    val icon: ImageVector,
    val descriptionRes: Int,
    val onClick: () -> Unit,
)

/** 48 dp icon rail on the left edge of the drawer content. */
@Composable
fun BrowseRail(
    onSearch: () -> Unit,
    onReload: () -> Unit,
    onCategories: () -> Unit,
    onFavorites: () -> Unit,
    onSettings: () -> Unit,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        RailItem(Icons.Filled.Search, R.string.rail_search, onSearch),
        RailItem(Icons.Filled.Refresh, R.string.rail_reload, onReload),
        RailItem(Icons.Filled.List, R.string.rail_categories, onCategories),
        RailItem(Icons.Filled.Favorite, R.string.rail_favorites, onFavorites),
        RailItem(Icons.Filled.Settings, R.string.rail_settings, onSettings),
        RailItem(Icons.Filled.Info, R.string.rail_info, onInfo),
    )
    Column(
        modifier = modifier.width(BrowseMetrics.RailWidth),
        verticalArrangement = Arrangement.spacedBy(BrowseMetrics.RailGap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items.forEach { item ->
            SquareIconButton(
                icon = item.icon,
                description = stringResource(item.descriptionRes),
                onClick = item.onClick,
                tag = TestTags.BROWSE_RAIL_ITEM,
                size = BrowseMetrics.RailButton,
            )
        }
    }
}

/**
 * Channel browser used by the floating TV drawer, the full-screen phone list
 * and the player playlist. It owns the transient list filters (live only,
 * favourite group, server) because they only reshape the list the caller
 * already handed over.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowsePanel(
    isTv: Boolean,
    title: String,
    subtitle: String,
    countryLabel: String,
    filter: ChannelFilter,
    onFilter: (ChannelFilter) -> Unit,
    channels: List<Channel>,
    totalCount: Int,
    isLoading: Boolean,
    hasError: Boolean,
    favorites: Set<String>,
    failed: Set<String>,
    deviceVerified: Set<String>,
    currentChannelId: String?,
    onReload: () -> Unit,
    onOpenChannel: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSearch: () -> Unit,
    onCategories: () -> Unit,
    onFavorites: () -> Unit,
    onSettings: () -> Unit,
    onInfo: () -> Unit,
    onPower: () -> Unit,
    onCountry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenVariant: ((Channel, Int) -> Unit)? = null,
    listTag: String? = null,
    rowTag: String = TestTags.CHANNEL_TILE,
    showRail: Boolean = isTv,
    showVariants: Boolean = true,
    showReloadFooter: Boolean = !isTv,
    headerContent: (@Composable () -> Unit)? = null,
    initialFocusRequester: FocusRequester? = null,
    onBack: (() -> Unit)? = null,
    channelsLabel: String? = null,
    leadingContent: (LazyListScope.() -> Unit)? = null,
    leadingContentFirst: Boolean = false,
) {
    var liveOnly by remember { mutableStateOf(false) }
    var server by remember { mutableStateOf<String?>(null) }
    var favoriteGroup by remember { mutableStateOf<String?>(null) }
    var editFavorites by remember { mutableStateOf(false) }

    val servers = remember(channels) {
        channels.asSequence()
            .flatMap { channel -> channel.streams.asSequence().mapNotNull { it.source } }
            .distinct()
            .take(SERVER_LIMIT)
            .toList()
    }
    val favoriteGroups = remember(favorites, channels) {
        channels.asSequence()
            .filter { it.id in favorites }
            .mapNotNull { it.country }
            .distinct()
            .take(GROUP_LIMIT)
            .toList()
    }
    val visible = remember(channels, liveOnly, server, favoriteGroup, favorites) {
        channels.asSequence()
            .filter { channel ->
                !liveOnly || channel.isVerified
            }
            .filter { channel ->
                server == null || channel.streams.any { it.source == server }
            }
            .filter { channel ->
                favoriteGroup == null || (channel.id in favorites && channel.country == favoriteGroup)
            }
            .toList()
    }

    // The drawer highlights the channel that is on air, otherwise the first
    // channel that offers more than one feed so the variant row is useful.
    val selectedChannel = remember(visible, currentChannelId) {
        visible.firstOrNull { it.id == currentChannelId }
            ?: visible.firstOrNull { it.streams.size > 1 }
            ?: visible.firstOrNull()
    }
    val variants = remember(selectedChannel) { channelVariants(selectedChannel) }
    var variantIndex by remember(selectedChannel?.id) { mutableStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        if (headerContent != null) {
            headerContent()
        } else {
            BrowseHeader(
                countryLabel = countryLabel,
                onCountry = onCountry,
                onPower = onPower,
                onBack = onBack,
                focusRequester = initialFocusRequester,
            )
        }
        if (showVariants && variants.isNotEmpty()) {
            VariantPillRow(
                variants = variants,
                selectedIndex = variantIndex,
                onSelect = { variant ->
                    variantIndex = variant.index
                    val channel = selectedChannel
                    if (channel != null) {
                        if (onOpenVariant != null) {
                            onOpenVariant(channel, variant.index)
                        } else {
                            onOpenChannel(channel)
                        }
                    }
                },
            )
        }
        PanelCaption(title = title, subtitle = subtitle)
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showRail) {
                BrowseRail(
                    onSearch = onSearch,
                    onReload = onReload,
                    onCategories = onCategories,
                    onFavorites = onFavorites,
                    onSettings = onSettings,
                    onInfo = onInfo,
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                )
            }
            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = onReload,
                modifier = Modifier.weight(1f).fillMaxSize(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = if (showRail) 8.dp else 12.dp,
                        end = 12.dp,
                        bottom = 20.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(BrowseMetrics.RowGap),
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (listTag != null) Modifier.testTag(listTag) else Modifier),
                ) {
                    if (leadingContentFirst && leadingContent != null) leadingContent()
                    item(key = "pills") { FilterPills(filter, onFilter, isTv) }
                    item(key = "live") { LiveToggle(liveOnly) { liveOnly = it } }
                    if (favorites.isNotEmpty()) {
                        item(key = "favorite-groups") {
                            FavoriteGroupRow(
                                groups = favoriteGroups,
                                selected = favoriteGroup,
                                onSelect = { favoriteGroup = it },
                            )
                        }
                    }
                    if (servers.isNotEmpty()) {
                        item(key = "servers") {
                            ServerRow(
                                servers = servers,
                                selected = server,
                                onSelect = { server = it },
                            )
                        }
                    }
                    if (favorites.isNotEmpty()) {
                        item(key = "favorite-banner") {
                            FavoriteBanner(
                                count = favorites.size,
                                editing = editFavorites,
                                onToggle = { editFavorites = !editFavorites },
                            )
                        }
                    }
                    if (!leadingContentFirst && leadingContent != null) leadingContent()
                    if (!channelsLabel.isNullOrBlank()) {
                        item(key = "channels-label") {
                            SectionLabel(
                                text = channelsLabel,
                                trailing = stringResource(
                                    R.string.browse_showing,
                                    visible.size,
                                    totalCount,
                                ),
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                            )
                        }
                    }
                    when {
                        hasError -> item(key = "error") {
                            Text(
                                text = stringResource(R.string.browse_error),
                                color = LumenColors.SoftRed,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }

                        isLoading && visible.isEmpty() -> item(key = "loading") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    color = LumenColors.Accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.browse_loading),
                                    color = LumenColors.TextSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }

                        visible.isEmpty() -> item(key = "empty") {
                            Text(
                                text = stringResource(R.string.channel_list_empty),
                                color = LumenColors.TextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    }
                    items(items = visible, key = { channel -> channel.id }) { channel ->
                        ChannelRow(
                            channel = channel,
                            isTv = isTv,
                            isFavorite = channel.id in favorites,
                            selected = channel.id == selectedChannel?.id,
                            streaming = channel.id == currentChannelId,
                            hasFailed = channel.id in failed,
                            isDeviceVerified = channel.id in deviceVerified,
                            editMode = editFavorites,
                            onRemove = { onToggleFavorite(channel.id) },
                            onClick = { onOpenChannel(channel) },
                            modifier = Modifier.testTag(rowTag),
                        )
                    }
                }
            }
        }
        if (showReloadFooter) {
            ReloadPlaylistButton(onClick = onReload)
        }
    }
}

/** List title and count, pinned above the channel rows. */
@Composable
private fun PanelCaption(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = LumenColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).testTag(TestTags.BROWSE_TITLE),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = subtitle,
            color = LumenColors.TextSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            modifier = Modifier.testTag(TestTags.BROWSE_SUBTITLE),
        )
    }
}

/** Full-width reload action at the bottom of the phone list. */
@Composable
private fun ReloadPlaylistButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = LumenShapes.Large,
        color = LumenColors.Primary,
        contentColor = Color.White,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .height(56.dp)
            .testTag(TestTags.RELOAD_PLAYLIST),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.reload_playlist),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FilterPills(
    filter: ChannelFilter,
    onFilter: (ChannelFilter) -> Unit,
    isTv: Boolean,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item {
            LumenChip(
                text = stringResource(R.string.filter_verified),
                selected = filter == ChannelFilter.VERIFIED,
                isTv = isTv,
                onClick = { onFilter(ChannelFilter.VERIFIED) },
                accent = LumenColors.Primary,
                modifier = Modifier.testTag(TestTags.FILTER_VERIFIED),
            )
        }
        item {
            LumenChip(
                text = stringResource(R.string.filter_indonesia),
                selected = filter == ChannelFilter.INDONESIA,
                isTv = isTv,
                onClick = { onFilter(ChannelFilter.INDONESIA) },
                accent = LumenColors.Primary,
                modifier = Modifier.testTag(TestTags.FILTER_INDONESIA),
            )
        }
        item {
            LumenChip(
                text = stringResource(R.string.filter_all),
                selected = filter == ChannelFilter.ALL,
                isTv = isTv,
                onClick = { onFilter(ChannelFilter.ALL) },
                accent = LumenColors.Green,
                modifier = Modifier.testTag(TestTags.FILTER_ALL),
            )
        }
    }
}

@Composable
private fun LiveToggle(liveOnly: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.filter_live),
                color = LumenColors.TextLight,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.filter_live_hint),
                color = LumenColors.TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = liveOnly,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LumenColors.BackgroundDeep,
                checkedTrackColor = LumenColors.Primary,
            ),
            modifier = Modifier.height(28.dp),
        )
    }
}

@Composable
private fun FavoriteGroupRow(
    groups: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item {
            LumenChip(
                text = stringResource(R.string.favorites_group_all),
                selected = selected == null,
                isTv = false,
                onClick = { onSelect(null) },
                accent = LumenColors.Primary,
            )
        }
        items(groups) { code ->
            LumenChip(
                text = code,
                selected = selected == code,
                isTv = false,
                onClick = { onSelect(code) },
                accent = LumenColors.Primary,
            )
        }
    }
}

@Composable
private fun ServerRow(servers: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item {
            Surface(
                onClick = { onSelect(null) },
                shape = LumenShapes.Pill,
                color = if (selected == null) LumenColors.SelectedRow else LumenColors.PanelRaised,
            ) {
                Text(
                    text = stringResource(R.string.server_all),
                    color = if (selected == null) Color.White else LumenColors.LightBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        items(servers) { source ->
            LumenChip(
                text = source,
                selected = selected == source,
                isTv = false,
                onClick = { onSelect(if (selected == source) null else source) },
                accent = LumenColors.LightBlue,
            )
        }
    }
}

@Composable
private fun FavoriteBanner(count: Int, editing: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LumenColors.PanelRaised, LumenShapes.Medium)
            .border(1.dp, LumenColors.Outline, LumenShapes.Medium)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.favorites_manage, count),
            color = LumenColors.TextLight,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Surface(
            onClick = onToggle,
            shape = LumenShapes.Pill,
            color = if (editing) LumenColors.Primary else LumenColors.PanelRaised,
        ) {
            Text(
                text = stringResource(
                    if (editing) R.string.favorites_done else R.string.favorites_edit,
                ),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

private const val SERVER_LIMIT = 6
private const val GROUP_LIMIT = 5

/** Header and rail actions shared by the screens that host a browser panel. */
data class BrowseActions(
    val onSearch: () -> Unit = {},
    val onCategories: () -> Unit = {},
    val onFavorites: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onInfo: () -> Unit = {},
    val onExit: () -> Unit = {},
)
