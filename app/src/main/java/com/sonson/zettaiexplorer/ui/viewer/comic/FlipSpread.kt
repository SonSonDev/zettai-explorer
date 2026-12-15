package com.sonson.zettaiexplorer.ui.viewer.comic

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.zIndex
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.viewer.image.ZoomableBox

private const val CameraDistance = 14f
private const val HalfTurnDegrees = 180f
private const val MaxShade = 0.35f

/**
 * One screen of the double layout when the page turns on the spine, in the middle of the book (see [pageTurn] for the other
 * layouts). A screen is two halves, and a turn is the half that leaves (the right one, the left one in right to left) swinging
 * over the spine and landing as the other half of the next screen. Going forward from screen L to H = L + 1, with p the way done:
 *  - L's leaving half turns from flat to edge-on (p up to a half), over H's leaving half, which waits underneath and darkens;
 *  - then H's staying half lands on the other side, over L's staying half, which waits underneath.
 * Going back is the same turn played the other way. The pager moves whole screens, and they cannot be drawn in two different
 * orders, so the screen with the lower number is on top and draws, itself, the half it lands on for the screen after it.
 */
@Composable
fun FlipSpread(
    viewModel: ComicViewModel,
    screens: List<List<Int>>,
    screen: Int,
    pager: PagerState,
    rightToLeft: Boolean,
    onTap: () -> Unit,
) {
    // Mirrored for a right-to-left book: the left half is the one that leaves, and the angles change sign.
    val mirror = if (rightToLeft) -1f else 1f
    fun offset() = pager.getOffsetDistanceInPages(screen)
    Box(Modifier.fillMaxSize().stayInPlace(pager, screen, rightToLeft)) {
        ZoomableBox(onTap = onTap) { zoomed ->
            Box(zoomed.fillMaxSize()) {
                Row(Modifier.fillMaxSize()) {
                    val leaving = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .zIndex(1f)
                        .graphicsLayer {
                            val o = offset()
                            cameraDistance = CameraDistance * density
                            transformOrigin = TransformOrigin(if (rightToLeft) 1f else 0f, 0.5f)
                            if (o <= 0f) {
                                rotationY = mirror * o.coerceIn(-1f, 0f) * HalfTurnDegrees
                                alpha = if (o > -0.5f) 1f else 0f
                            } else {
                                alpha = if (o < 1f) 1f else 0f
                            }
                        }
                        // Waiting under the half that turns, it is dark, and lighter as it is uncovered.
                        .drawWithContent {
                            drawContent()
                            val o = offset()
                            if (o > 0f) drawRect(Color.Black.copy(alpha = MaxShade * o.coerceAtMost(1f)))
                        }
                    val staying = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        // Drawn by the screen before it from the moment it lands: only visible as a screen that has come or goes.
                        .graphicsLayer { alpha = offset().let { if (it <= 0f && it > -1f) 1f else 0f } }
                    if (rightToLeft) {
                        Half(viewModel, screens[screen], rightSide = false, rightToLeft, leaving)
                        Half(viewModel, screens[screen], rightSide = true, rightToLeft, staying)
                    } else {
                        Half(viewModel, screens[screen], rightSide = false, rightToLeft, staying)
                        Half(viewModel, screens[screen], rightSide = true, rightToLeft, leaving)
                    }
                }
                // The half the next screen lands with, on the staying side, over this screen's own.
                if (screen + 1 in screens.indices) {
                    Box(
                        Modifier
                            .align(if (rightToLeft) Alignment.CenterEnd else Alignment.CenterStart)
                            .fillMaxWidth(0.5f)
                            .fillMaxHeight()
                            .zIndex(2f)
                            .graphicsLayer {
                                val o = offset()
                                cameraDistance = CameraDistance * density
                                transformOrigin = TransformOrigin(if (rightToLeft) 0f else 1f, 0.5f)
                                // The mirror of the leaving half: its free edge, on the other side of the spine, must also come towards the reader.
                                rotationY = mirror * (o + 1f).coerceIn(0f, 1f) * HalfTurnDegrees
                                alpha = if (o > -1f && o < -0.5f) 1f else 0f
                            },
                    ) {
                        Half(viewModel, screens[screen + 1], rightSide = rightToLeft, rightToLeft, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

/** The pager slides its pages: give that back so that they stay in place, the lower number on top. */
private fun Modifier.stayInPlace(pager: PagerState, page: Int, reverse: Boolean): Modifier =
    this
        .zIndex(-page.toFloat())
        .graphicsLayer { translationX = (if (reverse) 1f else -1f) * pager.getOffsetDistanceInPages(page) * size.width }

/** The left or right half of a screen: its page of a pair, or half of the picture of a page that fills the screen. */
@Composable
private fun Half(viewModel: ComicViewModel, pages: List<Int>, rightSide: Boolean, rightToLeft: Boolean, modifier: Modifier) {
    if (pages.size == 2) {
        // Facing pages of a right-to-left book sit the other way round, and touch at the spine.
        val ordered = if (rightToLeft) pages.reversed() else pages
        PageImage(
            viewModel,
            ordered[if (rightSide) 1 else 0],
            if (rightSide) Alignment.CenterStart else Alignment.CenterEnd,
            modifier,
        )
    } else {
        HalfOfPage(viewModel, pages.first(), rightSide, modifier)
    }
}

@Composable
private fun HalfOfPage(viewModel: ComicViewModel, index: Int, rightSide: Boolean, modifier: Modifier) {
    val load by pageLoad(viewModel, index)
    Box(modifier.clipToBounds()) {
        (load as? PageLoad.Ready)?.let { ready ->
            Image(
                bitmap = ready.bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.pdf_page_description, index + 1),
                contentScale = ContentScale.Fit,
                // The whole picture at the width of two halves, of which this one shows its own.
                modifier = Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth * 2, constraints.maxHeight))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(if (rightSide) -constraints.maxWidth else 0, 0)
                    }
                },
            )
        }
    }
}
