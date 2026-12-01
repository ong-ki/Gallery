package com.example.gallery.ui.collection

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.repo.GalleryRepository
import com.example.gallery.data.repo.MediaCollection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@Immutable
data class Hero(val item: MediaItem, val title: String, val highlights: Int, val favorite: Boolean)

@Immutable
data class CollectionUi(
    val title: String,
    val items: List<MediaItem>?,
    val hero: Hero?,
    val today: List<MediaItem>,
    val earlier: List<MediaItem>,
)

@HiltViewModel
class CollectionViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: GalleryRepository,
) : ViewModel() {

    val collection: MediaCollection = MediaCollection.parse(savedState.get<String>("key").orEmpty())

    val newestFirst = MutableStateFlow(true)

    val ui: StateFlow<CollectionUi> = combine(
        repo.title(collection),
        repo.items(collection),
        repo.favoriteIds,
        repo.likeIds,
        newestFirst,
    ) { title, items, favs, likes, newest ->
        val sorted = items?.let { if (newest) it else it.reversed() }
        val hero = items?.let { buildHero(it, favs, likes) }
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val (today, earlier) = sorted.orEmpty().partition { it.dateTaken >= startOfToday }
        CollectionUi(title, sorted, hero, today, earlier)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionUi("", null, null, emptyList(), emptyList()))

    /** "Best Of <month>": loved items of the most recent month, falling back to that month's newest shot. */
    private fun buildHero(items: List<MediaItem>, favs: Set<Long>, likes: Set<Long>): Hero? {
        val newest = items.firstOrNull() ?: return null
        val cal = Calendar.getInstance().apply { timeInMillis = newest.dateTaken }
        val month = cal.get(Calendar.MONTH)
        val year = cal.get(Calendar.YEAR)
        val inMonth = items.filter {
            val c = Calendar.getInstance().apply { timeInMillis = it.dateTaken }
            c.get(Calendar.MONTH) == month && c.get(Calendar.YEAR) == year
        }
        val loved = inMonth.filter { it.id in favs || it.id in likes }
        val highlights = loved.ifEmpty { inMonth }
        val pick = highlights.firstOrNull { !it.isVideo } ?: highlights.first()
        val monthName = SimpleDateFormat("MMMM", Locale.getDefault()).format(Date(newest.dateTaken))
        return Hero(pick, "Best Of $monthName", highlights.size, pick.id in favs)
    }

    fun toggleFavorite(item: MediaItem, favorite: Boolean) {
        viewModelScope.launch { repo.setFavorite(listOf(item.id), favorite) }
    }

    fun toggleSort() {
        newestFirst.value = !newestFirst.value
    }

    fun renameAlbum(name: String) {
        val c = collection as? MediaCollection.Album ?: return
        viewModelScope.launch { repo.renameAlbum(c.id, name) }
    }

    fun deleteAlbum() {
        val c = collection as? MediaCollection.Album ?: return
        viewModelScope.launch { repo.deleteAlbum(c.id) }
    }
}
