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
