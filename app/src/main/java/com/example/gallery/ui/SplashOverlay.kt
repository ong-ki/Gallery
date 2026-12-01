package com.example.gallery.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gallery.R
import com.example.gallery.ui.theme.Poppins
import com.example.gallery.ui.theme.LocalAppColors
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Icon size at scale 1. Starts at 0.8 (≈89dp) = the system splash icon, so the handoff is seamless. */
private val ICON = 111.dp
private const val MIN_VISIBLE_MS = 900L

/**
 * Animated cold-start splash drawn over the app: icon springs 0.8→1, glow and text fade in,
 * then the whole layer fades/slides away as soon as [isReady] (and ≥ [MIN_VISIBLE_MS]).
 */
@Composable
fun SplashOverlay(isReady: () -> Boolean, onFirstFrame: () -> Unit, onFinished: () -> Unit) {
    val c = LocalAppColors.current
    val bg = c.splashBg
    val title = c.splashTitle
    val sub = c.splashSubtitle
    val glowColor = c.splashGlow

    val ready by rememberUpdatedState(isReady)
    val scale = remember { Animatable(0.8f) }
    val text = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        onFirstFrame()
        val start = System.currentTimeMillis()
        coroutineScope {
            launch { scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
            launch { glow.animateTo(1f, tween(600, delayMillis = 100)) }
            launch { text.animateTo(1f, tween(450, delayMillis = 250)) }
        }
        // Wait for data (no artificial delay beyond the minimum on-screen time).
        while (!ready() || System.currentTimeMillis() - start < MIN_VISIBLE_MS) delay(16)
        exit.animateTo(1f, tween(300))
        onFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = 1f - exit.value
                translationY = -40.dp.toPx() * exit.value
            }
            .background(bg),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_app_mark),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.Center)
                .size(ICON)
                .drawBehind {
                    val r = size.minDimension * 1.25f
                    drawCircle(
                        Brush.radialGradient(
                            listOf(glowColor.copy(alpha = 0.45f * glow.value), Color.Transparent),
                            center = Offset(size.width / 2, size.height / 2),
                            radius = r,
                        ),
                        radius = r,
                    )
                }
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        )
        Column(
            Modifier
                .align(Alignment.Center)
                .offset(y = ICON / 2 + 52.dp)
                .graphicsLayer {
                    alpha = text.value
                    translationY = 12.dp.toPx() * (1f - text.value)
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Gallery", fontFamily = Poppins, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = title)
            Spacer(Modifier.height(2.dp))
            Text("Focus on the good", fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = sub)
        }
    }
}
