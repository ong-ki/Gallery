package com.example.gallery.ui.viewer

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBackIosNew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gallery.data.media.MediaItem
import com.example.gallery.ui.MainViewModel
import com.example.gallery.ui.components.ConfirmDialog
import com.example.gallery.ui.components.shareMedia
import com.example.gallery.ui.nav.sharedMedia
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.widget.Toast
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.runtime.rememberCoroutineScope

@Composable
fun ViewerScreen(main: MainViewModel, onBack: () -> Unit, viewModel: ViewerViewModel = hiltViewModel()) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val likes by viewModel.likes.collectAsStateWithLifecycle()
    var chrome by remember { mutableStateOf(true) }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val activity = LocalContext.current as? Activity

    // Viewer follows the device sensor (respecting the user's rotation lock); the rest of the app is portrait.
    // forced = orientation picked with the rotate button (null = automatic).
    var forced by rememberSaveable { mutableStateOf<Int?>(null) }
    DisposableEffect(activity) {
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
    }
    LaunchedEffect(forced) {
        activity?.requestedOrientation = forced ?: ActivityInfo.SCREEN_ORIENTATION_FULL_USER
    }
    val rotate: () -> Unit = {
        forced = if (landscape) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    // Back first leaves a landscape chosen with the rotate button.
    BackHandler(enabled = landscape && forced == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
        forced = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    DarkSystemBars(hidden = !chrome || landscape)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val list = items
        when {
            list == null -> CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
            list.isEmpty() -> LaunchedEffect(Unit) { onBack() }
            else -> Pager(
                list = list,
                startId = viewModel.startId,
                chrome = chrome,
                onChrome = { chrome = it },
                landscape = landscape,
                viewModel = viewModel,
                favorites = favorites,
                likes = likes,
                isTrash = viewModel.isTrash,
                onBack = onBack,
                onRotate = rotate,
                onLike = { viewModel.setLiked(it, it.id !in likes) },
                onFavorite = { viewModel.setFavorite(it, it.id !in favorites) },
                onTrash = { main.trash(listOf(it)) },
                onRestore = { viewModel.restore(it) },
                onDeleteForever = { main.deleteForever(listOf(it.id)) },
            )
        }
    }
}

private val ACTION_BAR_HEIGHT = 64.dp
private val ACTION_BAR_BOTTOM = 20.dp

@Composable
private fun Pager(
    list: List<MediaItem>,
    startId: Long,
    chrome: Boolean,
    onChrome: (Boolean) -> Unit,
    landscape: Boolean,
    viewModel: ViewerViewModel,
    favorites: Set<Long>,
    likes: Set<Long>,
    isTrash: Boolean,
    onBack: () -> Unit,
    onRotate: () -> Unit,
    onLike: (MediaItem) -> Unit,
    onFavorite: (MediaItem) -> Unit,
    onTrash: (MediaItem) -> Unit,
    onRestore: (MediaItem) -> Unit,
    onDeleteForever: (MediaItem) -> Unit,
) {
    val context = LocalContext.current
    val initial = rememberSaveable { list.indexOfFirst { it.id == startId }.coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = initial) { list.size }
    var zoomed by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<MediaItem?>(null) }
    val scope = rememberCoroutineScope()
    var ocrLoading by remember { mutableStateOf(false) }
    var ocr by remember { mutableStateOf<Pair<OcrResult, String>?>(null) }

    val settled = list.getOrNull(pager.settledPage.coerceAtMost(list.lastIndex))
    LaunchedEffect(settled?.id, settled?.isVideo) {
        if (settled != null && settled.isVideo) viewModel.load(settled) else viewModel.unload()
    }
    // Auto-hide controls for a playing video.
    var interaction by remember { mutableStateOf(0) }
    LaunchedEffect(chrome, interaction, settled?.id) {
        if (chrome && settled?.isVideo == true) {
            delay(3500)
            if (viewModel.player.isPlaying) onChrome(false)
        }
    }

    HorizontalPager(
        state = pager,
        beyondViewportPageCount = 1,
        userScrollEnabled = !zoomed,
        pageSpacing = 12.dp,
        key = { list[it].id },
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        val item = list[page]
        val shared = Modifier.sharedMedia("media-${item.id}", enabled = page == pager.currentPage)
        if (item.isVideo) {
            VideoPage(
                item = item,
                player = if (page == pager.settledPage) viewModel.player else null,
                onTap = { onChrome(!chrome) },
                modifier = shared,
            )
        } else {
            ZoomableImage(
                item = item,
                isCurrent = page == pager.currentPage,
                onTap = { onChrome(!chrome) },
                onZoomChanged = { zoomed = it },
                modifier = shared,
            )
        }
    }

    val current = list.getOrNull(pager.currentPage.coerceAtMost(list.lastIndex)) ?: return
    // Landscape video is full-screen: only the player controls are shown.
    val showBars = chrome && !(landscape && current.isVideo)

    if (settled != null && settled.isVideo && settled.id == current.id) {
        VideoControls(
            item = settled,
            player = viewModel.player,
            visible = chrome,
            bottomPadding = if (showBars) ACTION_BAR_BOTTOM + ACTION_BAR_HEIGHT + 12.dp else 24.dp,
            onRotate = onRotate,
            onInteraction = { interaction++ },
        )
    }

    AnimatedVisibility(
        visible = showBars,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.55f), Color.Transparent)))
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(bottom = 18.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundDark(Icons.Outlined.ArrowBackIosNew, "Back", onBack)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(Date(current.dateTaken)),
                    color = Color.White,
                    style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                )
                Text(
                    "${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(current.dateTaken))} · ${current.bucketName}",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "${pager.currentPage + 1}/${list.size}",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp,
            )
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = showBars,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            Row(
                Modifier
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, bottom = if (landscape) 12.dp else ACTION_BAR_BOTTOM)
                    .widthIn(max = if (landscape) 340.dp else 460.dp)
                    .fillMaxWidth()
                    .height(if (landscape) 52.dp else ACTION_BAR_HEIGHT)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1E1A24).copy(alpha = 0.82f))
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isTrash) {
                    ActionIcon(Icons.Outlined.Restore, "Restore", active = false) { onRestore(current) }
                    ActionIcon(Icons.Outlined.DeleteForever, "Delete forever", active = false) { confirmDelete = current }
                } else {
                    ActionIcon(
                        if (current.id in likes) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        "Like", active = current.id in likes,
                    ) { onLike(current) }
                    ActionIcon(
                        if (current.id in favorites) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        "Favorite", active = current.id in favorites,
                    ) { onFavorite(current) }
                    if (!current.isVideo) {
                        ActionIcon(Icons.Outlined.TextFields, "Text", active = false) {
                            if (ocrLoading) return@ActionIcon
                            ocrLoading = true
                            scope.launch {
                                runCatching { recognizeText(context, current.uri) }
                                    .onSuccess { r ->
                                        if (r.blocks.isEmpty()) {
                                            Toast.makeText(context, "No text found in this image", Toast.LENGTH_SHORT).show()
                                        } else {
                                            ocr = r to current.name
                                        }
                                    }
                                    .onFailure { Toast.makeText(context, "Couldn't read text", Toast.LENGTH_SHORT).show() }
                                ocrLoading = false
                            }
                        }
                    }
                    ActionIcon(Icons.Outlined.IosShare, "Share", active = false) { shareMedia(context, listOf(current)) }
                    ActionIcon(Icons.Outlined.DeleteOutline, "Delete", active = false) { onTrash(current) }
                }
            }
        }
    }

    if (ocrLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { TextScanLoading() }
    }
    ocr?.let { (result, name) ->
        TextOverlayScreen(result = result, fileName = name, onClose = { ocr = null })
    }

    confirmDelete?.let { item ->
        ConfirmDialog(
            title = "Delete permanently?",
            message = "\"${item.name}\" will be removed from this device. This can't be undone.",
            confirmLabel = "Delete",
            onDismiss = { confirmDelete = null },
        ) {
            confirmDelete = null
            onDeleteForever(item)
        }
    }
}

@Composable
private fun RoundDark(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = Color.White, modifier = Modifier.size(18.dp)) }
}

@Composable
private fun ActionIcon(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val compact = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val scale by animateFloatAsState(
        if (active) 1.15f else 1f,
        spring(dampingRatio = 0.35f, stiffness = 500f),
        label = "actionScale",
    )
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon, label,
            tint = if (active) Color(0xFFD6B4F5) else Color.White,
            modifier = Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale },
        )
        if (!compact) {
            Spacer(Modifier.height(2.dp))
            Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
        }
    }
}

/** Light status-bar icons on the black viewer; optionally hides system bars for immersive view. */
@Composable
private fun DarkSystemBars(hidden: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return
    DisposableEffect(window) {
        val controller = WindowCompat.getInsetsController(window, view)
        val wasLight = controller.isAppearanceLightStatusBars
        val wasLightNav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = wasLight
            controller.isAppearanceLightNavigationBars = wasLightNav
        }
    }
    LaunchedEffect(hidden) {
        val controller = WindowCompat.getInsetsController(window, view)
        if (hidden) controller.hide(WindowInsetsCompat.Type.systemBars()) else controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

