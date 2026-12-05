package com.example.data.repository

import com.example.data.local.BlurWallDao
import com.example.data.local.FavoriteEffectEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.WallpaperProjectEntity
import com.example.model.ExportResolution
import com.example.model.ImageQuality
import com.example.model.UserSettings
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow

class WallpaperRepository(
    private val dao: BlurWallDao,
    private val settingsDataStore: SettingsDataStore
) {
    val allProjects: Flow<List<WallpaperProjectEntity>> = dao.observeAllProjects()
    val recentProjects: Flow<List<WallpaperProjectEntity>> = dao.observeRecentProjects()
    val favoriteProjects: Flow<List<WallpaperProjectEntity>> = dao.observeFavoriteProjects()
    val savedProjects: Flow<List<WallpaperProjectEntity>> = dao.observeSavedProjects()
    val favoriteEffectIds: Flow<List<String>> = dao.observeFavoriteEffectIds()
    val userSettings: Flow<UserSettings> = settingsDataStore.settingsFlow

    suspend fun saveProject(project: WallpaperProjectEntity): Long =
        dao.insertProject(project)

    suspend fun getProjectById(id: Long): WallpaperProjectEntity? =
        dao.getProjectById(id)

    suspend fun setFavoriteProject(id: Long, isFavorite: Boolean) =
        dao.updateFavoriteStatus(id, isFavorite)

    suspend fun deleteProject(id: Long) =
        dao.deleteProjectById(id)

    suspend fun clearAllHistory() =
        dao.deleteAllProjects()

    suspend fun toggleFavoriteEffect(effectId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.deleteFavoriteEffect(effectId)
        } else {
            dao.insertFavoriteEffect(FavoriteEffectEntity(effectId = effectId))
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) = settingsDataStore.setThemeMode(mode)
    suspend fun setImageQuality(quality: ImageQuality) = settingsDataStore.setImageQuality(quality)
    suspend fun setExportResolution(resolution: ExportResolution) = settingsDataStore.setExportResolution(resolution)
    suspend fun setGpuAcceleration(enabled: Boolean) = settingsDataStore.setGpuAcceleration(enabled)
}
