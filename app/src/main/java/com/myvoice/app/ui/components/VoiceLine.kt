package com.myvoice.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.myvoice.app.ui.theme.voice

/**
 * The shapes the voice line bends into, one for each kind of thing the app catches.
 *
 * Paths are in dp. The line enters at (0, -18) and leaves at (0, 18), so rows join without a gap.
 */
enum class LineMark(internal val path: String?) {
    /** The line passes straight through. */
    NONE(null),

    /** A dot where a dump begins. */
    START(null),
    TASK("M0 -18V-11A11 11 0 1 1 -0.01 -11M0 11V18"),
    DONE("M0 -18V-11M0 11V18"),

    /** An hourglass, for a task with a time. */
    REMINDER("M0 -18V-11H9L-9 11H9L-9 -11H0M0 11V18"),
    IDEA(
        "M0 -18C0 -11.2 1.8 -4.5 4.5 -0.1C7.2 4.3 10.8 6.3 13.5 5.9C16.3 5.5 18.1 2.8 18.1 0" +
            "C18.1 -2.8 16.3 -5.5 13.5 -5.9C10.8 -6.3 7.2 -4.3 4.5 0.1C1.8 4.5 0 11.2 0 18",
    ),
    NOTE("M0 -18V-10H6A5 5 0 0 1 6 0H-6A5 5 0 0 0 -6 10H0V18"),
    TALK(
        "M0 -18C0 -14 10 -15 10 -11C10 -6 -10 -7 -10 -2.5C-10 2 10 1 10 5.5C10 10 -8 9 -5 13" +
            "C-3.5 15 0 14.5 0 18",
    ),
}

private const val TICK = "M-5.5 0.5L-1.5 4.8L6 -4.5"

/** Distance from the start edge of the screen to the line. [CaptureBar] picks the line up here. */
internal val LineInset = 34.dp
internal val LineWidth = 3.dp
private val Gutter = 64.dp
private val TouchTarget = 48.dp
private val HalfMark = 18.dp
private val TopPadding = 12.dp

@Composable
private fun LineMark.color(): Color = with(MaterialTheme.voice) {
    when (this@color) {
        LineMark.NONE, LineMark.START -> MaterialTheme.colorScheme.onSurface
        LineMark.TASK, LineMark.DONE -> task
        LineMark.REMINDER -> reminder
        LineMark.IDEA -> idea
        LineMark.NOTE -> note
        LineMark.TALK -> talk
    }
}

/**
 * A row hanging on the voice line, which runs down the start edge and bends into [mark].
 * Rows placed directly under each other form one unbroken line.
 *
 * @param startsLine true for the first row, so that nothing is drawn above its mark.
 * @param firstLine the style of the first line of [content], which the mark sits level with.
 * @param markAction fills the 48 dp touch target over the mark, for marks that can be tapped.
 */
@Composable
fun LineRow(
    mark: LineMark,
    modifier: Modifier = Modifier,
    startsLine: Boolean = false,
    firstLine: TextStyle = MaterialTheme.typography.titleMedium,
    markAction: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val lineColor = MaterialTheme.colorScheme.onSurface
    val markColor = mark.color()
    val tickColor = MaterialTheme.colorScheme.surface
    val firstLineHeight = with(LocalDensity.current) { firstLine.lineHeight.toDp() }
    val center = (TopPadding + firstLineHeight / 2).coerceAtLeast(TouchTarget / 2)

    Row(
        modifier
            .fillMaxWidth()
            .drawWithCache {
                val path = mark.path?.let { PathParser().parsePathString(it).toPath() }
                val tick = if (mark == LineMark.DONE) PathParser().parsePathString(TICK).toPath() else null
                val rtl = layoutDirection == LayoutDirection.Rtl
                val x = if (rtl) size.width - LineInset.toPx() else LineInset.toPx()
                val y = center.toPx()
                val gap = if (path == null) 0f else HalfMark.toPx()
                val dp = density
                val markStroke = Stroke(LineWidth.value, cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    if (!startsLine) {
                        drawLine(lineColor, Offset(x, 0f), Offset(x, y - gap), LineWidth.toPx())
                    }
                    drawLine(lineColor, Offset(x, y + gap), Offset(x, size.height), LineWidth.toPx())
                    if (mark == LineMark.START) drawCircle(markColor, 7.dp.toPx(), Offset(x, y))
                    if (tick != null) drawCircle(markColor, 12.5.dp.toPx(), Offset(x, y))
                    withTransform({
                        translate(x, y)
                        scale(if (rtl) -dp else dp, dp, Offset.Zero)
                    }) {
                        if (path != null) drawPath(path, markColor, style = markStroke)
                    }
                    // A tick reads the same way in every language, so it is never mirrored.
                    withTransform({
                        translate(x, y)
                        scale(dp, dp, Offset.Zero)
                    }) {
                        if (tick != null) drawPath(tick, tickColor, style = markStroke)
                    }
                }
            },
    ) {
        Box(Modifier.width(Gutter)) {
            if (markAction != null) {
                Box(
                    modifier = Modifier
                        .padding(start = LineInset - TouchTarget / 2, top = center - TouchTarget / 2)
                        .size(TouchTarget),
                    contentAlignment = Alignment.Center,
                ) { markAction() }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = TopPadding, bottom = 10.dp),
            content = content,
        )
        Box(Modifier.padding(top = center - TouchTarget / 2, end = 8.dp)) { trailing() }
    }
}
