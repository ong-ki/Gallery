package com.example.gallery.data.repo

import android.net.Uri

/** Identifies a list of media. Encoded to a string so it can travel through navigation routes. */
sealed interface MediaCollection {
    val key: String

    data object All : MediaCollection { override val key = "all" }
    data object Likes : MediaCollection { override val key = "like" }
    data object Favorites : MediaCollection { override val key = "fav" }
    data object Videos : MediaCollection { override val key = "video" }
    data object Camera : MediaCollection { override val key = "camera" }
    data object Trash : MediaCollection { override val key = "trash" }
    /** A temporary list (e.g. search results) held by the repository. */
    data object Adhoc : MediaCollection { override val key = "adhoc" }
    data class Bucket(val id: Long) : MediaCollection { override val key = "bucket:$id" }
    data class Album(val id: Long) : MediaCollection { override val key = "album:$id" }

    companion object {
        fun parse(raw: String): MediaCollection {
            val key = Uri.decode(raw)
            return when {
                key == All.key -> All
                key == Likes.key -> Likes
                key == Favorites.key -> Favorites
                key == Videos.key -> Videos
                key == Camera.key -> Camera
                key == Trash.key -> Trash
                key == Adhoc.key -> Adhoc
                key.startsWith("bucket:") -> Bucket(key.removePrefix("bucket:").toLongOrNull() ?: 0L)
                key.startsWith("album:") -> Album(key.removePrefix("album:").toLongOrNull() ?: 0L)
                else -> All
            }
        }
    }
}
