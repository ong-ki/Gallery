package com.example.gallery.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        LikeEntity::class,
        TrashEntity::class,
        AlbumEntity::class,
        AlbumItemEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class GalleryDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun likeDao(): LikeDao
    abstract fun trashDao(): TrashDao
    abstract fun albumDao(): AlbumDao
}
