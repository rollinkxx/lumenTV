package com.rollinkxx.lumentv.ui.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes

/**
 * Geometry of the floating channel drawer. The instrumented layout tests read the
 * same values, so a visual change cannot silently drift away from the spec.
 */
object BrowseMetrics {
    const val DRAWER_WIDTH_FRACTION = 0.47f

    val DrawerMargin = 16.dp
    val DrawerCorner = 24.dp
    val HeaderHeight = 96.dp
    val CountryPillHeight = 56.dp
    val CountryPillCorner = 28.dp
    val PowerButton = 56.dp
    val HeaderActionButton = 38.dp

    val RailWidth = 48.dp
    val RailButton = 38.dp
    val RailGap = 10.dp

    val VariantPillHeight = 56.dp
    val VariantPillCorner = 12.dp

    val RowHeight = 88.dp
    val RowGap = 8.dp
    val RowPadding = 12.dp
    val RowLogo = 64.dp
    val RowCorner = 12.dp
    val SelectedBorder = 2.dp
}

/**
 * Floating drawer of the TV layout: 16 dp margin on every side, 47 percent of the
 * screen width, rounded corners over the content that stays visible on the right.
 */
fun Modifier.floatingDrawer(): Modifier = this
    .padding(BrowseMetrics.DrawerMargin)
    .fillMaxWidth(BrowseMetrics.DRAWER_WIDTH_FRACTION)
    .fillMaxHeight()
    .clip(LumenShapes.Drawer)
    .background(LumenColors.Panel)
