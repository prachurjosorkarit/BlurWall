package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallpaper_projects")
data class WallpaperProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val originalImageUri: String,
    val editedImageUri: String,
    val effectId: String,
    val effectName: String,
    val blurMode: String,
    val blurIntensity: Float,
    val createdAt: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val exportResolution: String,
    val isSavedToGallery: Boolean = false
)

@Entity(tableName = "favorite_effects")
data class FavoriteEffectEntity(
    @PrimaryKey val effectId: String,
    val addedAt: Long = System.currentTimeMillis()
)
