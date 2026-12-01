package com.example.gallery.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import com.example.gallery.ui.theme.LocalAppColors
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.outlined.Settings
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.gallery.data.repo.MediaCollection
import com.example.gallery.ui.components.CircleIconButton
import com.example.gallery.ui.components.GlassSurface
import com.example.gallery.ui.components.GlassTextShadow
import com.example.gallery.ui.components.backdropSource
import com.example.gallery.ui.components.rememberBackdrop
import com.example.gallery.ui.components.rememberThumbRequest
import com.example.gallery.ui.components.softShadow
import com.example.gallery.ui.nav.sharedContainer
import com.example.gallery.ui.theme.Purple
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun HomeScreen(
    onOpenCollection: (MediaCollection) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    bottomInset: Dp,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 26.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "FOCUS\nON THE GOOD",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 27.sp, lineHeight = 32.sp),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircleIconButton(Icons.Outlined.Settings, "Settings", onSettings, size = 50.dp)
                CircleIconButton(Icons.Outlined.Search, "Search", onSearch, size = 50.dp)
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 28.dp, bottom = bottomInset),
            contentAlignment = Alignment.Center,
        ) {
            val list = cards
            if (list == null) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            } else {
                CardStack(list, onOpenCollection)
            }
        }
    }
}

/** Visible strip of each card behind the front one: depth 1, 2, 3 (measured from the design). */
private val PEEKS = listOf(70.dp, 56.dp, 46.dp)
private val INSET = 21.dp

/** Distance a card at [depth] sits above the front card (interpolates while animating). */
private fun stackOffset(depth: Float): Dp {
    var total = 0.dp
    val whole = depth.toInt().coerceIn(0, PEEKS.size)
    for (i in 0 until whole) total += PEEKS[i]
    val frac = depth - whole
    if (frac > 0f && whole < PEEKS.size) total += PEEKS[whole] * frac
    return total
}

/** Height of the visible strip of a back card at [depth]. */
private fun stripHeight(depth: Float): Dp {
    val d = (depth - 1f).coerceIn(0f, (PEEKS.size - 1).toFloat())
    val i = d.toInt()
    val frac = d - i
    return if (i + 1 < PEEKS.size) PEEKS[i] + (PEEKS[i + 1] - PEEKS[i]) * frac else PEEKS[i]
}

private const val WAVE_INTERVAL_MS = 5_000L
private const val WAVE_STAGGER_MS = 90L
private val WAVE_LIFT = 12.dp
private const val WAVE_SCALE = 0.03f

/** False when the user turned on "Remove animations" (animator duration scale 0). */
private fun animationsEnabled(context: android.content.Context): Boolean =
    android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

@Composable
private fun CardStack(cards: List<HomeCard>, onOpen: (MediaCollection) -> Unit) {
    // order holds indexes into cards, back-most first, front-most last.
    var order by rememberSaveable { mutableStateOf(cards.indices.toList()) }
    if (order.size != cards.size) order = cards.indices.toList()
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val density = LocalDensity.current
    val threshold = with(density) { 56.dp.toPx() }

    fun sendFrontToBack() {
        order = listOf(order.last()) + order.dropLast(1)
    }

    fun bringBackToFront() {
        order = order.drop(1) + order.first()
    }

    fun bringToFront(index: Int) {
        order = order.filter { it != index } + index
    }

    // ---- Periodic wave (back card -> front card) ----
    // One Animatable per card (0 = rest, 1 = lifted). Read only in graphicsLayer: draw-phase only.
    val wave = remember(cards.size) { List(cards.size) { Animatable(0f) } }
    var waveJob by remember { mutableStateOf<Job?>(null) }
    var touching by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    fun cancelWave() {
        waveJob?.cancel()
        waveJob = null
        wave.forEach { a -> if (a.value != 0f) scope.launch { a.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) } }
    }

    // NavBackStackEntry lifecycle: STARTED only while Home is the visible screen and the app is in
    // the foreground, so this pauses in the background and behind other screens. Restarting
    // begins with a fresh 5 s delay (first wave 5 s after Home appears).
    LaunchedEffect(lifecycle, wave) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                while (true) {
                    delay(WAVE_INTERVAL_MS)
                    if (touching || !animationsEnabled(context)) continue
                    val back2front = order.toList()
                    val job = launch {
                        back2front.forEachIndexed { i, cardIndex ->
                            val a = wave.getOrNull(cardIndex) ?: return@forEachIndexed
                            launch {
                                delay(i * WAVE_STAGGER_MS)
                                a.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
                                a.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 420f))
                            }
                        }
                    }
                    waveJob = job
                    job.join()
                    if (waveJob === job) waveJob = null
                }
            } finally {
                withContext(NonCancellable) { wave.forEach { it.snapTo(0f) } }
            }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            // Observe (never consume) touches: pause/cancel the wave while the stack is touched.
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    touching = true
                    cancelWave()
                    do {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                    } while (e.changes.any { it.pressed })
                    touching = false
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        val d = drag.value
                        when {
                            d > threshold -> sendFrontToBack()
                            d < -threshold -> bringBackToFront()
                        }
                        scope.launch {
                            drag.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
                        }
                    },
                    onDragCancel = { scope.launch { drag.animateTo(0f, spring()) } },
                ) { change, amount ->
                    change.consume()
                    scope.launch { drag.snapTo(drag.value + amount * 0.85f) }
                }
            },
    ) {
        val maxDepth = (cards.size - 1).coerceAtLeast(0)
        val totalPeek = stackOffset(maxDepth.toFloat())
        val cardHeight = maxHeight - totalPeek
        cards.forEachIndexed { index, card ->
            val target = (order.size - 1 - order.indexOf(index)).coerceAtLeast(0)
            val depth by animateFloatAsState(
                targetValue = target.toFloat(),
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
                label = "depth${card.title}",
            )
            val isFront = target == 0
            val top = totalPeek - stackOffset(depth)
            val inset = INSET * depth
            Box(
                Modifier
                    .zIndex(-target.toFloat())
                    .padding(start = inset.coerceAtLeast(0.dp), end = inset.coerceAtLeast(0.dp))
                    .graphicsLayer {
                        val w = wave.getOrNull(index)?.value ?: 0f
                        translationY = top.toPx() + (if (isFront) drag.value else 0f) - WAVE_LIFT.toPx() * w
                        val pull = if (isFront) (abs(drag.value) / (threshold * 4)).coerceAtMost(0.06f) else 0f
                        val s = (1f - pull) * (1f + WAVE_SCALE * w)
                        scaleX = s
                        scaleY = s
                    }
                    .fillMaxWidth()
                    .height(cardHeight),
            ) {
                StackCard(
                    card = card,
                    depth = depth,
                    isFront = isFront,
                    onClick = { if (isFront) onOpen(card.collection) else bringToFront(index) },
                )
            }
        }
    }
}

@Composable
private fun StackCard(card: HomeCard, depth: Float, isFront: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val thumb = rememberThumbRequest(card.cover)
    val backdrop = rememberBackdrop(thumb)
    val backness = depth.coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxSize()
            .sharedContainer("collection-${card.collection.key}", enabled = isFront)
            .softShadow(if (isFront) 22.dp else 8.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
    ) {
        if (card.cover != null) {
            AsyncImage(
                model = card.cover.uri,
                contentDescription = card.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .backdropSource(backdrop)
                    .then(if (Build.VERSION.SDK_INT >= 31 && backness > 0.01f) Modifier.blur((backness * 3).dp) else Modifier),
            )
        } else {
            EmptyCardArt(card)
        }
        // Tint for cards in the back of the stack.
        if (backness > 0.01f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to LocalAppColors.current.mediaScrim.copy(alpha = 0.10f * backness),
                            0.3f to LocalAppColors.current.mediaScrim.copy(alpha = 0.32f * backness),
                        ),
                    ),
            )
            Box(
                Modifier.fillMaxWidth().height(stripHeight(depth)).graphicsLayer { alpha = backness },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    card.title,
                    color = LocalAppColors.current.onMedia,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = (22f - 2f * depth.coerceIn(1f, 3f)).sp,
                        fontWeight = FontWeight.SemiBold,
                        shadow = GlassTextShadow,
                    ),
                )
            }
        }
        // Glass label on the front card.
        if (backness < 0.99f) {
            GlassSurface(
                backdrop = backdrop,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 44.dp)
                    .widthIn(min = 160.dp)
                    .graphicsLayer {
                        alpha = 1f - backness
                        val s = 0.85f + 0.15f * (1f - backness)
                        scaleX = s; scaleY = s
                    },
            ) {
                Column(
                    Modifier.align(Alignment.Center).padding(horizontal = 26.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val glass = LocalAppColors.current
                    Text(card.title, color = glass.onGlass, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp, shadow = glass.glassTextShadow))
                    Text("( ${card.count} )", color = glass.onGlassVariant, style = MaterialTheme.typography.labelSmall.copy(shadow = glass.glassTextShadow))
                }
            }
        }
    }
}

@Composable
private fun EmptyCardArt(card: HomeCard) {
    val icon: ImageVector = when (card.collection) {
        MediaCollection.Likes -> Icons.Outlined.ThumbUp
        MediaCollection.Favorites -> Icons.Outlined.FavoriteBorder
        MediaCollection.Videos -> Icons.Outlined.Videocam
        else -> Icons.Outlined.CameraAlt
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(LocalAppColors.current.emptyArt)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = LocalAppColors.current.onAccent.copy(alpha = 0.85f), modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                "Nothing here yet",
                color = LocalAppColors.current.onAccent.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.width(200.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

