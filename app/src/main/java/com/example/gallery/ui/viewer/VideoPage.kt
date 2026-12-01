package com.example.gallery.ui.viewer

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.gallery.data.media.MediaItem
import com.example.gallery.ui.components.rememberThumbRequest
import com.example.gallery.ui.components.rememberVideoDuration
import com.example.gallery.ui.theme.LocalAppColors
import kotlinx.coroutines.delay

/** Video surface. The shared player is attached only on the settled page; other pages show the poster. */
@OptIn(UnstableApi::class)
@Composable
fun VideoPage(
    item: MediaItem,
    player: ExoPlayer?,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (player != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        setBackgroundColor(android.graphics.Color.BLACK)
                        this.player = player
                    }
                },
                update = { it.player = player },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AsyncImage(
                model = rememberThumbRequest(item),
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Tap layer (does not consume drags, so the pager can still swipe).
        val currentOnTap by rememberUpdatedState(onTap)
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { currentOnTap() }) })
    }
}

/** Observable snapshot of the player, polled every 200 ms while playing. */
private class PlaybackState(isPlaying: Boolean, position: Long, duration: Long) {
    var isPlaying by mutableStateOf(isPlaying)
    var position by mutableLongStateOf(position)
    var duration by mutableLongStateOf(duration)
}

/**
 * Custom controls: centre play/pause, then (bottom) seek bar, and a row with
 * "current / total" time, playback-speed gear and the rotate button.
 */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoControls(
    item: MediaItem,
    player: ExoPlayer,
    visible: Boolean,
    bottomPadding: Dp,
    onRotate: () -> Unit,
    onInteraction: () -> Unit,
) {
    val fallbackDuration = rememberVideoDuration(item)
    val state = remember(player) { PlaybackState(player.isPlaying, player.currentPosition, player.duration) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                state.isPlaying = p.isPlaying
                state.position = p.currentPosition
                state.duration = p.duration
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player, state.isPlaying) {
        while (state.isPlaying) {
            state.position = player.currentPosition
            if (player.duration > 0) state.duration = player.duration
            delay(200)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { player.pause() }

    val total = state.duration.takeIf { it > 0 } ?: fallbackDuration
    var scrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }
    val shownPosition = if (scrubbing) (scrubValue * total).toLong() else if (total > 0) state.position.coerceAtMost(total) else state.position
    val accent = LocalAppColors.current.accent

    Box(Modifier.fillMaxSize()) {
        // Centre play / pause.
        AnimatedVisibility(
            visible = visible || !state.isPlaying,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable {
                        onInteraction()
                        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                        if (player.isPlaying) player.pause() else player.play()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (state.isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = bottomPadding)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Slider(
                    value = if (scrubbing) scrubValue else if (total > 0) shownPosition.toFloat() / total else 0f,
                    onValueChange = {
                        onInteraction()
                        scrubbing = true
                        scrubValue = it
                    },
                    onValueChangeFinished = {
                        player.seekTo((scrubValue * total).toLong())
                        state.position = (scrubValue * total).toLong()
                        scrubbing = false
                    },
                    thumb = {
                        Box(
                            Modifier
                                .size(18.dp)
                                .shadow(3.dp, CircleShape)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    },
                    track = { sliderState ->
                        val span = sliderState.valueRange.endInclusive - sliderState.valueRange.start
                        val fraction = if (span > 0f) ((sliderState.value - sliderState.valueRange.start) / span).coerceIn(0f, 1f) else 0f
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.3f)),
                        ) {
                            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(if (accent.luminance() < 0.2f) Color(0xFFB98CE0) else accent))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                )
                Row(
                    Modifier.fillMaxWidth().height(40.dp).padding(start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "${formatClock(shownPosition)} / ${if (total > 0) formatClock(total) else "--:--"}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    SpeedButton(player, onInteraction)
                    ControlIcon(Icons.Outlined.ScreenRotation, "Rotate") {
                        onInteraction()
                        onRotate()
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedButton(player: ExoPlayer, onInteraction: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(player.playbackParameters.speed) }
    Box {
        ControlIcon(Icons.Outlined.Settings, "Playback speed") {
            onInteraction()
            open = true
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                DropdownMenuItem(
                    text = { Text((if (s == 1f) "Normal" else "${s}x") + if (s == speed) "  ✓" else "") },
                    onClick = {
                        player.setPlaybackSpeed(s)
                        speed = s
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ControlIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = Color.White, modifier = Modifier.size(22.dp)) }
}

fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

