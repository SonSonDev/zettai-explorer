package com.sonson.zettaiexplorer.ui.viewer.comic

import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import com.sonson.zettaiexplorer.domain.ComicTurn

/** How far the page turns before it is edge-on and gone, in degrees. */
private const val FlipDegrees = 90f

/** The darkest the page underneath is while the one above it still covers it: the turn casts a shadow. */
private const val MaxShade = 0.35f

/**
 * The animation of a page of a pager, drawn from how far the pager is from it (read while drawing, so no recomposition).
 * [ComicTurn.Slide] is the pager's own. For the others the pages stay in place, the lower one lies on top and is the one that
 * goes: it disappears at half way, fades, or turns on the spine (the left edge, the right one when [reverse]); the page
 * underneath is still, and darkens a little while it is covered.
 */
fun Modifier.pageTurn(turn: ComicTurn, pager: PagerState, page: Int, reverse: Boolean): Modifier {
    if (turn == ComicTurn.Slide) return this
    return this
        // Two pages are in view at most, so a fixed order does it: the lower the number, the higher the page.
        .zIndex(-page.toFloat())
        .graphicsLayer {
            val offset = pager.getOffsetDistanceInPages(page)
            // The pager moves its pages sideways as it scrolls: give that back so they stay in place.
            translationX = (if (reverse) 1f else -1f) * offset * size.width
            if (offset <= 0f) {
                when (turn) {
                    ComicTurn.None -> alpha = if (offset > -0.5f) 1f else 0f
                    ComicTurn.Fade -> alpha = (1f + offset).coerceIn(0f, 1f)
                    ComicTurn.Flip -> {
                        cameraDistance = 14f * density
                        transformOrigin = TransformOrigin(if (reverse) 1f else 0f, 0.5f)
                        rotationY = (if (reverse) -1f else 1f) * offset.coerceIn(-1f, 0f) * FlipDegrees
                        alpha = if (offset > -1f) 1f else 0f
                    }
                    ComicTurn.Slide -> Unit
                }
            }
        }
        .drawWithContent {
            drawContent()
            // The page being covered is shaded by the one turning above it, which uncovers it as it leaves.
            val covered = pager.getOffsetDistanceInPages(page)
            if (turn == ComicTurn.Flip && covered > 0f && covered < 1f) {
                drawRect(Color.Black.copy(alpha = MaxShade * covered))
            }
        }
}
