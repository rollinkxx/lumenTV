package com.rollinkxx.lumentv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollinkxx.lumentv.ui.components.glassSurface
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes
import kotlin.math.roundToInt

/**
 * Vertical level slider for the TV overlay. Touch drag/tap and D-pad both
 * change the value; the focus ring makes the active slider obvious.
 */
@Composable
fun VerticalLevelSlider(
    description: String,
    value: Float,
    onChange: (Float) -> Unit,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    trackHeight: Int = 150,
    glyph: @Composable (Color) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val clamped = value.coerceIn(0f, 1f)
    val step = 0.05f
    val accent = if (focused) LumenColors.Cyan else Color.White

    fun emit(next: Float) = onChange(next.coerceIn(0f, 1f))

    Column(
        modifier = modifier
            .width(if (isTv) 78.dp else 64.dp)
            .glassSurface(LumenShapes.XLarge, alpha = 0.72f)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(if (isTv) 22.dp else 20.dp)) { glyph(accent) }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .width(if (isTv) 18.dp else 16.dp)
                .height(trackHeight.dp)
                .graphicsLayer {
                    val scale = if (focused) 1.06f else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .clip(LumenShapes.Pill)
                .background(Color.White.copy(alpha = 0.20f))
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) LumenColors.Cyan else Color.White.copy(alpha = 0.25f),
                    shape = LumenShapes.Pill,
                )
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
                }
                .focusable()
                .onFocusChanged { focused = it.isFocused }
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionUp, Key.DirectionRight -> {
                            emit(clamped + step)
                            true
                        }

                        Key.DirectionDown, Key.DirectionLeft -> {
                            emit(clamped - step)
                            true
                        }

                        else -> false
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        emit(1f - offset.y / size.height.coerceAtLeast(1))
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        emit(1f - change.position.y / size.height.coerceAtLeast(1))
                    }
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(clamped.coerceAtLeast(0.02f))
                    .clip(LumenShapes.Pill)
                    .background(LumenColors.Cyan),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${(clamped * 100).roundToInt()}%",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = description,
            color = LumenColors.TextSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

enum class LevelKind { Brightness, Volume }

data class LevelIndicator(val kind: LevelKind, val value: Float)

/**
 * Transient glass panel shown while a vertical gesture changes brightness or
 * volume: 20 dp icon, 6x64 dp cyan bar and the percentage below.
 */
@Composable
fun PlayerLevelIndicator(
    kind: LevelKind,
    value: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = value.coerceIn(0f, 1f)
    Column(
        modifier = modifier
            .glassSurface(LumenShapes.XLarge, alpha = 0.82f)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(20.dp)) {
            if (kind == LevelKind.Brightness) {
                BrightnessGlyph(tint = Color.White, modifier = Modifier.fillMaxSize())
            } else {
                VolumeGlyph(
                    level = clamped,
                    tint = Color.White,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(Color.White.copy(alpha = 0.20f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(clamped.coerceAtLeast(0.02f))
                    .clip(RoundedCornerShape(99.dp))
                    .background(LumenColors.Cyan),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${(clamped * 100).roundToInt()}%",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Text label for the current level kind, used in accessibility output. */
@Composable
fun levelLabel(kind: LevelKind): String = stringResource(
    when (kind) {
        LevelKind.Brightness -> com.rollinkxx.lumentv.R.string.player_brightness
        LevelKind.Volume -> com.rollinkxx.lumentv.R.string.player_volume
    },
)
