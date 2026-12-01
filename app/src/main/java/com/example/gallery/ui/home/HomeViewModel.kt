package com.example.gallery.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.repo.GalleryRepository
import com.example.gallery.data.repo.MediaCollection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@Immutable
data class HomeCard(
    val collection: MediaCollection,
    val title: String,
    val cover: MediaItem?,
    val count: Int,
)

@HiltViewModel
class HomeViewModel @Inject constructor(repo: GalleryRepository) : ViewModel() {

    /** Back-to-front: Like, Favorite, Videos, Camera. `null` while loading. */
    val cards: StateFlow<List<HomeCard>?> = combine(
        repo.items(MediaCollection.Likes),
        repo.items(MediaCollection.Favorites),
        repo.items(MediaCollection.Videos),
        repo.items(MediaCollection.Camera),
    ) { likes, favs, videos, camera ->
        if (likes == null || favs == null || videos == null || camera == null) return@combine null
        listOf(
            HomeCard(MediaCollection.Likes, "Like", likes.firstOrNull(), likes.size),
            HomeCard(MediaCollection.Favorites, "Favorite", favs.firstOrNull(), favs.size),
            HomeCard(MediaCollection.Videos, "Videos", videos.firstOrNull(), videos.size),
            HomeCard(MediaCollection.Camera, "Camera", camera.firstOrNull(), camera.size),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
