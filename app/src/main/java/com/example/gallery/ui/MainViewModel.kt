package com.example.gallery.ui

import android.content.IntentSender
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.repo.DeleteOutcome
import com.example.gallery.data.repo.GalleryRepository
import com.example.gallery.data.repo.MediaCollection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface UiEvent {
    data class Message(val text: String, val undo: (() -> Unit)? = null) : UiEvent
    data class ConfirmDelete(val sender: IntentSender, val ids: List<Long>) : UiEvent
    data class OpenCollection(val collection: MediaCollection) : UiEvent
}

/** Activity-wide state: multi-select, album creation, delete confirmation, snackbars. */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val repo: GalleryRepository,
) : ViewModel() {

    var selectionActive by mutableStateOf(false)
        private set
    var selected by mutableStateOf<Set<Long>>(emptySet())
        private set

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val albums: StateFlow<List<GalleryRepository.AlbumSummary>> =
        repo.albumSummaries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var expiryChecked = false

    fun onPermissionGranted() {
        repo.reload()
        if (!expiryChecked) {
            expiryChecked = true
            viewModelScope.launch {
                val expired = repo.expiredTrashIds()
                if (expired.isEmpty()) return@launch
                if (Build.VERSION.SDK_INT < 30) {
                    repo.deleteSilently(expired)
                } else {
                    handleDelete(repo.deletePermanently(expired))
                }
            }
        }
    }

    // ---- Selection ----

    fun setSelectionMode(active: Boolean) {
        selectionActive = active
        if (!active) selected = emptySet()
    }

    fun clearSelected() {
        selected = emptySet()
    }

    fun selectAllVisible() {
        selectAll(repo.visibleMedia.value.orEmpty().map { it.id })
    }

    fun toggle(id: Long) {
        selected = if (id in selected) selected - id else selected + id
        if (!selectionActive) selectionActive = true
    }

    fun startSelection(id: Long) {
        selectionActive = true
        selected = selected + id
    }

    fun selectAll(ids: Collection<Long>) {
        selectionActive = true
        selected = if (selected.containsAll(ids)) emptySet() else ids.toHashSet()
    }

    /** Adds or removes [ids] (a whole view or one day group) without touching other selected ids. */
    fun setSelected(ids: Collection<Long>, select: Boolean) {
        selectionActive = true
        selected = if (select) HashSet(selected).apply { addAll(ids) } else HashSet(selected).apply { removeAll(ids.toSet()) }
    }

    fun selectedItems(): List<MediaItem> {
        val all = repo.allMedia.value.orEmpty()
        val ids = selected
        return all.filter { it.id in ids }
    }

    // ---- Bulk progress ----

    data class Progress(val label: String, val done: Int, val total: Int)

    /** Non-null while a large bulk action runs; shown as a progress pill. */
    var progress by mutableStateOf<Progress?>(null)
        private set

    /** Runs [block] over [ids] in chunks off the main thread, publishing progress for large batches. */
    private suspend fun chunked(label: String, ids: List<Long>, block: suspend (List<Long>) -> Unit) {
        val show = ids.size >= PROGRESS_MIN
        var done = 0
        try {
            for (chunk in ids.chunked(CHUNK)) {
                withContext(Dispatchers.IO) { block(chunk) }
                done += chunk.size
                if (show) progress = Progress(label, done, ids.size)
            }
        } finally {
            progress = null
        }
    }

    /** Share sheet (binder) can't take unlimited URIs; resolves items in the background. */
    fun shareSelected(onReady: (List<MediaItem>, Int) -> Unit) {
        val ids = selected
        if (ids.isEmpty()) return
        viewModelScope.launch {
            progress = Progress("Preparing share", 0, ids.size)
            val items = withContext(Dispatchers.Default) { repo.allMedia.value.orEmpty().filter { it.id in ids } }
            progress = null
            onReady(items.take(MAX_SHARE), items.size)
        }
    }

    // ---- Actions on selection ----

    fun likeSelected() = act { ids ->
        val allLiked = repo.likeIds.value.containsAll(ids)
        repo.setLiked(ids, !allLiked)
        message(if (allLiked) "Removed ${ids.size} from Like" else "Added ${ids.size} to Like")
    }

    fun favoriteSelected() = act { ids ->
        val allFav = repo.favoriteIds.value.containsAll(ids)
        chunked(if (allFav) "Removing from Favorite" else "Adding to Favorite", ids) { repo.setFavorite(it, !allFav) }
        message(if (allFav) "Removed ${ids.size} from Favorite" else "Added ${ids.size} to Favorite")
    }

    fun trashSelected() {
        val ids = selected
        if (ids.isEmpty()) return
        setSelectionMode(false)
        viewModelScope.launch {
            val items = withContext(Dispatchers.Default) { repo.allMedia.value.orEmpty().filter { it.id in ids } }
            trashNow(items)
        }
    }

    fun trash(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch { trashNow(items) }
    }

    private suspend fun trashNow(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val byId = items.associateBy { it.id }
        val ids = items.map { it.id }
        chunked("Moving to Trash", ids) { chunk -> repo.moveToTrash(chunk.mapNotNull { byId[it] }) }
        _events.send(UiEvent.Message("Moved ${items.size} to Trash") {
            viewModelScope.launch { chunked("Restoring", ids) { repo.restore(it) } }
        })
    }

    fun addSelectedTo(albumId: Long, albumName: String) = act { ids ->
        chunked("Adding to $albumName", ids) { repo.addToAlbum(albumId, it) }
        message("Added ${ids.size} to $albumName")
    }

    fun removeSelectedFrom(albumId: Long) = act { ids ->
        repo.removeFromAlbum(albumId, ids)
        message("Removed ${ids.size} from album")
    }

    fun restoreSelected() = act { ids ->
        chunked("Restoring", ids) { repo.restore(it) }
        message("Restored ${ids.size} item${if (ids.size == 1) "" else "s"}")
    }

    fun deleteSelectedForever() = act { ids -> deleteForever(ids) }

    fun deleteForever(ids: List<Long>) {
        viewModelScope.launch { handleDelete(repo.deletePermanently(ids)) }
    }

    fun emptyTrash() {
        viewModelScope.launch { handleDelete(repo.deletePermanently(repo.allTrashIds())) }
    }

    fun onDeleteResult(ids: List<Long>, confirmed: Boolean) {
        if (!confirmed) return
        viewModelScope.launch {
            repo.onDeleteConfirmed(ids)
            message("Deleted ${ids.size} permanently")
        }
    }

    private suspend fun handleDelete(outcome: DeleteOutcome) {
        when (outcome) {
            DeleteOutcome.Done -> message("Deleted permanently")
            is DeleteOutcome.NeedsConsent -> _events.send(UiEvent.ConfirmDelete(outcome.intentSender, outcome.ids))
        }
    }

    // ---- Albums ----

    fun createAlbum(name: String, includeSelection: Boolean) {
        val ids = if (includeSelection) selected.toList() else emptyList()
        if (includeSelection) setSelectionMode(false)
        viewModelScope.launch {
            val id = repo.createAlbum(name, ids)
            _events.send(UiEvent.OpenCollection(MediaCollection.Album(id)))
        }
    }

    fun createAlbumFromSelection(name: String) = act { ids ->
        repo.createAlbum(name, ids)
        message("Created \"$name\" with ${ids.size} item${if (ids.size == 1) "" else "s"}")
    }

    private fun act(block: suspend (List<Long>) -> Unit) {
        val ids = selected.toList()
        if (ids.isEmpty()) return
        setSelectionMode(false)
        viewModelScope.launch { block(ids) }
    }

    private suspend fun message(text: String) = _events.send(UiEvent.Message(text))

    companion object {
        private const val CHUNK = 500
        private const val PROGRESS_MIN = 200
        /** Keeps the share Intent well under the 1 MB binder transaction limit. */
        const val MAX_SHARE = 500
    }
}
