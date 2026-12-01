package com.example.gallery.ui.gallery

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.repo.MediaCollection
import com.example.gallery.ui.MainViewModel
import com.example.gallery.ui.components.CircleIconButton
import com.example.gallery.ui.components.ConfirmDialog
import com.example.gallery.ui.components.DateHeader
import com.example.gallery.ui.components.DayGroupedGrid
import com.example.gallery.ui.components.EmptyState
import com.example.gallery.ui.components.GlassSurface
import com.example.gallery.ui.components.GlassTextShadow
import com.example.gallery.ui.components.NameDialog
import com.example.gallery.ui.components.TabHeader
import com.example.gallery.ui.components.SelectionTopBar
import com.example.gallery.ui.components.backdropSource
import com.example.gallery.ui.components.rememberBackdrop
import com.example.gallery.ui.components.rememberThumbRequest
import com.example.gallery.ui.components.softShadow
import com.example.gallery.ui.theme.LocalAppColors

@Composable
fun GalleryScreen(
    main: MainViewModel,
    bottomInset: Dp,
    onOpenViewer: (MediaCollection, Long) -> Unit,
    onOpenCollection: (MediaCollection) -> Unit,
    onSearch: () -> Unit,
    onCreateAlbum: () -> Unit,
    viewModel: GalleryViewModel = hiltViewModel(),
) {
    val media by viewModel.media.collectAsStateWithLifecycle()
    val buckets by viewModel.buckets.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }

    // All ids of the current view (not just what's on screen).
    val allIds = remember(media) { media.orEmpty().map { it.id } }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        if (main.selectionActive && tab == 0) {
            val all = allIds.isNotEmpty() && main.selected.size >= allIds.size && main.selected.containsAll(allIds)
            SelectionTopBar(
                count = main.selected.size,
                allSelected = all,
                onClose = { main.setSelectionMode(false) },
                onToggleAll = { main.setSelected(allIds, !all) },
            )
        } else {
            TabHeader(
                title = "Gallery",
                subtitle = media?.let { "${it.size} item${if (it.size == 1) "" else "s"}" },
            ) {
                CircleIconButton(Icons.Outlined.Search, "Search", onSearch, size = 46.dp)
            }
        }
        Segmented(
            options = listOf("Photos", "Albums"),
            selected = tab,
            onSelect = {
                tab = it
                if (it == 1) main.setSelectionMode(false)
            },
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(6.dp))
        AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "galleryTab") { t ->
            if (t == 0) {
                val list = media
                when {
                    list == null -> Loading()
                    list.isEmpty() -> EmptyState(
                        Icons.Outlined.PhotoLibrary,
                        "No photos yet",
                        "Photos and videos on this device will appear here.",
                        modifier = Modifier.padding(bottom = bottomInset),
                    )
                    else -> DayGroupedGrid(
                        items = list,
                        selectionMode = main.selectionActive,
                        selected = main.selected,
                        onClick = { if (main.selectionActive) main.toggle(it.id) else onOpenViewer(MediaCollection.All, it.id) },
                        onLongClick = { main.startSelection(it.id) },
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomInset + 16.dp),
                        onToggleGroup = { ids, select -> main.setSelected(ids, select) },
                    )
                }
            } else {
                AlbumsGrid(
                    albums = albums,
                    buckets = buckets,
                    bottomInset = bottomInset,
                    onOpen = onOpenCollection,
                    onCreateAlbum = onCreateAlbum,
                    onRename = { id, name -> viewModel.rename(id, name) },
                    onDelete = { viewModel.delete(it) },
                )
            }
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val extras = LocalAppColors.current
    val shape = RoundedCornerShape(50)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
    ) {
        val segment = maxWidth / options.size
        val offset by animateDpAsState(segment * selected, spring(dampingRatio = 0.7f, stiffness = 500f), label = "seg")
        Box(
            Modifier
                .offset(x = offset)
                .width(segment)
                .fillMaxHeight()
                .softShadow(6.dp, shape)
                .clip(shape)
                .background(extras.accent),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(shape).clickable { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (i == selected) extras.onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumsGrid(
    albums: List<com.example.gallery.data.repo.GalleryRepository.AlbumSummary>,
    buckets: List<com.example.gallery.data.media.Bucket>,
    bottomInset: Dp,
    onOpen: (MediaCollection) -> Unit,
    onCreateAlbum: () -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var renaming by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var deleting by remember { mutableStateOf<Pair<Long, String>?>(null) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomInset + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { DateHeader("My albums") }
        if (albums.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onCreateAlbum)
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Create your first album", style = MaterialTheme.typography.titleSmall)
                        Text("Tap + to collect your best moments", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        items(albums, key = { "a${it.album.id}" }) { summary ->
            var menu by remember { mutableStateOf(false) }
            Box {
                AlbumCard(
                    title = summary.album.name,
                    count = summary.count,
                    cover = summary.cover,
                    onClick = { onOpen(MediaCollection.Album(summary.album.id)) },
                    onLongClick = { menu = true },
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Rename") }, onClick = {
                        menu = false
                        renaming = summary.album.id to summary.album.name
                    })
                    DropdownMenuItem(text = { Text("Delete album") }, onClick = {
                        menu = false
                        deleting = summary.album.id to summary.album.name
                    })
                }
            }
        }
        if (buckets.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { DateHeader("On this device") }
            items(buckets, key = { "b${it.id}" }) { bucket ->
                AlbumCard(
                    title = bucket.name,
                    count = bucket.count,
                    cover = bucket.cover,
                    onClick = { onOpen(MediaCollection.Bucket(bucket.id)) },
                    onLongClick = null,
                )
            }
        }
    }
    renaming?.let { (id, name) ->
        NameDialog("Rename album", "Save", initial = name, onDismiss = { renaming = null }) {
            onRename(id, it)
            renaming = null
        }
    }
    deleting?.let { (id, name) ->
        ConfirmDialog(
            title = "Delete \"$name\"?",
            message = "The album is removed. Photos stay on your device.",
            confirmLabel = "Delete",
            onDismiss = { deleting = null },
        ) {
            onDelete(id)
            deleting = null
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumCard(
    title: String,
    count: Int,
    cover: MediaItem?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    val thumb = rememberThumbRequest(cover)
    val backdrop = rememberBackdrop(thumb)
    Box(
        modifier
            .aspectRatio(0.86f)
            .softShadow(10.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        if (thumb != null) {
            AsyncImage(
                model = thumb,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().backdropSource(backdrop),
            )
        } else {
            Icon(
                Icons.Outlined.PhotoAlbum, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center).size(40.dp),
            )
        }
        GlassSurface(
            backdrop = backdrop,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                Text(
                    title,
                    color = if (thumb != null) LocalAppColors.current.onGlass else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall.copy(shadow = if (thumb != null) LocalAppColors.current.glassTextShadow else null),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "$count item${if (count == 1) "" else "s"}",
                    color = if (thumb != null) LocalAppColors.current.onGlassVariant else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall.copy(shadow = if (thumb != null) LocalAppColors.current.glassTextShadow else null),
                )
            }
        }
    }
}
