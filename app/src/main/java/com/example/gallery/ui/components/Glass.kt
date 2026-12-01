package com.example.gallery.ui.components

import com.example.gallery.ui.theme.LocalAppColors
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.roundToInt

/**
 * The image a [GlassSurface] blurs behind itself. Attach [backdropSource] to the image that
 * renders [model] so glass panels on top of it can re-draw the matching region blurred.
 */
/** Soft shadow keeping white text legible on bright photos (text drawn directly on photos). */
val GlassTextShadow = com.example.gallery.ui.theme.MediaTextShadow

@Stable
class Backdrop(val model: Any?) {
    var coordinates: LayoutCoordinates? by mutableStateOf(null)
}

@Composable
fun rememberBackdrop(model: Any?): Backdrop = remember(model) { Backdrop(model) }

fun Modifier.backdropSource(backdrop: Backdrop): Modifier =
    this.onGloballyPositioned { backdrop.coordinates = it }

/** Frosted-glass panel: translucent white over a blurred copy of the backdrop (Android 12+). */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    shape: Shape = RoundedCornerShape(16.dp),
    blurRadius: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val canBlur = Build.VERSION.SDK_INT >= 31 && backdrop?.model != null
    val c = LocalAppColors.current
    Box(modifier.onGloballyPositioned { coords = it }.clip(shape)) {
        if (canBlur) {
            val parent = backdrop!!.coordinates
            val me = coords
            if (parent != null && me != null && parent.isAttached && me.isAttached) {
                val off = parent.localPositionOf(me, Offset.Zero)
                val density = LocalDensity.current
                val w = with(density) { parent.size.width.toDp() }
                val h = with(density) { parent.size.height.toDp() }
                AsyncImage(
                    model = backdrop.model,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .wrapContentSize(Alignment.TopStart, unbounded = true)
                        .offset { IntOffset(-off.x.roundToInt(), -off.y.roundToInt()) }
                        .requiredSize(w, h)
                        .blur(blurRadius),
                )
            }
        }
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(c.glassShade),
                )
                .background(if (canBlur) c.glassFill else c.glassFillNoBlur)
                .border(
                    1.dp,
                    Brush.verticalGradient(c.glassRim),
                    shape,
                ),
        )
        content()
    }
}
