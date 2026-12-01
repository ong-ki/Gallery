package com.example.gallery.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gallery.data.media.Bucket
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.repo.GalleryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GalleryViewModel @Inject constructor(private val repo: GalleryRepository) : ViewModel() {
    val media: StateFlow<List<MediaItem>?> = repo.visibleMedia
    val buckets: StateFlow<List<Bucket>> =
        repo.buckets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val albums: StateFlow<List<GalleryRepository.AlbumSummary>> =
        repo.albumSummaries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun rename(id: Long, name: String) = viewModelScope.launch { repo.renameAlbum(id, name) }
    fun delete(id: Long) = viewModelScope.launch { repo.deleteAlbum(id) }
}
