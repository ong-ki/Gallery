package com.example.gallery.ui.components

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.example.gallery.data.media.MediaItem
import com.example.gallery.data.video.Fmp4Index
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val durationCache = ConcurrentHashMap<Long, Long>()

/** MediaStore sometimes reports 0 for video duration; read it from the file in that case. */
@Composable
fun rememberVideoDuration(item: MediaItem): Long {
    if (item.durationMs > 0) return item.durationMs
    val context = LocalContext.current
    val value by produceState(initialValue = durationCache[item.id] ?: 0L, item.id) {
        if (value == 0L) value = withContext(Dispatchers.IO) { readDuration(context, item) }
    }
    return value
}

private fun readDuration(context: Context, item: MediaItem): Long {
    durationCache[item.id]?.let { return it }
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, item.uri)
        val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.takeIf { it > 0 }
            ?: (Fmp4Index.scan(context, item.uri)?.durationUs?.div(1000) ?: 0L)
        durationCache[item.id] = ms
        ms
    } catch (_: RuntimeException) {
        0L
    } finally {
        retriever.release()
    }
}
