package com.example.gallery.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT mediaId FROM favorites")
    fun observeIds(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(items: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE mediaId IN (:ids)")
    suspend fun delete(ids: List<Long>)
}

@Dao
interface LikeDao {
    @Query("SELECT mediaId FROM likes")
    fun observeIds(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(items: List<LikeEntity>)

    @Query("DELETE FROM likes WHERE mediaId IN (:ids)")
    suspend fun delete(ids: List<Long>)
}

@Dao
interface TrashDao {
    @Query("SELECT * FROM trash ORDER BY trashedAt DESC")
    fun observeAll(): Flow<List<TrashEntity>>

    @Query("SELECT * FROM trash WHERE trashedAt < :before")
    suspend fun expired(before: Long): List<TrashEntity>

    @Query("SELECT * FROM trash")
    suspend fun all(): List<TrashEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(items: List<TrashEntity>)

    @Query("DELETE FROM trash WHERE mediaId IN (:ids)")
    suspend fun delete(ids: List<Long>)
}

@Dao
interface AlbumDao {
    @Query("SELECT * FROM albums ORDER BY createdAt DESC")
    fun observeAlbums(): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM album_items ORDER BY addedAt DESC")
    fun observeItems(): Flow<List<AlbumItemEntity>>

    @Insert
    suspend fun insertAlbum(album: AlbumEntity): Long

    @Query("UPDATE albums SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM albums WHERE id = :id")
    suspend fun deleteAlbum(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItems(items: List<AlbumItemEntity>)

    @Query("DELETE FROM album_items WHERE albumId = :albumId AND mediaId IN (:ids)")
    suspend fun removeItems(albumId: Long, ids: List<Long>)

    @Query("DELETE FROM album_items WHERE mediaId IN (:ids)")
    suspend fun removeMediaEverywhere(ids: List<Long>)
}
