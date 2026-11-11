package com.sonson.zettaiexplorer.domain

/** The speeds the viewer offers, slowest first; 1 is normal. */
val PlaybackSpeeds: List<Float> = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/** The speed while a finger is held on the picture. */
const val HoldSpeed = 2f

/** How long the controls stay on screen while a video plays and nothing is touched. */
const val ControlsHideMillis = 3_000L

/** How the picture fills the screen: the whole picture with bars ([Fit]) or the screen filled with the picture cut ([Fill]). */
enum class VideoFit { Fit, Fill }

/**
 * A level (brightness or volume, 0 to 1) after a vertical drag: [startLevel] when the finger went down, [dragUpFraction] the drag upward
 * as a share of the screen height (negative for downward). A full-height drag would cross [Reach] of the whole range, so a thumb's
 * stroke along the screen is enough to go from nothing to full.
 */
fun levelAfterDrag(startLevel: Float, dragUpFraction: Float): Float = (startLevel + dragUpFraction / Reach).coerceIn(0f, 1f)

private const val Reach = 0.7f

/**
 * What a two-finger pinch asks for: [Fill] when the fingers spread by 15 % or more, [Fit] when they close by the same share, null when
 * the change is too small to be on purpose. [ratio] is the distance between the fingers at the end over the distance at the start.
 */
fun fitAfterPinch(ratio: Float): VideoFit? = when {
    ratio >= 1.15f -> VideoFit.Fill
    ratio <= 1f / 1.15f -> VideoFit.Fit
    else -> null
}

/** "1×", "0.5×", "1.25×": the speed without trailing zeros. */
fun speedLabel(speed: Float): String = (if (speed % 1f == 0f) speed.toInt().toString() else speed.toString().trimEnd('0')) + "×"

/** A level as a whole percentage, for the indicator ("60 %"). */
fun levelPercent(level: Float): Int = Math.round(level.coerceIn(0f, 1f) * 100)
