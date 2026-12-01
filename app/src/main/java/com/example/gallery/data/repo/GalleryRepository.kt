package com.example.gallery.data.repo

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.gallery.data.db.AlbumDao
import com.example.gallery.data.db.AlbumEntity
import com.example.gallery.data.db.AlbumItemEntity
import com.example.gallery.data.db.FavoriteDao
import com.example.gallery.data.db.FavoriteEntity
import com.example.gallery.data.db.LikeDao
import com.example.gallery.data.db.LikeEntity
import com.example.gallery.data.db.TrashDao
import com.example.gallery.data.db.TrashEntity
import com.example.gallery.data.media.Bucket
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.media.MediaStoreSource
import com.example.gallery.di.AppScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed interface DeleteOutcome {
    data object Done : DeleteOutcome
    data class NeedsConsent(val intentSender: IntentSender, val ids: List<Long>) : DeleteOutcome
}

data class TrashedMedia(val item: MediaItem, val trashedAt: Long) {
    val daysLeft: Int
        get() {
            val elapsed = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - trashedAt).toInt()
            return (GalleryRepository.TRASH_DAYS - elapsed).coerceAtLeast(0)
        }
}

@OptIn(FlowPreview::class)
@Singleton
class GalleryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val source: MediaStoreSource,
    private val favoriteDao: FavoriteDao,
    private val likeDao: LikeDao,
    private val trashDao: TrashDao,
    private val albumDao: AlbumDao,
    @AppScope private val scope: CoroutineScope,
) {
    private val reloadSignal = MutableSharedFlow<Unit>(
        replay = 1, extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST,
    ).also { it.tryEmit(Unit) }

    /** Every image/video on the device, newest first. `null` while the first load is running. */
    val allMedia: StateFlow<List<MediaItem>?> =
        merge(reloadSignal, source.changes().debounce(350))
            .conflate()
            .map { withContext(Dispatchers.IO) { source.query() } }
            .stateIn(scope, SharingStarted.Eagerly, null)

    val favoriteIds: StateFlow<Set<Long>> = favoriteDao.observeIds().map { it.toSet() }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    val likeIds: StateFlow<Set<Long>> = likeDao.observeIds().map { it.toSet() }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    private val trashRows: StateFlow<List<TrashEntity>> = trashDao.observeAll()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val albums: StateFlow<List<AlbumEntity>> = albumDao.observeAlbums()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val albumItems: StateFlow<List<AlbumItemEntity>> = albumDao.observeItems()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val adhocIds = MutableStateFlow<List<Long>>(emptyList())

    /** Media that is not in the app trash. */
    val visibleMedia: StateFlow<List<MediaItem>?> =
        combine(allMedia, trashRows) { media, trash ->
            if (media == null) null else {
                val trashed = trash.mapTo(HashSet()) { it.mediaId }
                if (trashed.isEmpty()) media else media.filterNot { it.id in trashed }
            }
        }.stateIn(scope, SharingStarted.Eagerly, null)

    val trash: StateFlow<List<TrashedMedia>?> =
        combine(allMedia, trashRows) { media, rows ->
            if (media == null) null else {
                val byId = media.associateBy { it.id }
                rows.mapNotNull { row -> byId[row.mediaId]?.let { TrashedMedia(it, row.trashedAt) } }
            }
        }.stateIn(scope, SharingStarted.Eagerly, null)

    val buckets: Flow<List<Bucket>> = visibleMedia.map { media ->
        media.orEmpty().groupBy { it.bucketId }.map { (id, items) ->
            Bucket(id, items.first().bucketName, items.first(), items.size)
        }.sortedByDescending { it.count }
    }

    data class AlbumSummary(val album: AlbumEntity, val cover: MediaItem?, val count: Int)

    val albumSummaries: Flow<List<AlbumSummary>> =
        combine(albums, albumItems, visibleMedia) { albums, items, media ->
            val byId = media.orEmpty().associateBy { it.id }
            val grouped = items.groupBy { it.albumId }
            albums.map { album ->
                val present = grouped[album.id].orEmpty().mapNotNull { byId[it.mediaId] }
                AlbumSummary(album, present.maxByOrNull { it.dateTaken }, present.size)
            }
        }

    /** mediaId -> ids of the custom albums containing it. */
    val albumMembership: Flow<Map<Long, Set<Long>>> = albumItems.map { items ->
        items.groupBy({ it.mediaId }, { it.albumId }).mapValues { it.value.toSet() }
    }

    fun reload() {
        reloadSignal.tryEmit(Unit)
    }

    fun items(collection: MediaCollection): Flow<List<MediaItem>?> = when (collection) {
        MediaCollection.All -> visibleMedia
        MediaCollection.Videos -> visibleMedia.map { m -> m?.filter { it.isVideo } }
        MediaCollection.Camera -> visibleMedia.map { m -> m?.filter { it.isCamera } }
        is MediaCollection.Bucket -> visibleMedia.map { m -> m?.filter { it.bucketId == collection.id } }
        MediaCollection.Likes -> combine(visibleMedia, likeIds) { m, ids -> m?.filter { it.id in ids } }
        MediaCollection.Favorites -> combine(visibleMedia, favoriteIds) { m, ids -> m?.filter { it.id in ids } }
        is MediaCollection.Album -> combine(visibleMedia, albumItems) { m, items ->
            val ids = items.asSequence().filter { it.albumId == collection.id }.mapTo(HashSet()) { it.mediaId }
            m?.filter { it.id in ids }
        }
        MediaCollection.Trash -> trash.map { t -> t?.map { it.item } }
        MediaCollection.Adhoc -> combine(visibleMedia, adhocIds) { m, ids ->
            if (m == null) null else {
                val byId = m.associateBy { it.id }
                ids.mapNotNull { byId[it] }
            }
        }
    }

    fun title(collection: MediaCollection): Flow<String> = when (collection) {
        MediaCollection.All -> constant("All photos")
        MediaCollection.Likes -> constant("Like")
        MediaCollection.Favorites -> constant("Favorite")
        MediaCollection.Videos -> constant("Videos")
        MediaCollection.Camera -> constant("Camera")
        MediaCollection.Trash -> constant("Trash")
        MediaCollection.Adhoc -> constant("Results")
        is MediaCollection.Bucket -> visibleMedia.map { m ->
            m?.firstOrNull { it.bucketId == collection.id }?.bucketName ?: "Album"
        }
        is MediaCollection.Album -> albums.map { a -> a.firstOrNull { it.id == collection.id }?.name ?: "Album" }
    }

    private fun constant(value: String): Flow<String> = MutableStateFlow(value)

    fun setAdhoc(ids: List<Long>) {
        adhocIds.value = ids
    }

    // ---- Likes / favorites ----

    suspend fun setFavorite(ids: Collection<Long>, favorite: Boolean) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        if (favorite) favoriteDao.insert(ids.map { FavoriteEntity(it, now) }) else favoriteDao.delete(ids.toList())
    }

    suspend fun setLiked(ids: Collection<Long>, liked: Boolean) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        if (liked) likeDao.insert(ids.map { LikeEntity(it, now) }) else likeDao.delete(ids.toList())
    }

    // ---- Trash ----

    suspend fun moveToTrash(items: Collection<MediaItem>) {
        if (items.isEmpty()) return
        val now = System.currentTimeMillis()
        trashDao.insert(items.map { TrashEntity(it.id, it.uri.toString(), now) })
    }

    suspend fun restore(ids: Collection<Long>) {
        if (ids.isNotEmpty()) trashDao.delete(ids.toList())
    }

    suspend fun expiredTrashIds(): List<Long> =
        trashDao.expired(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(TRASH_DAYS.toLong())).map { it.mediaId }

    suspend fun allTrashIds(): List<Long> = trashDao.all().map { it.mediaId }

    /**
     * Permanently deletes media from the device. On Android 11+ the system must confirm,
     * so an [IntentSender] is returned that the UI launches; call [onDeleteConfirmed] afterwards.
     */
    suspend fun deletePermanently(ids: Collection<Long>): DeleteOutcome = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext DeleteOutcome.Done
        val known = allMedia.value.orEmpty().associateBy { it.id }
        val trashUris = trashDao.all().associate { it.mediaId to Uri.parse(it.uri) }
        val targets = ids.mapNotNull { id -> (known[id]?.uri ?: trashUris[id])?.let { id to it } }
        if (targets.isEmpty()) {
            cleanupRows(ids.toList())
            return@withContext DeleteOutcome.Done
        }
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= 30) {
            val sender = MediaStore.createDeleteRequest(resolver, targets.map { it.second }).intentSender
            return@withContext DeleteOutcome.NeedsConsent(sender, targets.map { it.first })
        }
        val deleted = ArrayList<Long>()
        for ((id, uri) in targets) {
            try {
                resolver.delete(uri, null, null)
                deleted += id
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= 29 && e is RecoverableSecurityException) {
                    cleanupRows(deleted)
                    return@withContext DeleteOutcome.NeedsConsent(e.userAction.actionIntent.intentSender, listOf(id))
                }
            }
        }
        cleanupRows(deleted)
        reload()
        DeleteOutcome.Done
    }

    /** Deletes without UI. Only succeeds where the platform permits silent deletes (Android 10 and lower). */
    suspend fun deleteSilently(ids: Collection<Long>): Int = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= 30 || ids.isEmpty()) return@withContext 0
        val trashUris = trashDao.all().associate { it.mediaId to Uri.parse(it.uri) }
        val deleted = ArrayList<Long>()
        for (id in ids) {
            val uri = trashUris[id] ?: continue
            try {
                context.contentResolver.delete(uri, null, null)
                deleted += id
            } catch (_: SecurityException) {
            }
        }
        cleanupRows(deleted)
        deleted.size
    }

    suspend fun onDeleteConfirmed(ids: List<Long>) {
        cleanupRows(ids)
        reload()
    }

    private suspend fun cleanupRows(ids: List<Long>) {
        if (ids.isEmpty()) return
        trashDao.delete(ids)
        favoriteDao.delete(ids)
        likeDao.delete(ids)
        albumDao.removeMediaEverywhere(ids)
    }

    // ---- Albums ----

    suspend fun createAlbum(name: String, initial: Collection<Long> = emptyList()): Long {
        val id = albumDao.insertAlbum(AlbumEntity(name = name.trim(), createdAt = System.currentTimeMillis()))
        addToAlbum(id, initial)
        return id
    }

    suspend fun renameAlbum(id: Long, name: String) = albumDao.rename(id, name.trim())

    suspend fun deleteAlbum(id: Long) = albumDao.deleteAlbum(id)

    suspend fun addToAlbum(albumId: Long, ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        albumDao.insertItems(ids.map { AlbumItemEntity(albumId, it, now) })
    }

    suspend fun removeFromAlbum(albumId: Long, ids: Collection<Long>) {
        if (ids.isNotEmpty()) albumDao.removeItems(albumId, ids.toList())
    }

    companion object {
        const val TRASH_DAYS = 30
    }
}
