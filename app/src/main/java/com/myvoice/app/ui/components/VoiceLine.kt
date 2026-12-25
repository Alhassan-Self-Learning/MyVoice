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
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.myvoice.app.ui.theme.appearance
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

/** Which part of an outline a row draws. The rows of one dump share a single outline. */
enum class RowOutline(internal val opens: Boolean, internal val closes: Boolean) {
    NONE(false, false),
    WHOLE(true, true),
    TOP(true, false),
    MIDDLE(false, false),
    BOTTOM(false, true),
}

private const val TICK = "M-5.5 0.5L-1.5 4.8L6 -4.5"

/** Distance from the start edge of the screen to the line. [CaptureBar] picks the line up here. */
internal val LineInset = 34.dp
internal val LineWidth = 3.dp
private val Gutter = 64.dp
private val TouchTarget = 48.dp
private val HalfMark = 18.dp
private val TopPadding = 12.dp
private val BottomPadding = 10.dp

/** From the start edge of the screen to an outline, just clear of the widest mark. */
private val OutlineInset = 57.dp

/** From an outline to the end edge of the screen, and half the space between two outlines. */
private val OutlineEnd = 8.dp
private val OutlineGap = 5.dp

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

/** The space inside the outline in this row, rounded where it opens or closes. */
private fun CacheDrawScope.fillPath(outline: RowOutline, left: Float, right: Float, gap: Float, radius: Float) = Path().apply {
    val top = CornerRadius(if (outline.opens) radius else 0f)
    val bottom = CornerRadius(if (outline.closes) radius else 0f)
    addRoundRect(
        RoundRect(
            Rect(left, if (outline.opens) gap else 0f, right, size.height - if (outline.closes) gap else 0f),
            topLeft = top, topRight = top, bottomRight = bottom, bottomLeft = bottom,
        ),
    )
}

/** The part of the outline in this row: both sides, and rounded ends where it opens or closes. */
private fun CacheDrawScope.outlinePath(outline: RowOutline, left: Float, right: Float, gap: Float, radius: Float) =
    Path().apply {
        if (outline == RowOutline.NONE) return@apply
        val top = if (outline.opens) gap else 0f
        val bottom = size.height - if (outline.closes) gap else 0f
        if (outline.opens) {
            moveTo(left, top + radius)
            quadraticTo(left, top, left + radius, top)
            lineTo(right - radius, top)
            quadraticTo(right, top, right, top + radius)
        } else {
            moveTo(right, top)
        }
        if (outline.closes) {
            lineTo(right, bottom - radius)
            quadraticTo(right, bottom, right - radius, bottom)
            lineTo(left + radius, bottom)
            quadraticTo(left, bottom, left, bottom - radius)
        } else {
            lineTo(right, bottom)
            moveTo(left, bottom)
        }
        lineTo(left, if (outline.opens) top + radius else top)
    }

/**
 * A row hanging on the voice line, which runs down the start edge and bends into [mark].
 * Rows placed directly under each other form one unbroken line.
 *
 * @param startsLine true for the first row, so that nothing is drawn above its mark.
 * @param firstLine the style of the first line of [content], which the mark sits level with.
 * @param outline the part of a thin outline around [content], unless the owner has turned outlines off.
 * @param fill colours the space inside the outline, which it does also when outlines are off.
 * @param markAction fills the 48 dp touch target over the mark, for marks that can be tapped.
 */
@Composable
fun LineRow(
    mark: LineMark,
    modifier: Modifier = Modifier,
    startsLine: Boolean = false,
    firstLine: TextStyle = MaterialTheme.typography.titleMedium,
    outline: RowOutline = RowOutline.NONE,
    fill: Color = Color.Unspecified,
    markAction: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val lineColor = MaterialTheme.colorScheme.onSurface
    val markColor = mark.color()
    val tickColor = MaterialTheme.colorScheme.surface
    val firstLineHeight = with(LocalDensity.current) { firstLine.lineHeight.toDp() }
    val outlines = MaterialTheme.appearance.outlines
    val outlined = if (outlines || fill.isSpecified) outline else RowOutline.NONE
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val corner = MaterialTheme.shapes.medium.topStart
    val top = if (outlined.opens) TopPadding + OutlineGap else TopPadding
    val bottom = if (outlined.closes) BottomPadding + OutlineGap else BottomPadding
    val inside = if (outlined == RowOutline.NONE) 0.dp else 5.dp
    val center = (top + firstLineHeight / 2).coerceAtLeast(TouchTarget / 2)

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
                val left = if (rtl) OutlineEnd.toPx() else OutlineInset.toPx()
                val right = size.width - if (rtl) OutlineInset.toPx() else OutlineEnd.toPx()
                val radius = corner.toPx(size, this)
                val frame = if (outlines) outlinePath(outlined, left, right, OutlineGap.toPx(), radius) else null
                val filled = if (fill.isSpecified) fillPath(outlined, left, right, OutlineGap.toPx(), radius) else null
                onDrawBehind {
                    if (filled != null) drawPath(filled, fill)
                    if (frame != null) drawPath(frame, outlineColor, style = Stroke(OutlineWidth.toPx()))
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
        Box(Modifier.width(Gutter + inside)) {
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
                .padding(top = top, bottom = bottom),
            content = content,
        )
        Box(Modifier.padding(top = center - TouchTarget / 2, end = 8.dp + inside)) { trailing() }
    }
}
