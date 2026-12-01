package com.example.gallery.ui.viewer

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.example.gallery.data.video.Fmp4Index
import com.example.gallery.data.video.IndexedFmp4Extractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.repo.GalleryRepository
import com.example.gallery.data.repo.MediaCollection
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import androidx.media3.common.MediaItem as Media3Item

@HiltViewModel
class ViewerViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: GalleryRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val collection: MediaCollection = MediaCollection.parse(savedState.get<String>("key").orEmpty())
    val startId: Long = savedState.get<Long>("id") ?: 0L
    val isTrash = collection == MediaCollection.Trash

    val items: StateFlow<List<MediaItem>?> =
        repo.items(collection).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val favorites: StateFlow<Set<Long>> = repo.favoriteIds
    val likes: StateFlow<Set<Long>> = repo.likeIds

    fun setFavorite(item: MediaItem, value: Boolean) = viewModelScope.launch { repo.setFavorite(listOf(item.id), value) }
    fun setLiked(item: MediaItem, value: Boolean) = viewModelScope.launch { repo.setLiked(listOf(item.id), value) }
    fun restore(item: MediaItem) = viewModelScope.launch { repo.restore(listOf(item.id)) }

    // ---- Video playback: one player for the whole viewer, kept across rotation. ----

    private var _player: ExoPlayer? = null
    val player: ExoPlayer
        get() = _player ?: ExoPlayer.Builder(context).build().also { _player = it }

    private var loadedId: Long? = null

    /** Loads [item] if it is not already the loaded video; keeps position/play state otherwise. */
    @OptIn(UnstableApi::class)
    fun load(item: MediaItem) {
        if (loadedId == item.id) return
        loadedId = item.id
        viewModelScope.launch {
            // Fragmented MP4s without an index get one built here so duration + seeking work.
            val index = withContext(Dispatchers.IO) { Fmp4Index.scan(context, item.uri) }
            if (loadedId != item.id) return@launch
            val mediaItem = Media3Item.fromUri(item.uri)
            if (index != null) {
                val source = ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context), IndexedFmp4Extractor.factory(index))
                    .createMediaSource(mediaItem)
                player.setMediaSource(source)
            } else {
                player.setMediaItem(mediaItem)
            }
            player.prepare()
            player.playWhenReady = true
        }
    }

    /** Called when the settled page is not a video. */
    fun unload() {
        if (loadedId == null) return
        loadedId = null
        _player?.run {
            stop()
            clearMediaItems()
        }
    }

    override fun onCleared() {
        _player?.release()
        _player = null
    }
}
