package com.example.gallery.ui.collection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBackIosNew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.repo.MediaCollection
import com.example.gallery.ui.MainViewModel
import com.example.gallery.ui.components.CircleIconButton
import com.example.gallery.ui.components.ConfirmDialog
import com.example.gallery.ui.components.EmptyState
import com.example.gallery.ui.components.GlassSurface
import com.example.gallery.ui.components.GlassTextShadow
import com.example.gallery.ui.components.MediaTile
import com.example.gallery.ui.components.NameDialog
import com.example.gallery.ui.components.SelectionTopBar
import com.example.gallery.ui.components.PurpleFab
import com.example.gallery.ui.components.backdropSource
import com.example.gallery.ui.components.dayLabel
import com.example.gallery.ui.components.rememberBackdrop
import com.example.gallery.ui.components.rememberThumbRequest
import com.example.gallery.ui.components.softShadow
import com.example.gallery.ui.nav.sharedContainer
import com.example.gallery.ui.theme.LocalAppColors

@Composable
fun CollectionScreen(
    main: MainViewModel,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenViewer: (MediaCollection, Long) -> Unit,
    onCreateAlbum: () -> Unit,
    onAddPhotos: (Long) -> Unit,
    viewModel: CollectionViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val newestFirst by viewModel.newestFirst.collectAsStateWithLifecycle()
    val collection = viewModel.collection
    val albumId = (collection as? MediaCollection.Album)?.id
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    val onItemClick: (MediaItem) -> Unit = { item ->
        if (main.selectionActive) main.toggle(item.id) else onOpenViewer(collection, item.id)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            val allIds = remember(ui.items) { ui.items.orEmpty().map { it.id } }
            if (main.selectionActive) {
                val all = allIds.isNotEmpty() && main.selected.size >= allIds.size && main.selected.containsAll(allIds)
                SelectionTopBar(
                    count = main.selected.size,
                    allSelected = all,
                    onClose = { main.setSelectionMode(false) },
                    onToggleAll = { main.setSelected(allIds, !all) },
                )
            } else Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(Icons.Outlined.ArrowBackIosNew, "Back", onBack, size = 40.dp)
                Text(
                    ui.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                CircleIconButton(Icons.Outlined.Search, "Search", onSearch, size = 40.dp)
            }
            val items = ui.items
            when {
                items == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                items.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.PhotoLibrary,
                    title = if (albumId != null) "This album is empty" else "Nothing here yet",
                    message = when (collection) {
                        MediaCollection.Likes -> "Tap the thumbs-up on any photo to see it here."
                        MediaCollection.Favorites -> "Tap the heart on any photo to keep it here."
                        MediaCollection.Videos -> "Videos you record will show up here."
                        MediaCollection.Camera -> "Photos from your camera will show up here."
                        else -> "Add some photos to get started."
                    },
                    actionLabel = if (albumId != null) "Add photos" else null,
                    onAction = albumId?.let { id -> { onAddPhotos(id) } },
                    modifier = Modifier.fillMaxSize().padding(bottom = 80.dp),
                )
                else -> LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 140.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalItemSpacing = 12.dp,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    ui.hero?.let { hero ->
                        item(key = "hero", span = StaggeredGridItemSpan.FullLine) {
                            HeroCard(
                                hero = hero,
                                sharedKey = "collection-${collection.key}",
                                onClick = { onItemClick(hero.item) },
                                onToggleFavorite = { viewModel.toggleFavorite(hero.item, !hero.favorite) },
                            )
                        }
                    }
                    val hasToday = ui.today.isNotEmpty()
                    item(key = "section", span = StaggeredGridItemSpan.FullLine) {
                        SectionHeader(
                            title = if (hasToday) "Today's capture" else "Recent captures",
                            selecting = main.selectionActive,
                            onToggleSelect = { main.setSelectionMode(!main.selectionActive) },
                            newestFirst = newestFirst,
                            onToggleSort = viewModel::toggleSort,
                            isAlbum = albumId != null,
                            onAddPhotos = { albumId?.let(onAddPhotos) },
                            onRename = { renaming = true },
                            onDelete = { deleting = true },
                        )
                    }
                    val chipFor: (MediaItem) -> String =
                        if (collection is MediaCollection.Bucket) { it -> dayLabel(it.dateTaken) } else { it -> it.bucketName }
                    if (hasToday) {
                        items(ui.today, key = { it.id }) { item ->
                            StaggeredTile(item, main, chipFor(item), onItemClick)
                        }
                        if (ui.earlier.isNotEmpty()) {
                            item(key = "earlier", span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    "Earlier",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                    }
                    items(if (hasToday) ui.earlier else items, key = { it.id }) { item ->
                        StaggeredTile(item, main, chipFor(item), onItemClick)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !main.selectionActive,
            enter = scaleIn(spring(dampingRatio = 0.5f, stiffness = 400f)),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 26.dp),
        ) {
            PurpleFab(
                icon = Icons.Outlined.Add,
                contentDescription = if (albumId != null) "Add photos" else "Create album",
                onClick = { if (albumId != null) onAddPhotos(albumId) else onCreateAlbum() },
                size = 52.dp,
            )
        }
    }

    if (renaming) {
        NameDialog("Rename album", "Save", initial = ui.title, onDismiss = { renaming = false }) {
            renaming = false
            viewModel.renameAlbum(it)
        }
    }
    if (deleting) {
        ConfirmDialog(
            title = "Delete \"${ui.title}\"?",
            message = "The album is removed. Photos stay on your device.",
            confirmLabel = "Delete",
            onDismiss = { deleting = false },
        ) {
            deleting = false
            viewModel.deleteAlbum()
            onBack()
        }
    }
}

@Composable
private fun StaggeredTile(item: MediaItem, main: MainViewModel, chip: String, onClick: (MediaItem) -> Unit) {
    // Natural aspect ratio, clamped so the grid keeps the tall/short rhythm of the design.
    val ratio = remember(item.id) {
        val r = item.aspectRatio
        when {
            r < 0.95f -> r.coerceIn(0.66f, 0.8f)
            r > 1.05f -> r.coerceIn(1.15f, 1.3f)
            else -> 1f
        }
    }
    MediaTile(
        item = item,
        selectionMode = main.selectionActive,
        selected = item.id in main.selected,
        onClick = { onClick(item) },
        onLongClick = { main.startSelection(item.id) },
        chip = chip,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().aspectRatio(ratio),
    )
}

@Composable
private fun HeroCard(hero: Hero, sharedKey: String, onClick: () -> Unit, onToggleFavorite: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val thumb = rememberThumbRequest(hero.item)
    val backdrop = rememberBackdrop(thumb)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1.45f)
            .sharedContainer(sharedKey)
            .softShadow(16.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = hero.item.uri,
            contentDescription = hero.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().backdropSource(backdrop),
        )
        GlassSurface(
            backdrop = backdrop,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
        ) {
            Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(hero.title, color = LocalAppColors.current.onGlass, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, shadow = LocalAppColors.current.glassTextShadow))
                    Text(
                        "${hero.highlights} highlight${if (hero.highlights == 1) "" else "s"}",
                        color = LocalAppColors.current.onGlassVariant,
                        style = MaterialTheme.typography.labelSmall.copy(shadow = LocalAppColors.current.glassTextShadow),
                    )
                }
                val scale by animateFloatAsState(
                    if (hero.favorite) 1.15f else 1f,
                    spring(dampingRatio = 0.35f, stiffness = 500f),
                    label = "heart",
                )
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(remember { MutableInteractionSource() }, null, onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (hero.favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (hero.favorite) "Unfavorite" else "Favorite",
                        tint = LocalAppColors.current.onGlass,
                        modifier = Modifier.size(20.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    selecting: Boolean,
    onToggleSelect: () -> Unit,
    newestFirst: Boolean,
    onToggleSort: () -> Unit,
    isAlbum: Boolean,
    onAddPhotos: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val accent = LocalAppColors.current.accent
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        SmallRound(onClick = onToggleSelect, active = selecting, accent = accent) {
            Icon(Icons.Outlined.Check, "Select", tint = if (selecting) LocalAppColors.current.onAccent else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(8.dp))
        Box {
            SmallRound(onClick = { menu = true }, active = false, accent = accent) {
                Icon(Icons.Outlined.MoreVert, "More", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(14.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(if (newestFirst) "Oldest first" else "Newest first") },
                    onClick = { menu = false; onToggleSort() },
                )
                if (isAlbum) {
                    DropdownMenuItem(text = { Text("Add photos") }, onClick = { menu = false; onAddPhotos() })
                    DropdownMenuItem(text = { Text("Rename album") }, onClick = { menu = false; onRename() })
                    DropdownMenuItem(text = { Text("Delete album") }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun SmallRound(onClick: () -> Unit, active: Boolean, accent: Color, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(26.dp)
            .softShadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(if (active) accent else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}
