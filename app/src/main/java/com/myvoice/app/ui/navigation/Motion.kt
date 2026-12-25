package com.myvoice.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Alignment
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent

/**
 * How everything in the app opens and closes. The old screen is gone almost at once and the new one settles into
 * place, so the two are never read on top of each other. Only position and transparency change, which the graphics
 * chip does without laying anything out again.
 */
object Motion {
    /** The longest any of it takes. */
    const val DURATION = 220
    private const val LEAVE = 50

    /** Starts fast and lands softly, so that the screen answers at the touch. */
    private fun <T> settle(): FiniteAnimationSpec<T> = tween(DURATION, easing = LinearOutSlowInEasing)

    // Done well before the movement, which would otherwise go unseen.
    private val appear = fadeIn(tween(2 * LEAVE, LEAVE / 2, LinearEasing))
    private val leave = fadeOut(tween(LEAVE, easing = LinearEasing))

    /** Between things that are next to each other, such as tabs. */
    fun switch(): ContentTransform = appear togetherWith leave

    fun open(scope: AnimatedContentTransitionScope<*>): ContentTransform = scope.slide(SlideDirection.Start)

    fun close(scope: AnimatedContentTransitionScope<*>): ContentTransform = scope.slide(SlideDirection.End)

    /** While the owner drags from an edge, the screen follows the finger and stays readable for the first half. */
    fun closeByDragging(scope: AnimatedContentTransitionScope<*>, edge: Int): ContentTransform = with(scope) {
        val direction = if (edge == NavigationEvent.EDGE_RIGHT) SlideDirection.Left else SlideDirection.Right
        val half = DURATION / 2
        fadeIn(tween(half, half, LinearEasing)) togetherWith
            slideOutOfContainer(direction, tween(DURATION, easing = LinearEasing)) { it / 4 } +
            fadeOut(tween(half, easing = LinearEasing))
    }

    /** For the capture screen, which comes up from the bar at the bottom and goes back there. */
    val fromBelow: Map<String, Any> =
        NavDisplay.transitionSpec { slide(SlideDirection.Up) } + NavDisplay.popTransitionSpec { slide(SlideDirection.Down) }

    /** For more about a row, right below it. Without fading, because the voice line runs through it. */
    val unfold: EnterTransition = expandVertically(settle(), Alignment.Top)
    val fold: ExitTransition = shrinkVertically(settle(), Alignment.Top)

    /** Moves only a short way: long distances at this speed look like a jump. */
    private fun AnimatedContentTransitionScope<*>.slide(direction: SlideDirection): ContentTransform =
        slideIntoContainer(direction, settle()) { it / 10 } + appear togetherWith leave
}
