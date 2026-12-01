package com.example.gallery.data.media

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val isVideo: Boolean,
    val dateTaken: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bucketId: Long,
    val bucketName: String,
    val path: String,
    val size: Long,
) {
    val aspectRatio: Float
        get() = if (width > 0 && height > 0) width.toFloat() / height else 1f

    val isCamera: Boolean
        get() = bucketName.equals("Camera", ignoreCase = true) ||
            path.contains("DCIM/Camera", ignoreCase = true)
}

@Immutable
data class Bucket(
    val id: Long,
    val name: String,
    val cover: MediaItem,
    val count: Int,
)
