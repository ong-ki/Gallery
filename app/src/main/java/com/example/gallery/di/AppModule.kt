package com.example.gallery.di

import android.content.Context
import androidx.room.Room
import com.example.gallery.data.db.GalleryDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): GalleryDatabase =
        Room.databaseBuilder(context, GalleryDatabase::class.java, "gallery.db").build()

    @Provides fun favoriteDao(db: GalleryDatabase) = db.favoriteDao()
    @Provides fun likeDao(db: GalleryDatabase) = db.likeDao()
    @Provides fun trashDao(db: GalleryDatabase) = db.trashDao()
    @Provides fun albumDao(db: GalleryDatabase) = db.albumDao()

    @Provides
    @Singleton
    @AppScope
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
