package com.myvoice.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.myvoice.app.ui.theme.voice
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val WAVES = 9

/**
 * The voice line while the microphone is on. It lies flat in silence and swings with the voice.
 *
 * @param level loudness from 0 to 1. It is read while drawing, so it can change on every frame.
 */
@Composable
fun VoiceWave(level: () -> Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.voice.listeningLine) {
    val phase by rememberInfiniteTransition(label = "voice wave").animateFloat(
        initialValue = 0f,
        targetValue = 2 * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = 4_000, easing = LinearEasing)),
        label = "phase",
    )
    val path = remember { Path() }
    Canvas(modifier) {
        val stroke = 15.dp.toPx()
        val middle = size.height / 2
        val swing = (middle - stroke / 2) * level().coerceIn(0f, 1f)
        if (swing == 0f) {
            // Nothing moves, and not reading the phase means that nothing is drawn again either.
            drawLine(color, Offset(0f, middle), Offset(size.width, middle), stroke)
            return@Canvas
        }
        val step = size.width / WAVES
        var x = -stroke
        var y = middle
        path.rewind()
        path.moveTo(x, y)
        for (i in 0..WAVES) {
            val nextX = i * step + step / 2
            val edge = sin(PI.toFloat() * (i + 0.5f) / (WAVES + 1))
            val height = swing * edge * (0.35f + 0.65f * abs(sin(i * 1.9f + phase)))
            val nextY = if (i % 2 == 0) middle - height else middle + height
            val between = (x + nextX) / 2
            path.cubicTo(between, y, between, nextY, nextX, nextY)
            x = nextX
            y = nextY
        }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
