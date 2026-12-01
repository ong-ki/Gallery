package com.example.gallery.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaStoreSource @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val resolver: ContentResolver get() = context.contentResolver

    fun query(): List<MediaItem> {
        val collection = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }
        val pathColumn = if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH else COL_DATA
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            COL_DATE_TAKEN,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            COL_DURATION,
            COL_WIDTH,
            COL_HEIGHT,
            COL_BUCKET_ID,
            COL_BUCKET_NAME,
            MediaStore.Files.FileColumns.SIZE,
            pathColumn,
        )
        val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?)"
        val args = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
        )
        val out = ArrayList<MediaItem>()
        try {
            resolver.query(
                collection, projection, selection, args,
                "${MediaStore.Files.FileColumns.DATE_ADDED} DESC",
            )?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val iName = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val iMime = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                val iType = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val iTaken = c.getColumnIndexOrThrow(COL_DATE_TAKEN)
                val iAdded = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED)
                val iMod = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val iDur = c.getColumnIndexOrThrow(COL_DURATION)
                val iW = c.getColumnIndexOrThrow(COL_WIDTH)
                val iH = c.getColumnIndexOrThrow(COL_HEIGHT)
                val iBid = c.getColumnIndexOrThrow(COL_BUCKET_ID)
                val iBname = c.getColumnIndexOrThrow(COL_BUCKET_NAME)
                val iSize = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val iPath = c.getColumnIndexOrThrow(pathColumn)
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val isVideo = c.getInt(iType) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                    val base = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val taken = c.getLong(iTaken).takeIf { it > 0 }
                        ?: c.getLong(iAdded).takeIf { it > 0 }?.times(1000)
                        ?: (c.getLong(iMod) * 1000)
                    val bucketName = c.getString(iBname) ?: ""
                    out += MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(base, id),
                        name = c.getString(iName) ?: "",
                        mimeType = c.getString(iMime) ?: if (isVideo) "video/*" else "image/*",
                        isVideo = isVideo,
                        dateTaken = taken,
                        durationMs = if (isVideo) c.getLong(iDur) else 0L,
                        width = c.getInt(iW),
                        height = c.getInt(iH),
                        bucketId = c.getLong(iBid),
                        bucketName = bucketName.ifBlank { "Internal" },
                        path = c.getString(iPath) ?: "",
                        size = c.getLong(iSize),
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        }
        out.sortByDescending { it.dateTaken }
        return out
    }

    /** Emits whenever images or videos change on the device. */
    fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer)
        resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }

    private companion object {
        const val COL_DATE_TAKEN = "datetaken"
        const val COL_DURATION = "duration"
        const val COL_WIDTH = "width"
        const val COL_HEIGHT = "height"
        const val COL_BUCKET_ID = "bucket_id"
        const val COL_BUCKET_NAME = "bucket_display_name"
        const val COL_DATA = "_data"
    }
}
