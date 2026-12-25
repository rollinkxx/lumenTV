package com.rollinkxx.lumentv.ui.browse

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.rollinkxx.lumentv.ui.components.StatusPill
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Short channel count for the 330/360 dp header: 2833 stays as is, 13562 becomes
 * "13,5 rb channel" so the subtitle never needs an ellipsis.
 */
@Composable
fun compactChannelCount(count: Int): String {
    if (count < 1_000) return stringResource(R.string.channel_count, count)
    val tenths = count / 100
    val value = "${tenths / 10},${tenths % 10}"
    return stringResource(R.string.browse_channel_count_compact, value)
}

/** Digital clock in the drawer header, refreshed once per second. */
@Composable
fun BrowseClock(modifier: Modifier = Modifier) {
    fun readClock(): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
    var now by remember { mutableStateOf(readClock()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = readClock()
            delay(1_000)
        }
    }
    Text(
        text = now,
        color = LumenColors.Accent,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
private fun HeaderAction(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp = 34.dp,
) {
    Surface(
        onClick = onClick,
        shape = LumenShapes.Circle,
        color = Color.White.copy(alpha = 0.08f),
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = LumenColors.TextLight,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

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

/** Logo, category/search/favourite/settings/power actions and the clock. */
@Composable
fun BrowseHeader(
    title: String,
    subtitle: String?,
    onSearch: () -> Unit,
    onCategories: () -> Unit,
    onFavorites: () -> Unit,
    onSettings: () -> Unit,
    onPower: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    showActions: Boolean = true,
    subtitleSize: TextUnit = 10.sp,
    onTitleLayout: ((TextLayoutResult) -> Unit)? = null,
    onSubtitleLayout: ((TextLayoutResult) -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Surface(
                    onClick = onBack,
                    shape = LumenShapes.Circle,
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.size(30.dp).testTag(TestTags.BACK_BUTTON),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = LumenColors.TextLight,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
            }
            LumenLogo(size = 28.dp)
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = LumenColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = onTitleLayout,
                    modifier = Modifier.testTag(TestTags.BROWSE_TITLE),
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = LumenColors.TextSecondary,
                        fontSize = subtitleSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = onSubtitleLayout,
                        modifier = Modifier.testTag(TestTags.BROWSE_SUBTITLE),
                    )
                }
            }
            BrowseClock(modifier = Modifier.padding(start = 6.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showActions) {
                HeaderAction(
                    Icons.Filled.List,
                    stringResource(R.string.header_categories),
                    onCategories,
                )
                Spacer(Modifier.width(5.dp))
                HeaderAction(Icons.Filled.Search, stringResource(R.string.rail_search), onSearch)
                Spacer(Modifier.width(5.dp))
                HeaderAction(
                    Icons.Filled.Favorite,
                    stringResource(R.string.rail_favorites),
                    onFavorites,
                )
                Spacer(Modifier.width(5.dp))
                HeaderAction(
                    Icons.Filled.Settings,
                    stringResource(R.string.rail_settings),
                    onSettings,
                )
                Spacer(Modifier.width(5.dp))
                Surface(
                    onClick = onPower,
                    shape = LumenShapes.Circle,
                    color = LumenColors.Danger.copy(alpha = 0.22f),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        PowerGlyph(tint = LumenColors.SoftRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(5.dp))
                trailing()
            }
        }
    }
}

private data class RailItem(
    val icon: ImageVector,
    val labelRes: Int,
    val descriptionRes: Int = labelRes,
    val onClick: () -> Unit,
)

/** 52 dp icon rail on the left edge of the TV drawer. */
@Composable
fun BrowseRail(
    onSearch: () -> Unit,
    onReload: () -> Unit,
    onCategories: () -> Unit,
    onFavorites: () -> Unit,
    onSettings: () -> Unit,
    onInfo: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    showLabels: Boolean = false,
) {
    val items = listOf(
        RailItem(Icons.Filled.Search, R.string.rail_search, onClick = onSearch),
        RailItem(
            Icons.Filled.Refresh,
            R.string.rail_reload_short,
            R.string.rail_reload,
            onClick = onReload,
        ),
        RailItem(Icons.Filled.List, R.string.rail_categories, onClick = onCategories),
        RailItem(Icons.Filled.Favorite, R.string.rail_favorites, onClick = onFavorites),
        RailItem(
            Icons.Filled.Settings,
            R.string.rail_settings_short,
            R.string.rail_settings,
            onClick = onSettings,
        ),
        RailItem(Icons.Filled.Info, R.string.rail_info, onClick = onInfo),
        RailItem(Icons.Filled.ExitToApp, R.string.rail_exit, onClick = onExit),
    )
    Column(
        modifier = modifier
            .width(52.dp)
            .padding(horizontal = 3.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { item ->
            Surface(
                onClick = item.onClick,
                shape = LumenShapes.Small,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .testTag(TestTags.BROWSE_RAIL_ITEM),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = stringResource(item.descriptionRes),
                        tint = LumenColors.TextLight,
                        modifier = Modifier.size(22.dp),
                    )
                    if (showLabels) {
                        Text(
                            text = stringResource(item.labelRes),
                            color = LumenColors.TextLight,
                            fontSize = 10.sp,
                            maxLines = 1,
                            modifier = Modifier.testTag(TestTags.BROWSE_RAIL_LABEL),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Channel browser used by the TV drawer and by the full-screen phone screen.
 * The panel owns the transient list filters (live only, favourite group, server)
 * because they only reshape the list the caller already handed over.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowsePanel(
    isTv: Boolean,
    title: String,
    subtitle: String,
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
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    listTag: String? = null,
    rowTag: String? = null,
    showRail: Boolean = isTv,
    showActions: Boolean = true,
    subtitleSize: TextUnit = 10.sp,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    channelsLabel: String? = null,
    leadingContent: (LazyListScope.() -> Unit)? = null,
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

    Column(modifier = modifier.fillMaxSize()) {
        BrowseHeader(
            title = title,
            subtitle = subtitle,
            onSearch = onSearch,
            onCategories = onCategories,
            onFavorites = onFavorites,
            onSettings = onSettings,
            onPower = onExit,
            onBack = onBack,
            showActions = showActions,
            subtitleSize = subtitleSize,
            modifier = Modifier.padding(start = 14.dp, end = 12.dp, top = 12.dp),
            trailing = if (onClose != null) {
                { HeaderAction(Icons.Filled.List, stringResource(R.string.browse_close), onClose) }
            } else {
                null
            },
        )
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showRail) {
                BrowseRail(
                    onSearch = onSearch,
                    onReload = onReload,
                    onCategories = onCategories,
                    onFavorites = onFavorites,
                    onSettings = onSettings,
                    onInfo = onInfo,
                    onExit = onExit,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                    showLabels = false,
                )
            }
            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = onReload,
                modifier = Modifier.weight(1f).fillMaxSize(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (listTag != null) Modifier.testTag(listTag) else Modifier),
                ) {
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
                    if (leadingContent != null) {
                        leadingContent()
                    }
                    if (!channelsLabel.isNullOrBlank()) {
                        item(key = "channels-label") {
                            SectionLabel(
                                text = channelsLabel,
                                trailing = stringResource(
                                    R.string.browse_showing,
                                    visible.size,
                                    totalCount,
                                ),
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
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
                            streaming = channel.id == currentChannelId,
                            hasFailed = channel.id in failed,
                            isDeviceVerified = channel.id in deviceVerified,
                            editMode = editFavorites,
                            onRemove = { onToggleFavorite(channel.id) },
                            onClick = { onOpenChannel(channel) },
                            modifier = if (rowTag != null) Modifier.testTag(rowTag) else Modifier,
                        )
                    }
                }
            }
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
        contentPadding = PaddingValues(vertical = 6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item {
            LumenChip(
                text = stringResource(R.string.filter_verified),
                selected = filter == ChannelFilter.VERIFIED,
                isTv = isTv,
                onClick = { onFilter(ChannelFilter.VERIFIED) },
                accent = LumenColors.Accent,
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
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = liveOnly,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LumenColors.BackgroundDeep,
                checkedTrackColor = LumenColors.Green,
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
                accent = LumenColors.Green,
            )
        }
        items(groups) { code ->
            LumenChip(
                text = code,
                selected = selected == code,
                isTv = false,
                onClick = { onSelect(code) },
                accent = LumenColors.Green,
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
                color = if (selected == null) LumenColors.Blue else LumenColors.PanelRaised,
            ) {
                Text(
                    text = stringResource(R.string.server_all),
                    color = if (selected == null) Color.White else LumenColors.LightBlue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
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
            .padding(vertical = 4.dp)
            .background(LumenColors.Primary.copy(alpha = 0.16f), LumenShapes.Medium)
            .border(1.dp, LumenColors.Primary.copy(alpha = 0.35f), LumenShapes.Medium)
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
            color = if (editing) LumenColors.Green else LumenColors.PrimaryDeep,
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
