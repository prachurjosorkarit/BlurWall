package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ExportResolution
import com.example.model.ImageQuality
import com.example.model.UserSettings
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "blurwall_settings")

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val IMAGE_QUALITY = stringPreferencesKey("image_quality")
        val EXPORT_RESOLUTION = stringPreferencesKey("export_resolution")
        val GPU_ACCELERATION = booleanPreferencesKey("gpu_acceleration")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
            ?: AppThemeMode.AMOLED_DARK
        val quality = prefs[Keys.IMAGE_QUALITY]?.let { runCatching { ImageQuality.valueOf(it) }.getOrNull() }
            ?: ImageQuality.HIGH
        val resolution = prefs[Keys.EXPORT_RESOLUTION]?.let { runCatching { ExportResolution.valueOf(it) }.getOrNull() }
            ?: ExportResolution.QHD_1440P
        val gpu = prefs[Keys.GPU_ACCELERATION] ?: true
        UserSettings(
            themeMode = theme,
            imageQuality = quality,
            exportResolution = resolution,
            gpuAcceleration = gpu
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setImageQuality(quality: ImageQuality) {
        context.settingsDataStore.edit { it[Keys.IMAGE_QUALITY] = quality.name }
    }

    suspend fun setExportResolution(resolution: ExportResolution) {
        context.settingsDataStore.edit { it[Keys.EXPORT_RESOLUTION] = resolution.name }
    }

    suspend fun setGpuAcceleration(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.GPU_ACCELERATION] = enabled }
    }
}
