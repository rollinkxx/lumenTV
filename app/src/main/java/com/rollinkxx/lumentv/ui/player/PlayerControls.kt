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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollinkxx.lumentv.ui.theme.LumenColors
import kotlin.math.roundToInt

/**
 * Vertical level slider for the player overlay. Touch drag/tap and D-pad both
 * change the value; the focus ring makes the active slider obvious on a TV.
 */
@Composable
fun VerticalLevelSlider(
    description: String,
    value: Float,
    onChange: (Float) -> Unit,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    trackHeight: Int = 160,
    glyph: @Composable (Color) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val clamped = value.coerceIn(0f, 1f)
    val step = 0.05f
    val accent = if (focused) LumenColors.Gold else LumenColors.TextSecondary

    fun emit(next: Float) = onChange(next.coerceIn(0f, 1f))

    Column(
        modifier = modifier
            .width(if (isTv) 78.dp else 64.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0x66000000))
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(if (isTv) 26.dp else 22.dp)) { glyph(accent) }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${(clamped * 100).roundToInt()}%",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .width(if (isTv) 40.dp else 34.dp)
                .height(trackHeight.dp)
                .graphicsLayer {
                    val scale = if (focused) 1.08f else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(50))
                .background(Color(0x66000000))
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) LumenColors.Gold else Color(0x55FFFFFF),
                    shape = RoundedCornerShape(50),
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
                    .background(
                        Brush.verticalGradient(
                            listOf(LumenColors.Gold, LumenColors.GoldDeep),
                        ),
                    ),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            color = if (focused) LumenColors.Gold else LumenColors.TextSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
        )
    }
}

enum class LevelKind { Brightness, Volume }

data class LevelIndicator(val kind: LevelKind, val value: Float)

/**
 * Small transient overlay shown while a vertical gesture changes brightness
 * or volume. It disappears a couple of seconds after the finger is lifted.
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
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xB3000000))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(26.dp)) {
            if (kind == LevelKind.Brightness) {
                BrightnessGlyph(tint = LumenColors.Gold, modifier = Modifier.fillMaxSize())
            } else {
                VolumeGlyph(level = clamped, tint = LumenColors.Gold, modifier = Modifier.fillMaxSize())
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${(clamped * 100).roundToInt()}%",
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0x55FFFFFF)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(LumenColors.Gold),
            )
        }
    }
}
