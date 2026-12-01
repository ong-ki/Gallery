package com.example.gallery.ui.picker

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBackIosNew
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.repo.GalleryRepository
import com.example.gallery.data.repo.MediaCollection
import com.example.gallery.ui.components.CircleIconButton
import com.example.gallery.ui.components.DayGroupedGrid
import com.example.gallery.ui.components.EmptyState
import com.example.gallery.ui.components.softShadow
import com.example.gallery.ui.theme.LocalAppColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PickerViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: GalleryRepository,
) : ViewModel() {
    val albumId: Long = savedState.get<Long>("albumId") ?: 0L

    val title: StateFlow<String> = repo.title(MediaCollection.Album(albumId))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    /** Everything not already in the album. */
    val candidates: StateFlow<List<MediaItem>?> =
        combine(repo.visibleMedia, repo.items(MediaCollection.Album(albumId))) { all, inAlbum ->
            if (all == null || inAlbum == null) null else {
                val existing = inAlbum.mapTo(HashSet()) { it.id }
                all.filterNot { it.id in existing }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun add(ids: Collection<Long>, done: () -> Unit) {
        viewModelScope.launch {
            repo.addToAlbum(albumId, ids)
            done()
        }
    }
}

@Composable
fun PickerScreen(onBack: () -> Unit, viewModel: PickerViewModel = hiltViewModel()) {
    val title by viewModel.title.collectAsStateWithLifecycle()
    val items by viewModel.candidates.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(listOf<Long>()) }
    val selectedSet = selected.toSet()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(Icons.Outlined.ArrowBackIosNew, "Back", onBack, size = 40.dp)
                Text(
                    "Add to $title",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f).padding(end = 40.dp),
                )
            }
            val list = items
            when {
                list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                list.isEmpty() -> EmptyState(
                    Icons.Outlined.PhotoLibrary,
                    "All caught up",
                    "Every photo on this device is already in this album.",
                    modifier = Modifier.fillMaxSize(),
                )
                else -> DayGroupedGrid(
                    items = list,
                    selectionMode = true,
                    selected = selectedSet,
                    onClick = { selected = if (it.id in selectedSet) selected - it.id else selected + it.id },
                    onLongClick = { selected = if (it.id in selectedSet) selected - it.id else selected + it.id },
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = selected.isNotEmpty(),
            enter = slideInVertically(spring(dampingRatio = 0.7f)) { it * 2 },
            exit = slideOutVertically { it * 2 } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
        ) {
            val shape = RoundedCornerShape(50)
            Button(
                onClick = { viewModel.add(selected, onBack) },
                shape = shape,
                colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.accent, contentColor = LocalAppColors.current.onAccent),
                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
                modifier = Modifier.softShadow(14.dp, shape),
            ) {
                Text("Add ${selected.size}", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
