package com.example.processing

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.DrawableRes
import androidx.exifinterface.media.ExifInterface
import com.example.model.ExportResolution
import com.example.model.ImageQuality
import com.example.model.ProceduralWallpaperStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream

sealed interface ImageLoadResult {
    data class Success(
        val bitmap: Bitmap,
        val displayName: String,
        val sourceUri: String,
        val originalWidth: Int,
        val originalHeight: Int,
        val localWorkingPath: String? = null
    ) : ImageLoadResult

    data class Error(val message: String) : ImageLoadResult
}

sealed interface SaveImageResult {
    data class Success(
        val internalFileUri: String,
        val galleryUri: String?,
        val exportedToSystemGallery: Boolean,
        val message: String
    ) : SaveImageResult

    data class Error(val message: String) : SaveImageResult
}

object BitmapLoader {

    fun recommendedPreviewMaxEdge(context: Context): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        return when {
            am?.isLowRamDevice == true || totalGb <= 2.2f -> 760
            totalGb <= 3.5f -> 920
            else -> 1120
        }
    }

    fun recommendedExportMaxEdge(context: Context, requested: ExportResolution): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        val ramCap = when {
            am?.isLowRamDevice == true || totalGb <= 2.2f -> 2400
            totalGb <= 3.5f -> 3200
            else -> 4096
        }
        return minOf(requested.maxLongEdgePx, ramCap)
    }

    suspend fun loadUriSafely(
        context: Context,
        uri: Uri,
        maxEdgePx: Int = recommendedPreviewMaxEdge(context)
    ): ImageLoadResult = withContext(Dispatchers.IO) {
        try {
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            if (mimeType != null && mimeType != "*/*" && !mimeType.startsWith("image/")) {
                return@withContext ImageLoadResult.Error("Unsupported file format ($mimeType). Please pick a JPEG, PNG, or WebP photo.")
            }

            // Resolve to a local readable file (single stream copy for content:// URIs prevents expired grants & single-use stream failures)
            val workingFile = resolveWorkingImageFile(context, uri)
                ?: return@withContext ImageLoadResult.Error("Unable to open selected image. The file may have been moved or removed.")

            if (!workingFile.exists() || workingFile.length() <= 0L) {
                return@withContext ImageLoadResult.Error("Invalid or empty image file.")
            }

            // 1. Bounds pass (decodeFile returns null when inJustDecodeBounds = true — check outWidth/outHeight instead)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(workingFile.absolutePath, bounds)

            var originalWidth = bounds.outWidth
            var originalHeight = bounds.outHeight

            val scaledBitmap: Bitmap = if (originalWidth > 0 && originalHeight > 0) {
                // 2. EXIF orientation
                val orientation = runCatching {
                    ExifInterface(workingFile.absolutePath).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                // 3. Memory-safe inSampleSize decode
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(originalWidth, originalHeight, maxEdgePx)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = BitmapFactory.decodeFile(workingFile.absolutePath, decodeOpts)
                    ?: return@withContext ImageLoadResult.Error("Failed to decode image bitmap.")

                val rotated = applyExifOrientation(decoded, orientation)
                if (rotated !== decoded) decoded.recycle()

                val scaled = downscaleIfNeeded(rotated, maxEdgePx)
                if (scaled !== rotated) rotated.recycle()
                scaled
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // Fallback for HEIF/HEIC/AVIF or container formats decoded via ImageDecoder on Android 9+
                var decodedW = 0
                var decodedH = 0
                val source = ImageDecoder.createSource(workingFile)
                val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decodedW = info.size.width
                    decodedH = info.size.height
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val sample = calculateInSampleSize(decodedW, decodedH, maxEdgePx)
                    if (sample > 1) {
                        decoder.setTargetSampleSize(sample)
                    }
                }
                if (decodedW <= 0 || decodedH <= 0) {
                    return@withContext ImageLoadResult.Error("Invalid or corrupted image file.")
                }
                originalWidth = decodedW
                originalHeight = decodedH
                val scaled = downscaleIfNeeded(decoded, maxEdgePx)
                if (scaled !== decoded) decoded.recycle()
                scaled
            } else {
                return@withContext ImageLoadResult.Error("Invalid or corrupted image file.")
            }

            val fileName = resolveDisplayName(context, uri)
            ImageLoadResult.Success(
                bitmap = scaledBitmap,
                displayName = fileName,
                sourceUri = uri.toString(),
                originalWidth = originalWidth,
                originalHeight = originalHeight,
                localWorkingPath = workingFile.absolutePath
            )
        } catch (_: OutOfMemoryError) {
            System.gc()
            ImageLoadResult.Error("Device memory is low for this image size. Try lowering Export Resolution in Settings.")
        } catch (_: SecurityException) {
            ImageLoadResult.Error("Storage access expired for this photo. Please re-select it using Pick Photo.")
        } catch (_: FileNotFoundException) {
            ImageLoadResult.Error("Unable to open selected image. The file may have been moved or removed.")
        } catch (e: Exception) {
            ImageLoadResult.Error("Could not load image: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    private fun resolveWorkingImageFile(context: Context, uri: Uri): File? {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val file = uri.path?.let { File(it) }
            return file?.takeIf { it.exists() && it.isFile && it.canRead() }
        }

        val targetFile = File(context.cacheDir, "active_source_photo")
        val tempFile = File(context.cacheDir, "active_source_photo.tmp")

        val copied = runCatching {
            val stream = context.contentResolver.openInputStream(uri)
            if (stream != null) {
                stream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                true
            } else {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).use { input ->
                        FileOutputStream(tempFile).use { output ->
                            input.copyTo(output, bufferSize = 16 * 1024)
                        }
                    }
                    true
                } ?: false
            }
        }.getOrElse { err ->
            tempFile.delete()
            if (err is SecurityException || err is FileNotFoundException) throw err
            false
        }

        if (!copied || !tempFile.exists() || tempFile.length() <= 0L) {
            tempFile.delete()
            return null
        }

        if (targetFile.exists()) targetFile.delete()
        return if (tempFile.renameTo(targetFile)) targetFile else tempFile
    }

    suspend fun loadDrawableSafely(
        context: Context,
        @DrawableRes resId: Int,
        displayName: String,
        sourceId: String,
        maxEdgePx: Int = recommendedPreviewMaxEdge(context)
    ): ImageLoadResult = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxEdgePx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeResource(context.resources, resId, opts)
                ?: return@withContext ImageLoadResult.Error("Unable to load curated wallpaper asset.")
            val scaled = downscaleIfNeeded(decoded, maxEdgePx)
            if (scaled !== decoded) decoded.recycle()
            ImageLoadResult.Success(
                bitmap = scaled,
                displayName = displayName,
                sourceUri = sourceId,
                originalWidth = bounds.outWidth,
                originalHeight = bounds.outHeight
            )
        } catch (_: OutOfMemoryError) {
            ImageLoadResult.Error("Insufficient memory to load wallpaper.")
        } catch (e: Exception) {
            ImageLoadResult.Error("Error loading wallpaper: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    suspend fun generateProceduralWallpaper(
        style: ProceduralWallpaperStyle,
        width: Int = 1080,
        height: Int = 2160
    ): Bitmap = withContext(Dispatchers.Default) {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()

        when (style) {
            ProceduralWallpaperStyle.IOS_MESH_CYAN_BLUE -> {
                canvas.drawColor(Color.rgb(4, 10, 24))
                drawGlowOrb(canvas, w * 0.25f, h * 0.26f, w * 0.72f, Color.argb(230, 0, 217, 255))
                drawGlowOrb(canvas, w * 0.82f, h * 0.45f, w * 0.76f, Color.argb(220, 22, 119, 255))
                drawGlowOrb(canvas, w * 0.40f, h * 0.78f, w * 0.78f, Color.argb(200, 14, 165, 233))
            }
            ProceduralWallpaperStyle.LIQUID_GLASS_ORBS -> {
                paint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(Color.rgb(3, 6, 16), Color.rgb(10, 24, 52), Color.rgb(3, 8, 20)),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
                drawGlowOrb(canvas, w * 0.65f, h * 0.30f, w * 0.56f, Color.argb(220, 0, 217, 255))
                drawGlowOrb(canvas, w * 0.32f, h * 0.55f, w * 0.62f, Color.argb(210, 56, 189, 248))
                drawGlowOrb(canvas, w * 0.70f, h * 0.74f, w * 0.48f, Color.argb(180, 37, 99, 235))
            }
            ProceduralWallpaperStyle.MINIMAL_HORIZON_DUSK -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.rgb(2, 6, 23),
                        Color.rgb(15, 23, 42),
                        Color.rgb(30, 58, 138),
                        Color.rgb(56, 189, 248),
                        Color.rgb(9, 14, 28)
                    ),
                    floatArrayOf(0f, 0.38f, 0.56f, 0.63f, 0.92f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            ProceduralWallpaperStyle.DARK_CARBON_SILK -> {
                canvas.drawColor(Color.rgb(5, 5, 8))
                drawGlowOrb(canvas, w * 0.85f, h * 0.20f, w * 0.65f, Color.argb(115, 22, 119, 255))
                drawGlowOrb(canvas, w * 0.15f, h * 0.75f, w * 0.70f, Color.argb(95, 0, 217, 255))
            }
            ProceduralWallpaperStyle.PREMIUM_AURORA_SILK -> {
                canvas.drawColor(Color.rgb(2, 5, 14))
                drawGlowOrb(canvas, w * 0.50f, h * 0.22f, w * 0.85f, Color.argb(220, 0, 217, 255))
                drawGlowOrb(canvas, w * 0.20f, h * 0.52f, w * 0.68f, Color.argb(190, 99, 102, 241))
                drawGlowOrb(canvas, w * 0.80f, h * 0.72f, w * 0.74f, Color.argb(200, 6, 182, 212))
            }
            ProceduralWallpaperStyle.GRADIENT_COBALT_WAVE -> {
                paint.shader = LinearGradient(
                    0f, 0f, w * 0.4f, h,
                    intArrayOf(
                        Color.rgb(0, 217, 255),
                        Color.rgb(22, 119, 255),
                        Color.rgb(17, 24, 39),
                        Color.rgb(0, 0, 0)
                    ),
                    floatArrayOf(0f, 0.36f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            ProceduralWallpaperStyle.GLASS_PRISM_STACK -> {
                paint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(Color.rgb(12, 20, 38), Color.rgb(18, 38, 72), Color.rgb(6, 12, 24)),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
                val panePaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0..4) {
                    val top = h * (0.14f + i * 0.14f)
                    panePaint.color = Color.argb(38 + i * 8, 125, 211, 252)
                    canvas.drawRoundRect(w * 0.12f, top, w * 0.88f, top + h * 0.18f, 56f, 56f, panePaint)
                }
            }
            ProceduralWallpaperStyle.DARK_ECLIPSE_RING -> {
                canvas.drawColor(Color.BLACK)
                drawGlowOrb(canvas, w * 0.5f, h * 0.44f, w * 0.42f, Color.argb(255, 0, 217, 255))
                drawGlowOrb(canvas, w * 0.5f, h * 0.44f, w * 0.36f, Color.argb(255, 22, 119, 255))
                val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
                canvas.drawCircle(w * 0.5f, h * 0.44f, w * 0.24f, corePaint)
            }
        }
        bitmap
    }

    private fun drawGlowOrb(canvas: Canvas, cx: Float, cy: Float, radius: Float, centerColor: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(centerColor, Color.argb(60, Color.red(centerColor), Color.green(centerColor), Color.blue(centerColor)), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    suspend fun saveEditedWallpaper(
        context: Context,
        bitmap: Bitmap,
        title: String,
        quality: ImageQuality
    ): SaveImageResult = withContext(Dispatchers.IO) {
        try {
            val safeName = title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "BlurWall" }
            val timestamp = System.currentTimeMillis()
            val isLossless = quality == ImageQuality.LOSSLESS
            val ext = if (isLossless) "png" else "jpg"
            val mimeType = if (isLossless) "image/png" else "image/jpeg"
            val format = if (isLossless) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val fileName = "BlurWall_${safeName}_${timestamp}.$ext"

            // Always save internal project file for Room history & instant reload
            val dir = File(context.filesDir, "edited_wallpapers").apply { mkdirs() }
            val internalFile = File(dir, fileName)
            FileOutputStream(internalFile).use { fos ->
                if (!bitmap.compress(format, quality.jpegQuality, fos)) {
                    return@withContext SaveImageResult.Error("Failed to encode wallpaper image.")
                }
            }
            val internalUri = Uri.fromFile(internalFile).toString()

            // Export to device Pictures/BlurWall via MediaStore (Android 10+ zero-permission)
            var exportedUri: String? = null
            var exportedToGallery = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/BlurWall")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(format, quality.jpegQuality, out)
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    exportedUri = uri.toString()
                    exportedToGallery = true
                }
            } else {
                // Android 8.0-9.0 app-specific Pictures/BlurWall without requesting broad storage permissions
                val extDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)?.let {
                    File(it, "BlurWall").apply { mkdirs() }
                }
                if (extDir != null) {
                    val outFile = File(extDir, fileName)
                    FileOutputStream(outFile).use { fos ->
                        bitmap.compress(format, quality.jpegQuality, fos)
                    }
                    exportedUri = Uri.fromFile(outFile).toString()
                    exportedToGallery = true
                }
            }

            val message = if (exportedToGallery) {
                "Saved to Pictures/BlurWall"
            } else {
                "Saved to BlurWall Studio library"
            }
            SaveImageResult.Success(
                internalFileUri = internalUri,
                galleryUri = exportedUri,
                exportedToSystemGallery = exportedToGallery,
                message = message
            )
        } catch (_: OutOfMemoryError) {
            SaveImageResult.Error("Out of memory while exporting. Try lowering Export Resolution in Settings.")
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Storage write error"
            if (msg.contains("ENOSPC", ignoreCase = true) || msg.contains("space", ignoreCase = true)) {
                SaveImageResult.Error("Insufficient device storage space to save wallpaper.")
            } else {
                SaveImageResult.Error("Save failed: $msg")
            }
        }
    }

    suspend fun clearAppCache(context: Context): Long = withContext(Dispatchers.IO) {
        var freedBytes = 0L
        context.cacheDir?.let { freedBytes += deleteDirContents(it) }
        File(context.filesDir, "edited_wallpapers").takeIf { it.exists() }?.let { dir ->
            // Keep files referenced by saved projects? Caller can clear history separately; here we clear temp cache
        }
        freedBytes
    }

    fun calculateCacheSizeBytes(context: Context): Long {
        var total = dirSize(context.cacheDir)
        val editedDir = File(context.filesDir, "edited_wallpapers")
        if (editedDir.exists()) total += dirSize(editedDir)
        return total
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun deleteDirContents(dir: File): Long {
        var bytes = 0L
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                bytes += deleteDirContents(child)
                child.delete()
            } else {
                bytes += child.length()
                child.delete()
            }
        }
        return bytes
    }

    private fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, maxEdge: Int): Int {
        var inSampleSize = 1
        val longest = maxOf(rawWidth, rawHeight)
        while (longest / (inSampleSize * 2) >= maxEdge) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxEdge || maxEdge == Int.MAX_VALUE) return bitmap
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Wallpaper"
    }
}
