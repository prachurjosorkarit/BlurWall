package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BlurWallDao {
    @Query("SELECT * FROM wallpaper_projects ORDER BY createdAt DESC")
    fun observeAllProjects(): Flow<List<WallpaperProjectEntity>>

    @Query("SELECT * FROM wallpaper_projects ORDER BY createdAt DESC LIMIT 12")
    fun observeRecentProjects(): Flow<List<WallpaperProjectEntity>>

    @Query("SELECT * FROM wallpaper_projects WHERE isFavorite = 1 ORDER BY createdAt DESC")
    fun observeFavoriteProjects(): Flow<List<WallpaperProjectEntity>>

    @Query("SELECT * FROM wallpaper_projects WHERE isSavedToGallery = 1 ORDER BY createdAt DESC")
    fun observeSavedProjects(): Flow<List<WallpaperProjectEntity>>

    @Query("SELECT * FROM wallpaper_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: Long): WallpaperProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: WallpaperProjectEntity): Long

    @Query("UPDATE wallpaper_projects SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavoriteStatus(id: Long, isFavorite: Boolean)

    @Query("DELETE FROM wallpaper_projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long)

    @Query("DELETE FROM wallpaper_projects")
    suspend fun deleteAllProjects()

    @Query("SELECT effectId FROM favorite_effects ORDER BY addedAt DESC")
    fun observeFavoriteEffectIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoriteEffect(entity: FavoriteEffectEntity)

    @Query("DELETE FROM favorite_effects WHERE effectId = :effectId")
    suspend fun deleteFavoriteEffect(effectId: String)
}
