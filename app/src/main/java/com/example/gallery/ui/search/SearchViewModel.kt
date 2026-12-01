package com.example.gallery.ui.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.repo.GalleryRepository
import com.example.gallery.data.repo.MediaCollection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

enum class SearchField(val label: String) { ALL("All"), NAME("Name"), DATE("Date"), ALBUM("Album") }

enum class DateRange(val label: String) {
    ANY("Any time"), TODAY("Today"), WEEK("Last 7 days"), MONTH("This month"), YEAR("This year")
}

@Immutable
data class AlbumOption(val collection: MediaCollection, val label: String)

@Immutable
data class SearchFilters(
    val field: SearchField = SearchField.ALL,
    val range: DateRange = DateRange.ANY,
    val album: MediaCollection? = null,
)

@Immutable
data class SearchResults(val active: Boolean, val items: List<MediaItem>?)

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repo: GalleryRepository,
) : ViewModel() {

    val query = MutableStateFlow("")
    val filters = MutableStateFlow(SearchFilters())

    private val dateText = ConcurrentHashMap<Long, String>()

    val albumOptions: StateFlow<List<AlbumOption>> =
        combine(repo.albumSummaries, repo.buckets) { albums, buckets ->
            albums.map { AlbumOption(MediaCollection.Album(it.album.id), it.album.name) } +
                buckets.map { AlbumOption(MediaCollection.Bucket(it.id), it.name) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val albumNames: StateFlow<Map<Long, String>> =
        repo.albums.map { albums -> albums.associate { it.id to it.name } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val results: StateFlow<SearchResults> = combine(
        repo.visibleMedia,
        repo.albumMembership,
        filters,
        query.debounce(150),
        albumNames,
    ) { media, membership, f, q, names ->
        val text = q.trim().lowercase(Locale.getDefault())
        val active = text.isNotEmpty() || f.range != DateRange.ANY || f.album != null
        if (media == null) return@combine SearchResults(active, null)
        if (!active) return@combine SearchResults(false, emptyList())
        val start = rangeStart(f.range)
        val filtered = media.filter { item ->
            if (start != null && item.dateTaken < start) return@filter false
            when (val a = f.album) {
                is MediaCollection.Bucket -> if (item.bucketId != a.id) return@filter false
                is MediaCollection.Album -> if (membership[item.id]?.contains(a.id) != true) return@filter false
                else -> Unit
            }
            if (text.isEmpty()) return@filter true
            val customAlbums = membership[item.id].orEmpty().mapNotNull { names[it] }
            when (f.field) {
                SearchField.NAME -> item.name.lowercase().contains(text)
                SearchField.DATE -> dateString(item).contains(text)
                SearchField.ALBUM -> item.bucketName.lowercase().contains(text) ||
                    customAlbums.any { it.lowercase().contains(text) }
                SearchField.ALL -> item.name.lowercase().contains(text) ||
                    dateString(item).contains(text) ||
                    item.bucketName.lowercase().contains(text) ||
                    customAlbums.any { it.lowercase().contains(text) }
            }
        }
        SearchResults(true, filtered)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults(false, null))

    fun setQuery(value: String) {
        query.value = value
    }

    fun setField(field: SearchField) {
        filters.value = filters.value.copy(field = field)
    }

    fun setRange(range: DateRange) {
        filters.value = filters.value.copy(range = range)
    }

    fun setAlbum(album: MediaCollection?) {
        filters.value = filters.value.copy(album = album)
    }

    fun prepareViewer(items: List<MediaItem>) {
        repo.setAdhoc(items.map { it.id })
    }

    /** All the ways a date can be typed: "1 december 2026", "dec 2026", "2026-12-01", "tuesday". */
    private fun dateString(item: MediaItem): String = dateText.getOrPut(item.id) {
        val d = Date(item.dateTaken)
        val locale = Locale.getDefault()
        listOf("d MMMM yyyy", "d MMM yyyy", "MMM yyyy", "yyyy-MM-dd", "dd/MM/yyyy", "EEEE")
            .joinToString(" | ") { SimpleDateFormat(it, locale).format(d) }
            .lowercase(locale)
    }

    private fun rangeStart(range: DateRange): Long? {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        return when (range) {
            DateRange.ANY -> null
            DateRange.TODAY -> cal.timeInMillis
            DateRange.WEEK -> cal.apply { add(Calendar.DAY_OF_YEAR, -6) }.timeInMillis
            DateRange.MONTH -> cal.apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
            DateRange.YEAR -> cal.apply { set(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
        }
    }
}
