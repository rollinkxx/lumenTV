package com.rollinkxx.lumentv.ui.components

import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.tv.material3.Button as TvButton

@Composable
fun ActionButton(
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (isTv) {
        TvButton(onClick = onClick, modifier = modifier) { content() }
    } else {
        Button(onClick = onClick, modifier = modifier) { content() }
    }
}
