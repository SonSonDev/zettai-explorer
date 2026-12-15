package com.sonson.zettaiexplorer.ui.viewer.comic

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import com.sonson.zettaiexplorer.domain.ComicTurn
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/** How dark the page underneath is while the one above it still covers it. */
internal const val MaxShade = 0.2f

/** How much the fold may lean, as the sine of its angle: a finger at the top or bottom edge pulls a corner. */
private const val MaxLean = 0.6f

/**
 * The page curl, in AGSL. The page is a sheet whose far part is rolled over a cylinder of radius `r` along a fold line (normal
 * `n`, at distance `c` from the anchored edge `origin`): the flat part in front of the fold, then the roll, then the back of
 * the sheet lying flat over the front, going back the way it came. For each pixel the source point of the sheet is found
 * (the back of the sheet over the roll, else its back lying flat, else its front), so nothing is drawn twice. The back shows
 * what is behind the sheet, mirrored (`backMirror` is the mirror line): the next page in two pages, the page itself, pale,
 * in one. Past the roll the pixel is clear but shaded, which is the shadow of the roll on the page underneath.
 */
private const val CurlAgsl = """
uniform shader content;
uniform float4 rect;
uniform float2 origin;
uniform float2 n;
uniform float c;
uniform float r;
uniform float T;
uniform float backMirror;
uniform float tint;
uniform float fade;
uniform float dim;

const float PI = 3.14159265;

half4 front(float t, float v, float shade) {
    float2 m = float2(-n.y, n.x);
    float2 s = origin + n * t + m * v;
    if (s.x < rect.x || s.x >= rect.z || s.y < rect.y || s.y >= rect.w) return half4(0.0);
    half4 col = content.eval(s);
    float k = shade * (1.0 - dim);
    return half4(col.rgb * k, col.a);
}

half4 back(float t, float v, float shade) {
    float2 m = float2(-n.y, n.x);
    float2 s = origin + n * t + m * v;
    if (s.x < rect.x || s.x >= rect.z || s.y < rect.y || s.y >= rect.w) return half4(0.0);
    half4 col = content.eval(float2(backMirror - s.x, s.y));
    half3 paper = half3(0.93, 0.91, 0.86) * col.a;
    return half4(mix(col.rgb, paper, tint) * shade, col.a);
}

half4 main(float2 q) {
    float2 m = float2(-n.y, n.x);
    float2 d = q - origin;
    float u = dot(d, n);
    float v = dot(d, m);
    if (u <= c) {
        float t = c + PI * r + (c - u);
        if (t <= T) {
            half4 b = back(t, v, 0.94);
            if (b.a > 0.0) return b;
        }
        return front(u, v, 1.0);
    }
    if (u < c + r) {
        float s = clamp((u - c) / r, 0.0, 1.0);
        float a = asin(s);
        float tb = c + r * (PI - a);
        if (tb <= T) {
            half4 b = back(tb, v, 0.94 - 0.28 * s);
            if (b.a > 0.0) return b;
        }
        return front(c + r * a, v, 1.0 - 0.35 * s * s);
    }
    float e = (r > 0.0) ? (u - (c + r)) / (1.6 * r) : 1.0;
    // The shadow falls on the page underneath, which lies where the sheet did (and, in two pages, where it lands).
    float2 mirrored = float2(backMirror - q.x, q.y);
    bool onPage = (q.x >= rect.x && q.x < rect.z && q.y >= rect.y && q.y < rect.w) ||
                  (mirrored.x >= rect.x && mirrored.x < rect.z && mirrored.y >= rect.y && mirrored.y < rect.w);
    if (e < 1.0 && onPage) {
        float a = 0.34 * (1.0 - e) * (1.0 - e) * fade;
        return half4(0.0, 0.0, 0.0, a);
    }
    return half4(0.0);
}
"""

/** Where the reader's finger is on the page, from 0 (top) to 1 (bottom): the corner a curl is pulled by. Never consumes. */
fun Modifier.trackGrab(grab: MutableFloatState): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.firstOrNull { it.pressed }?.let { grab.floatValue = (it.position.y / size.height).coerceIn(0f, 1f) }
        }
    }
}

/** The pager slides its pages: give that back so that they stay in place, the lower number on top. */
internal fun Modifier.stayInPlace(pager: PagerState, page: Int, reverse: Boolean): Modifier =
    this
        .zIndex(-page.toFloat())
        .graphicsLayer { translationX = (if (reverse) 1f else -1f) * pager.getOffsetDistanceInPages(page) * size.width }

/**
 * The animation of a page of a pager, drawn from how far the pager is from it (read while drawing, so no recomposition).
 * [ComicTurn.Slide] is the pager's own. For the others the pages stay in place and the lower one lies on top and is the one
 * that goes: it disappears half way ([ComicTurn.None]), fades, or curls away from the corner the finger holds, the page
 * underneath darkening while it is covered.
 */
@Composable
fun Modifier.pageTurn(
    turn: ComicTurn,
    pager: PagerState,
    page: Int,
    reverse: Boolean,
    grab: MutableFloatState,
    aspect: () -> Float?,
): Modifier {
    if (turn == ComicTurn.Slide) return this
    val stay = stayInPlace(pager, page, reverse)
    return when (turn) {
        ComicTurn.Curl -> stay.pageCurl(
            progress = { -pager.getOffsetDistanceInPages(page).coerceAtMost(0f) },
            dim = { pager.getOffsetDistanceInPages(page).coerceIn(0f, 1f) * MaxShade },
            grab = { grab.floatValue },
            pageRect = { box -> fitted(aspect(), box, 0.5f) },
            rightToLeft = reverse,
            lands = false,
        )
        else -> stay.graphicsLayer {
            val offset = pager.getOffsetDistanceInPages(page)
            if (offset <= 0f) {
                alpha = if (turn == ComicTurn.None) (if (offset > -0.5f) 1f else 0f) else (1f + offset).coerceIn(0f, 1f)
            }
        }
    }
}

/**
 * Curls the page that lies in this layer between [pageStart] and [pageEnd] (fractions of the width) as [progress], from 0 (flat)
 * to 1 (turned), goes. [lands] is for two pages: the page ends flat on the other side of the spine, showing the page that lies
 * in the rest of the layer; alone, it rolls off the edge. The fold leans with [grab], where the finger is, and the roll is
 * on the side away from the spine. [dim] darkens the page, for the one that waits underneath.
 */
@Composable
fun Modifier.pageCurl(
    progress: () -> Float,
    dim: () -> Float,
    grab: () -> Float,
    pageRect: (Rect) -> Rect,
    rightToLeft: Boolean,
    lands: Boolean,
): Modifier {
    val shader = remember { RuntimeShader(CurlAgsl) }
    return graphicsLayer {
        val p = progress().coerceIn(0f, 1f)
        val w = size.width
        val h = size.height
        val page = pageRect(Rect(0f, 0f, w, h))
        val x0 = page.left
        val x1 = page.right
        val pageWidth = x1 - x0
        val pageHeight = page.height
        val direction = if (rightToLeft) -1f else 1f
        // The fold leans where the finger pulls, and goes straight again as the page lands.
        val lean = MaxLean * (2f * grab() - 1f) * (if (lands) 1f - smooth(0.5f, 1f, p) else 1f)
        val cos = sqrt(1f - lean * lean)
        val length = pageWidth * cos + pageHeight * abs(lean)
        val radius = min(0.12f * pageWidth, 56f * density)
        val shown = if (lands) radius * (1f - smooth(0.75f, 1f, p)) else radius
        val fold = if (lands) length * (1f - p) else length - p * (length + radius)
        shader.setFloatUniform("rect", x0, page.top, x1, page.bottom)
        shader.setFloatUniform("origin", if (direction > 0f) x0 else x1, if (lean >= 0f) page.top else page.bottom)
        shader.setFloatUniform("n", direction * cos, lean)
        shader.setFloatUniform("c", fold)
        shader.setFloatUniform("r", shown)
        shader.setFloatUniform("T", length)
        // Alone the sheet shows itself, mirrored on its own middle; in two pages the other side of the spine.
        shader.setFloatUniform("backMirror", if (lands) w else x0 + x1)
        shader.setFloatUniform("tint", if (lands) 0.06f else 0.55f)
        shader.setFloatUniform("fade", if (lands) 1f else 1f - smooth(0.85f, 1f, p))
        shader.setFloatUniform("dim", dim())
        renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
}

/** Where a picture of [aspect] (width over height) lies in [box] at its biggest, at [alignX] (0 start, 1 end) horizontally. */
internal fun fitted(aspect: Float?, box: Rect, alignX: Float): Rect {
    if (aspect == null || aspect <= 0f) return box
    val width = min(box.width, box.height * aspect)
    val height = width / aspect
    val left = box.left + (box.width - width) * alignX
    val top = box.top + (box.height - height) / 2f
    return Rect(left, top, left + width, top + height)
}

private fun smooth(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
