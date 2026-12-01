package com.example.gallery.ui.trash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gallery.data.repo.GalleryRepository
import com.example.gallery.data.repo.MediaCollection
import com.example.gallery.data.repo.TrashedMedia
import com.example.gallery.ui.MainViewModel
import com.example.gallery.ui.components.ConfirmDialog
import com.example.gallery.ui.components.DayGroupedGrid
import com.example.gallery.ui.components.EmptyState
import com.example.gallery.ui.components.TabHeader
import com.example.gallery.ui.components.SelectionTopBar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class TrashViewModel @Inject constructor(repo: GalleryRepository) : ViewModel() {
    val trash: StateFlow<List<TrashedMedia>?> = repo.trash
}

@Composable
fun TrashScreen(
    main: MainViewModel,
    bottomInset: Dp,
    onOpenViewer: (MediaCollection, Long) -> Unit,
    viewModel: TrashViewModel = hiltViewModel(),
) {
    val trash by viewModel.trash.collectAsStateWithLifecycle()
    var confirmEmpty by remember { mutableStateOf(false) }
    val allIds = remember(trash) { trash.orEmpty().map { it.item.id } }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        if (main.selectionActive) {
            val all = allIds.isNotEmpty() && main.selected.size >= allIds.size && main.selected.containsAll(allIds)
            SelectionTopBar(
                count = main.selected.size,
                allSelected = all,
                onClose = { main.setSelectionMode(false) },
                onToggleAll = { main.setSelected(allIds, !all) },
            )
        } else {
            TabHeader("Trash", subtitle = trash?.let { "${it.size} item${if (it.size == 1) "" else "s"}" }) {
                if (!trash.isNullOrEmpty()) {
                    TextButton(onClick = { confirmEmpty = true }) {
                        Text("Empty", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        val list = trash
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            list.isEmpty() -> EmptyState(
                Icons.Outlined.DeleteOutline,
                "Trash is empty",
                "Deleted photos and videos stay here for 30 days before they're removed for good.",
                modifier = Modifier.fillMaxSize().padding(bottom = bottomInset),
            )
            else -> {
                val days = remember(list) { list.associate { it.item.id to it.daysLeft } }
                DayGroupedGrid(
                    items = list.map { it.item },
                    grouped = false,
                    selectionMode = main.selectionActive,
                    selected = main.selected,
                    onClick = { if (main.selectionActive) main.toggle(it.id) else onOpenViewer(MediaCollection.Trash, it.id) },
                    onLongClick = { main.startSelection(it.id) },
                    badge = { item -> days[item.id]?.let { d -> if (d <= 1) "1 day" else "$d days" } },
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomInset + 16.dp),
                    header = { InfoCard() },
                )
            }
        }
    }
    if (confirmEmpty) {
        ConfirmDialog(
            title = "Empty trash?",
            message = "All items in the trash will be permanently deleted from this device.",
            confirmLabel = "Delete all",
            onDismiss = { confirmEmpty = false },
        ) {
            confirmEmpty = false
            main.emptyTrash()
        }
    }
}

@Composable
private fun InfoCard() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            "Items are permanently deleted after 30 days.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
