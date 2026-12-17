package com.sonson.zettaiexplorer.ui.viewer.comic

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.zIndex
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.isSpread
import com.sonson.zettaiexplorer.domain.comicScreens
import com.sonson.zettaiexplorer.domain.loneOnRight
import com.sonson.zettaiexplorer.domain.partnerlessPages
import com.sonson.zettaiexplorer.ui.viewer.image.ZoomableBox

/**
 * One screen of the double layout when the page curls: the half that leaves (the right one, the left one in right to left) is
 * pulled over the spine and lands as the other half of the next screen. A screen is two halves; the half that stays is below,
 * and above it lies one layer holding the leaving half and, on the other side, the half the next screen will have there, which
 * the curl shows as the back of the page (see [pageCurl]). The screen with the lower number is on top (see [stayInPlace]), so
 * it draws the next screen's staying half itself, over its own, while the next screen waits underneath with its leaving half.
 */
@Composable
fun CurlSpread(
    viewModel: ComicViewModel,
    screens: List<List<Int>>,
    screen: Int,
    pager: PagerState,
    rightToLeft: Boolean,
    grab: MutableFloatState,
    onTap: () -> Unit,
) {
    val pages = screens[screen]
    val next = screens.getOrNull(screen + 1)
    // All known before the double layout is shown.
    val look = rememberDoubleLook(viewModel, rightToLeft)
    fun offset() = pager.getOffsetDistanceInPages(screen)
    Box(Modifier.fillMaxSize().stayInPlace(pager, screen, rightToLeft)) {
        ZoomableBox(onTap = onTap, doubleTapMillis = ComicDoubleTapMillis) { zoomed ->
            Box(zoomed.fillMaxSize()) {
                Row(Modifier.fillMaxSize()) {
                    // The staying half: shown while this screen is the one in view or leaving, not while it waits.
                    val staying = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer { alpha = offset().let { if (it <= 0f && it > -1f) 1f else 0f } }
                    if (rightToLeft) {
                        Spacer(Modifier.weight(1f))
                        Half(viewModel, pages, rightSide = true, rightToLeft, look, staying)
                    } else {
                        Half(viewModel, pages, rightSide = false, rightToLeft, look, staying)
                        Spacer(Modifier.weight(1f))
                    }
                }
                Row(
                    Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                        .pageCurl(
                            progress = { -offset().coerceAtMost(0f) },
                            dim = { offset().coerceIn(0f, 1f) * MaxShade },
                            grab = { grab.floatValue },
                            pageRect = { box -> leavingRect(look, pages, rightToLeft, box) },
                            rightToLeft = rightToLeft,
                            lands = true,
                        ),
                ) {
                    val half = Modifier.weight(1f).fillMaxHeight()
                    if (rightToLeft) {
                        Half(viewModel, pages, rightSide = false, rightToLeft, look, half)
                        if (next != null) Half(viewModel, next, rightSide = true, rightToLeft, look, half) else Spacer(half)
                    } else {
                        if (next != null) Half(viewModel, next, rightSide = false, rightToLeft, look, half) else Spacer(half)
                        Half(viewModel, pages, rightSide = true, rightToLeft, look, half)
                    }
                }
            }
        }
    }
}

/** What the double layout needs to draw a page alone: the shapes, the side it lies on and the colour of its plain neighbour. */
internal class DoubleLook(val aspects: Map<Int, Float>, val loneOnRight: (page: Int) -> Boolean, val filler: Color)

@Composable
internal fun rememberDoubleLook(viewModel: ComicViewModel, rightToLeft: Boolean): DoubleLook {
    val aspects by viewModel.aspects.collectAsStateWithLifecycle()
    val overrides by viewModel.overrides.collectAsStateWithLifecycle()
    val default by viewModel.fillDefault.collectAsStateWithLifecycle()
    val firstAlone by viewModel.firstAlone.collectAsStateWithLifecycle()
    val lone by viewModel.lone.collectAsStateWithLifecycle()
    val partnerless = remember(aspects, firstAlone, lone) {
        partnerlessPages(comicScreens(aspects.size, aspects, firstAlone, lone), aspects, firstAlone, lone)
    }
    return DoubleLook(aspects, { loneOnRight(overrides.sideOf(it), rightToLeft, it in partnerless) }, Color((overrides.fill ?: default).argb))
}

/**
 * The left or right half of a screen: its page of a pair, half of the picture of a double page that fills the screen, or, for
 * a page alone, that page on its side and, beside it, a plain page the size of the first (nothing beside the cover).
 */
@Composable
internal fun Half(
    viewModel: ComicViewModel,
    pages: List<Int>,
    rightSide: Boolean,
    rightToLeft: Boolean,
    look: DoubleLook,
    modifier: Modifier,
) {
    if (isLonePage(pages, look.aspects)) {
        val page = pages.first()
        when {
            rightSide == look.loneOnRight(page) ->
                PageImage(viewModel, page, if (rightSide) Alignment.CenterStart else Alignment.CenterEnd, modifier)
            page == 0 -> Box(modifier)
            else -> Box(modifier, contentAlignment = if (rightSide) Alignment.CenterStart else Alignment.CenterEnd) {
                Box(Modifier.aspectRatio(look.aspects[page] ?: 0.7f).background(look.filler))
            }
        }
    } else if (pages.size == 2) {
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

/**
 * Where the page that leaves lies in the layer: its picture, at its biggest in its half and against the spine; for a page that
 * fills the screen alone, the half of its picture on the leaving side.
 */
private fun leavingRect(look: DoubleLook, pages: List<Int>, rightToLeft: Boolean, box: Rect): Rect {
    val aspects = look.aspects
    val middle = box.center.x
    if (pages.size == 2 || isLonePage(pages, aspects)) {
        val half = if (rightToLeft) Rect(box.left, box.top, middle, box.bottom) else Rect(middle, box.top, box.right, box.bottom)
        return fitted(aspects[pages.last()], half, if (rightToLeft) 1f else 0f)
    }
    val whole = fitted(aspects[pages.first()], box, 0.5f)
    return if (rightToLeft) {
        Rect(whole.left, whole.top, whole.right.coerceAtMost(middle).coerceAtLeast(whole.left + 1f), whole.bottom)
    } else {
        Rect(whole.left.coerceAtLeast(middle).coerceAtMost(whole.right - 1f), whole.top, whole.right, whole.bottom)
    }
}

/** A page alone on its screen that is not a double page: the cover, or a page the reader set apart. */
internal fun isLonePage(pages: List<Int>, aspects: Map<Int, Float>): Boolean = pages.size == 1 && !isSpread(aspects[pages.first()])
