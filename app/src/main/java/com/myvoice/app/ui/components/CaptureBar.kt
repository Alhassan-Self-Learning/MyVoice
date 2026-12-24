package com.myvoice.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val SideMargin = 16.dp

/** The way into a new dump. The voice line runs down from the list above and through the bar. */
@Composable
fun CaptureBar(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val container = MaterialTheme.colorScheme.tertiary
    val ink = MaterialTheme.colorScheme.onTertiary
    Surface(
        onClick = onClick,
        modifier = modifier
            .padding(horizontal = SideMargin)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .semantics { role = Role.Button },
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = ink,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 76.dp)
                .drawWithCache {
                    val dp = density
                    val path = restingLine(size.width / dp, size.height / dp)
                    val stroke = Stroke(LineWidth.value, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val direction = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                    onDrawBehind {
                        withTransform({
                            scale(direction, 1f)
                            scale(dp, dp, Offset.Zero)
                        }) { drawPath(path, ink, style = stroke) }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .padding(start = 46.dp)
                    .background(container)
                    .padding(horizontal = 12.dp),
            )
        }
    }
}

/** In dp: down from the list, along the middle, one small wave, and out at the far edge. */
private fun restingLine(width: Float, height: Float) = Path().apply {
    val x = (LineInset - SideMargin).value
    val middle = height / 2
    moveTo(x, 0f)
    lineTo(x, middle - 16)
    cubicTo(x, middle - 4, x + 6, middle, x + 16, middle)
    lineTo(width - 132, middle)
    relativeCubicTo(10f, 0f, 9f, -12f, 16f, -12f)
    relativeCubicTo(8f, 0f, 5f, 24f, 13f, 24f)
    relativeCubicTo(8f, 0f, 5f, -32f, 13f, -32f)
    relativeCubicTo(8f, 0f, 5f, 40f, 13f, 40f)
    relativeCubicTo(8f, 0f, 6f, -28f, 13f, -28f)
    relativeCubicTo(7f, 0f, 6f, 8f, 16f, 8f)
    lineTo(width, middle)
}
