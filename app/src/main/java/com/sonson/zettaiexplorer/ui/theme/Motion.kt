package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

/**
 * How fast the app moves (docs/DESIGN.md: 150 to 250 ms, ease-out). The app's own transitions between screens use these; the
 * phone's "animation scale" setting still applies on top (at 0 nothing animates).
 */
object Motion {
    /** Opening or closing a screen. */
    const val ScreenMillis = 150

    /** The side drawer opening, closing and settling after a release. */
    const val DrawerMillis = 150

    /** An image zooming in or out on a double tap: a little longer than a screen, the change of size is larger. */
    const val ZoomMillis = 200

    /** The outgoing screen fades faster than the incoming one appears, so the two never sit half-visible together. */
    const val ScreenExitMillis = 90

    /** The slide covers an eighth of the width: it shows the direction without making the eye follow a long travel. */
    private const val SlideFraction = 8

    private val easing = FastOutSlowInEasing

    /** Going deeper: the new screen slides in a little from the right while fading in. */
    fun <T> forward(scope: AnimatedContentTransitionScope<T>): ContentTransform = with(scope) {
        (slideInHorizontally(tween(ScreenMillis, easing = easing)) { it / SlideFraction } + fadeIn(tween(ScreenMillis, easing = easing))) togetherWith
            fadeOut(tween(ScreenExitMillis, easing = easing))
    }

    /** Going back: the screen that closes slides out a little to the right while fading out. */
    fun <T> backward(scope: AnimatedContentTransitionScope<T>): ContentTransform = with(scope) {
        fadeIn(tween(ScreenMillis, easing = easing)) togetherWith
            (slideOutHorizontally(tween(ScreenMillis, easing = easing)) { it / SlideFraction } + fadeOut(tween(ScreenExitMillis, easing = easing)))
    }
}
