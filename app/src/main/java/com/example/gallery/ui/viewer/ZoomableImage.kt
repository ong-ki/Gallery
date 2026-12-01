package com.example.gallery.ui.viewer

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import coil.size.Precision
import com.example.gallery.data.media.MediaItem
import com.example.gallery.ui.components.thumbKey
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val MIN_SCALE = 1f
private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f

/** Longest side of the decoded bitmap: ~2× a phone screen, enough for 5× zoom without huge allocations. */
private const val MAX_DECODE_SIDE = 2560

private fun Float.finiteOr(fallback: Float) = if (isNaN() || isInfinite()) fallback else this
private fun Offset.isFinite() = x.isFinite() && y.isFinite()

/**
 * Pinch-to-zoom / pan / double-tap image. Scale is kept in [MIN_SCALE]..[MAX_SCALE] and the
 * offset is clamped so the picture never leaves the screen. While at 1× single-finger drags are
 * left unconsumed so the surrounding pager can swipe between items.
 * Transforms are applied in graphicsLayer (draw phase only, no per-frame recomposition).
 */
@Composable
fun ZoomableImage(
    item: MediaItem,
    isCurrent: Boolean,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnZoom by rememberUpdatedState(onZoomChanged)

    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    var container by remember { mutableStateOf(IntSize.Zero) }
    // Intrinsic size of the loaded picture (null until loaded).
    var intrinsic by remember(item.id) { mutableStateOf<Size?>(null) }
    var anim by remember { mutableStateOf<Job?>(null) }

    /** Size of the picture on screen at 1× (ContentScale.Fit). */
    fun fitted(): Size {
        val cw = container.width.toFloat(); val ch = container.height.toFloat()
        val src = intrinsic
        if (cw <= 0f || ch <= 0f || src == null || src.width <= 0f || src.height <= 0f ||
            !src.width.isFinite() || !src.height.isFinite()
        ) return Size(cw, ch)
        val s = min(cw / src.width, ch / src.height)
        return Size(src.width * s, src.height * s)
    }

    fun clamp(o: Offset, s: Float): Offset {
        if (!o.isFinite()) return Offset.Zero
        val f = fitted()
        // max(0, …) keeps the range valid whatever the scale; empty-range coerceIn crashed before.
        val maxX = max(0f, (f.width * s - container.width) / 2f)
        val maxY = max(0f, (f.height * s - container.height) / 2f)
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    fun setZoom(s: Float, o: Offset) {
        val ns = s.finiteOr(1f).coerceIn(MIN_SCALE, MAX_SCALE)
        scale = ns
        offset = clamp(o, ns)
        currentOnZoom(ns > 1.01f)
    }

    fun animateZoom(targetScale: Float, targetOffset: Offset) {
        anim?.cancel()
        val fromS = scale; val fromO = offset
        val toO = clamp(targetOffset, targetScale)
        currentOnZoom(targetScale > 1.01f)
        anim = scope.launch {
            AnimationState(0f).animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 400f)) {
                val t = value
                scale = (fromS + (targetScale - fromS) * t).coerceIn(MIN_SCALE, MAX_SCALE)
                offset = clamp(fromO + (toO - fromO) * t, scale)
            }
        }
    }

    // Reset when the page is swiped away.
    LaunchedEffect(isCurrent) {
        if (!isCurrent && (scale != 1f || offset != Offset.Zero)) {
            anim?.cancel()
            scale = 1f
            offset = Offset.Zero
            onZoomChanged(false)
        }
    }

    val request = remember(item.id, item.dateTaken) {
        ImageRequest.Builder(context)
            .data(item.uri)
            // Downsampled decode: never full-res, so no OOM / "trying to draw too large bitmap".
            .size(MAX_DECODE_SIDE, MAX_DECODE_SIDE)
            .precision(Precision.INEXACT)
            .placeholderMemoryCacheKey(thumbKey(item))
            .build()
    }

    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { new ->
                // Rotation / resize: keep the zoom but re-clamp into the new bounds.
                container = new
                offset = clamp(offset, scale)
            }
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onDoubleTap = { tap ->
                        if (scale > 1.05f) {
                            animateZoom(1f, Offset.Zero)
                        } else {
                            val center = Offset(container.width / 2f, container.height / 2f)
                            animateZoom(DOUBLE_TAP_SCALE, (center - tap) * (DOUBLE_TAP_SCALE - 1f))
                        }
                    },
                )
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointers = event.changes.count { it.pressed }
                        if (pointers > 1 || scale > 1.01f) {
                            anim?.cancel()
                            val zoom = event.calculateZoom().finiteOr(1f).let { if (it <= 0f) 1f else it }
                            val pan = event.calculatePan().let { if (it.isFinite()) it else Offset.Zero }
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val newScale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                            val realZoom = newScale / scale
                            val center = Offset(container.width / 2f, container.height / 2f)
                            // Keep the pinch centroid stationary while zooming.
                            val newOffset = if (centroid != Offset.Unspecified && centroid.isFinite()) {
                                offset + (centroid - center - offset) * (1 - realZoom) + pan
                            } else {
                                offset + pan
                            }
                            setZoom(newScale, newOffset)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
    ) {
        AsyncImage(
            model = request,
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            onState = { st ->
                if (st is AsyncImagePainter.State.Success) {
                    val d = st.result.drawable
                    intrinsic = Size(d.intrinsicWidth.toFloat(), d.intrinsicHeight.toFloat())
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
