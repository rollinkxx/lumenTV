package com.rollinkxx.lumentv.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun BrightnessGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension * 0.22f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = tint, radius = radius, center = center)
        val rayStart = radius * 1.55f
        val rayEnd = radius * 2.15f
        val stroke = size.minDimension * 0.09f
        repeat(8) { index ->
            val angle = Math.toRadians(index * 45.0)
            val dx = kotlin.math.cos(angle).toFloat()
            val dy = kotlin.math.sin(angle).toFloat()
            drawLine(
                color = tint,
                start = Offset(center.x + dx * rayStart, center.y + dy * rayStart),
                end = Offset(center.x + dx * rayEnd, center.y + dy * rayEnd),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun MinimizeGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.09f
        val big = size.minDimension
        drawRect(
            color = tint,
            topLeft = Offset(big * 0.08f, big * 0.16f),
            size = Size(big * 0.84f, big * 0.68f),
            style = Stroke(width = stroke),
        )
        drawRect(
            color = tint,
            topLeft = Offset(big * 0.50f, big * 0.50f),
            size = Size(big * 0.42f, big * 0.34f),
        )
    }
}

@Composable
fun VolumeGlyph(level: Float, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val speaker = Path().apply {
            moveTo(width * 0.08f, height * 0.36f)
            lineTo(width * 0.28f, height * 0.36f)
            lineTo(width * 0.52f, height * 0.14f)
            lineTo(width * 0.52f, height * 0.86f)
            lineTo(width * 0.28f, height * 0.64f)
            lineTo(width * 0.08f, height * 0.64f)
            close()
        }
        drawPath(speaker, tint)
        val stroke = size.minDimension * 0.08f
        if (level <= 0.01f) {
            drawLine(
                color = tint,
                start = Offset(width * 0.64f, height * 0.34f),
                end = Offset(width * 0.92f, height * 0.66f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(width * 0.92f, height * 0.34f),
                end = Offset(width * 0.64f, height * 0.66f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        } else {
            val arcs = if (level > 0.6f) 2 else 1
            repeat(arcs) { index ->
                val inset = width * (0.58f + index * 0.16f)
                drawArc(
                    color = tint,
                    startAngle = -50f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(inset, height * 0.5f - (width - inset)),
                    size = Size((width - inset) * 2f, (width - inset) * 2f),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
fun PlayGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.16f)
            lineTo(size.width * 0.82f, size.height * 0.5f)
            lineTo(size.width * 0.28f, size.height * 0.84f)
            close()
        }
        drawPath(path, tint)
    }
}

@Composable
fun PauseGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val barWidth = size.width * 0.22f
        val top = size.height * 0.18f
        val height = size.height * 0.64f
        drawRect(
            color = tint,
            topLeft = Offset(size.width * 0.28f, top),
            size = Size(barWidth, height),
        )
        drawRect(
            color = tint,
            topLeft = Offset(size.width * 0.54f, top),
            size = Size(barWidth, height),
        )
    }
}

@Composable
fun SkipGlyph(tint: Color, modifier: Modifier = Modifier, forward: Boolean) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.09f
        val centerY = size.height / 2f
        val tipX = if (forward) size.width * 0.74f else size.width * 0.26f
        val baseX = if (forward) size.width * 0.26f else size.width * 0.74f
        val path = Path().apply {
            moveTo(baseX, size.height * 0.2f)
            lineTo(tipX, centerY)
            lineTo(baseX, size.height * 0.8f)
            close()
        }
        drawPath(path, tint)
        val barX = if (forward) size.width * 0.78f else size.width * 0.16f
        drawLine(
            color = tint,
            start = Offset(barX, size.height * 0.2f),
            end = Offset(barX, size.height * 0.8f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun AspectGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        drawRect(
            color = tint,
            topLeft = Offset(size.width * 0.1f, size.height * 0.26f),
            size = Size(size.width * 0.8f, size.height * 0.48f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = Offset(size.width * 0.34f, size.height * 0.36f),
            end = Offset(size.width * 0.34f, size.height * 0.64f),
            strokeWidth = stroke,
        )
        drawLine(
            color = tint,
            start = Offset(size.width * 0.66f, size.height * 0.36f),
            end = Offset(size.width * 0.66f, size.height * 0.64f),
            strokeWidth = stroke,
        )
    }
}

@Composable
fun FullscreenGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.09f
        val short = size.minDimension * 0.3f
        val inset = size.minDimension * 0.14f
        val max = size.minDimension - inset
        drawLine(tint, Offset(inset, inset), Offset(inset + short, inset), stroke, StrokeCap.Round)
        drawLine(tint, Offset(inset, inset), Offset(inset, inset + short), stroke, StrokeCap.Round)
        drawLine(tint, Offset(max, inset), Offset(max - short, inset), stroke, StrokeCap.Round)
        drawLine(tint, Offset(max, inset), Offset(max, inset + short), stroke, StrokeCap.Round)
        drawLine(tint, Offset(inset, max), Offset(inset + short, max), stroke, StrokeCap.Round)
        drawLine(tint, Offset(inset, max), Offset(inset, max - short), stroke, StrokeCap.Round)
        drawLine(tint, Offset(max, max), Offset(max - short, max), stroke, StrokeCap.Round)
        drawLine(tint, Offset(max, max), Offset(max, max - short), stroke, StrokeCap.Round)
    }
}

@Composable
fun PipGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        drawRect(
            color = tint,
            topLeft = Offset(size.width * 0.1f, size.height * 0.2f),
            size = Size(size.width * 0.8f, size.height * 0.6f),
            style = Stroke(width = stroke),
        )
        drawRect(
            color = tint,
            topLeft = Offset(size.width * 0.5f, size.height * 0.5f),
            size = Size(size.width * 0.34f, size.height * 0.24f),
        )
    }
}

@Composable
fun LockGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        drawRect(
            color = tint,
            topLeft = Offset(size.width * 0.24f, size.height * 0.44f),
            size = Size(size.width * 0.52f, size.height * 0.38f),
        )
        drawArc(
            color = tint,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(size.width * 0.32f, size.height * 0.18f),
            size = Size(size.width * 0.36f, size.height * 0.4f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun PlaylistGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        val left = size.width * 0.16f
        val right = size.width * 0.84f
        listOf(0.26f, 0.5f, 0.74f).forEachIndexed { index, fraction ->
            val end = if (index == 2) size.width * 0.6f else right
            drawLine(
                color = tint,
                start = Offset(left, size.height * fraction),
                end = Offset(end, size.height * fraction),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
