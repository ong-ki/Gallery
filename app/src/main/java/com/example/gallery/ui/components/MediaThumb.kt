package com.example.gallery.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import com.example.gallery.data.media.MediaItem

/** Thumbnail request shared by grids, cards and the viewer placeholder (same memory-cache key). */
@Composable
fun rememberThumbRequest(item: MediaItem?): ImageRequest? {
    val context = LocalContext.current
    return remember(item?.id, item?.dateTaken) {
        item?.let {
            ImageRequest.Builder(context)
                .data(it.uri)
                .size(THUMB_SIZE)
                .memoryCacheKey(thumbKey(it))
                .build()
        }
    }
}

fun thumbKey(item: MediaItem) = "thumb-${item.id}-${item.dateTaken}"

const val THUMB_SIZE = 512
