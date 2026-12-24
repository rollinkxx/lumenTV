package com.rollinkxx.lumentv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.delay

/**
 * Gives the first focusable tile on a TV screen the initial focus. The requester can only take
 * focus after layout, so it retries briefly instead of failing on the first frame.
 */
@Composable
fun RequestInitialFocus(requester: FocusRequester, enabled: Boolean) {
    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        repeat(20) {
            if (runCatching { requester.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }
}
