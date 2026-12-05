package com.example.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class WallpaperTarget(val label: String) {
    HOME("Home Screen"),
    LOCK("Lock Screen"),
    BOTH("Home & Lock Screen")
}

sealed interface WallpaperApplyResult {
    data class Success(val message: String) : WallpaperApplyResult
    data class Error(val message: String) : WallpaperApplyResult
}

object WallpaperApplier {

    suspend fun applyWallpaper(
        context: Context,
        bitmap: Bitmap,
        target: WallpaperTarget
    ): WallpaperApplyResult = withContext(Dispatchers.IO) {
        try {
            val wm = WallpaperManager.getInstance(context)
            if (!wm.isWallpaperSupported) {
                return@withContext WallpaperApplyResult.Error("Wallpaper customization is not supported on this device profile.")
            }
            if (!wm.isSetWallpaperAllowed) {
                return@withContext WallpaperApplyResult.Error("System administrator or device policy restricts changing the wallpaper.")
            }

            val flags = when (target) {
                WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            }

            wm.setBitmap(bitmap, null, true, flags)
            WallpaperApplyResult.Success("Applied to ${target.label}")
        } catch (_: SecurityException) {
            WallpaperApplyResult.Error("Permission denied by device launcher to update wallpaper.")
        } catch (_: OutOfMemoryError) {
            WallpaperApplyResult.Error("Not enough memory to apply wallpaper. Lower export resolution in Settings.")
        } catch (e: Exception) {
            WallpaperApplyResult.Error("Failed to apply wallpaper: ${e.localizedMessage ?: "Unknown OS error"}")
        }
    }
}
