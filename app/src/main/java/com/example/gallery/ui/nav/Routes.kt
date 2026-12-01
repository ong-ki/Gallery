package com.example.gallery.ui.nav

import android.net.Uri
import com.example.gallery.data.repo.MediaCollection

object Routes {
    const val HOME = "home"
    const val GALLERY = "gallery"
    const val TRASH = "trash"
    const val SHARE = "share"
    const val SEARCH = "search"
    const val COLLECTION = "collection/{key}"
    const val VIEWER = "viewer/{key}/{id}"
    const val PICKER = "picker/{albumId}"

    val tabs = listOf(HOME, GALLERY, TRASH, SHARE)

    fun collection(c: MediaCollection) = "collection/${Uri.encode(c.key)}"
    fun viewer(c: MediaCollection, id: Long) = "viewer/${Uri.encode(c.key)}/$id"
    fun picker(albumId: Long) = "picker/$albumId"
}
