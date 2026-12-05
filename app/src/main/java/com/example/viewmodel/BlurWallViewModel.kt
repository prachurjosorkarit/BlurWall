package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.SettingsDataStore
import com.example.model.BlurEffectPreset
import com.example.model.BlurEffectsLibrary
import com.example.model.BlurMode
import com.example.model.EditorParams
import com.example.model.ExportResolution
import com.example.model.ImageQuality
import com.example.model.UserSettings
import com.example.processing.BitmapLoader
import com.example.processing.BlurEngine
import com.example.processing.ImageLoadResult
import com.example.processing.SaveImageResult
import com.example.processing.SegmentationOutcome
import com.example.processing.SubjectSegmentationEngine
import com.example.wallpaper.WallpaperApplier
import com.example.wallpaper.WallpaperApplyResult
import com.example.wallpaper.WallpaperTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class PreviewOverlayMode(val label: String) {
    CLEAN("Blur"),
    LOCK_SCREEN("Lock"),
    HOME_SCREEN("Home")
}

data class RecentPickedPhoto(
    val id: String,
    val title: String,
    val filePath: String,
    val thumbnail: Bitmap
)

data class SimpleBlurUiState(
    val imageTitle: String = "Cyan Silk",
    val originalBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val params: EditorParams = EditorParams.fromPreset(BlurEffectsLibrary.byId("ios_gaussian")),
    val selectedPresetId: String = "ios_gaussian",
    val previewOverlay: PreviewOverlayMode = PreviewOverlayMode.CLEAN,
    val showOriginalHold: Boolean = false,
    val recentPickedPhotos: List<RecentPickedPhoto> = emptyList(),
    val isLoadingImage: Boolean = false,
    val isRendering: Boolean = false,
    val isApplyingOrSaving: Boolean = false
)

class BlurWallViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsDataStore = SettingsDataStore(application)
    private val segmentationEngine = SubjectSegmentationEngine()

    val userSettings: StateFlow<UserSettings> = settingsDataStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    val iosPresets: List<BlurEffectPreset> = listOf(
        BlurEffectsLibrary.byId("ios_gaussian"),
        BlurEffectsLibrary.byId("frosted_glass"),
        BlurEffectsLibrary.byId("dark_glass"),
        BlurEffectsLibrary.byId("light_glass"),
        BlurEffectsLibrary.byId("gradient_blur"),
        BlurEffectsLibrary.byId("dslr_portrait")
    )

    private val _uiState = MutableStateFlow(SimpleBlurUiState())
    val uiState: StateFlow<SimpleBlurUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var activeSourceUri: Uri? = null
    private var activeDrawableResId: Int? = R.drawable.img_wall_abstract_aurora
    private var activeLocalFilePath: String? = null
    private var activeSubjectMask: FloatArray? = null
    private var activeMaskWidth: Int = 0
    private var activeMaskHeight: Int = 0

    private var renderJob: Job? = null

    init {
        loadRecentPickedPhotos()
        loadStarterDrawable(R.drawable.img_wall_abstract_aurora, "Cyan Silk")
    }

    private fun recentPicksDir(): File =
        File(getApplication<Application>().filesDir, "recent_picks").apply { mkdirs() }

    private fun loadRecentPickedPhotos() {
        viewModelScope.launch(Dispatchers.IO) {
            val dir = recentPicksDir()
            val files = dir.listFiles { f -> f.isFile && f.extension == "jpg" }
                ?.sortedByDescending { it.lastModified() }
                ?.take(8)
                .orEmpty()
            val loaded = files.mapNotNull { file ->
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@mapNotNull null
                RecentPickedPhoto(
                    id = file.name,
                    title = file.nameWithoutExtension.substringAfter('_', "Photo"),
                    filePath = file.absolutePath,
                    thumbnail = bmp
                )
            }
            _uiState.update { it.copy(recentPickedPhotos = loaded) }
        }
    }

    private fun saveRecentPickCopy(bitmap: Bitmap, title: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val safeTitle = title.replace(Regex("[^A-Za-z0-9_\\-]"), "").take(16).ifBlank { "Photo" }
                val outFile = File(recentPicksDir(), "${System.currentTimeMillis()}_$safeTitle.jpg")
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
                // Keep latest 8
                recentPicksDir().listFiles()?.sortedByDescending { it.lastModified() }?.drop(8)?.forEach { it.delete() }
            }
            loadRecentPickedPhotos()
        }
    }

    fun loadRecentPickedPhoto(item: RecentPickedPhoto) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingImage = true) }
            val uri = Uri.fromFile(File(item.filePath))
            when (val res = BitmapLoader.loadUriSafely(getApplication(), uri)) {
                is ImageLoadResult.Success -> {
                    activeSourceUri = null
                    activeDrawableResId = null
                    activeLocalFilePath = item.filePath
                    applyLoadedBitmap(res.bitmap, item.title)
                }
                is ImageLoadResult.Error -> {
                    _uiState.update { it.copy(isLoadingImage = false) }
                    _messages.tryEmit(res.message)
                }
            }
        }
    }

    fun loadStarterDrawable(resId: Int, title: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingImage = true) }
            when (
                val res = BitmapLoader.loadDrawableSafely(
                    context = getApplication(),
                    resId = resId,
                    displayName = title,
                    sourceId = "drawable://$resId"
                )
            ) {
                is ImageLoadResult.Success -> {
                    activeSourceUri = null
                    activeDrawableResId = resId
                    activeLocalFilePath = null
                    applyLoadedBitmap(res.bitmap, res.displayName)
                }
                is ImageLoadResult.Error -> {
                    _uiState.update { it.copy(isLoadingImage = false) }
                    _messages.tryEmit(res.message)
                }
            }
        }
    }

    fun loadUserPhoto(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingImage = true) }
            when (val res = BitmapLoader.loadUriSafely(getApplication(), uri)) {
                is ImageLoadResult.Success -> {
                    activeSourceUri = uri
                    activeDrawableResId = null
                    activeLocalFilePath = res.localWorkingPath
                    saveRecentPickCopy(res.bitmap, res.displayName)
                    applyLoadedBitmap(res.bitmap, res.displayName)
                }
                is ImageLoadResult.Error -> {
                    _uiState.update { it.copy(isLoadingImage = false) }
                    _messages.tryEmit(res.message)
                }
            }
        }
    }

    private fun applyLoadedBitmap(bitmap: Bitmap, title: String) {
        activeSubjectMask = null
        activeMaskWidth = 0
        activeMaskHeight = 0
        _uiState.update {
            it.copy(
                imageTitle = title,
                originalBitmap = bitmap,
                previewBitmap = bitmap,
                isLoadingImage = false
            )
        }
        if (_uiState.value.params.blurMode != BlurMode.FULL_BLUR) {
            ensurePortraitMask(bitmap)
        }
        scheduleRender()
    }

    fun selectPreset(preset: BlurEffectPreset) {
        val nextParams = EditorParams.fromPreset(preset)
        _uiState.update {
            it.copy(
                selectedPresetId = preset.id,
                params = nextParams
            )
        }
        val orig = _uiState.value.originalBitmap
        if (nextParams.blurMode != BlurMode.FULL_BLUR && orig != null && activeSubjectMask == null) {
            ensurePortraitMask(orig)
        }
        scheduleRender()
    }

    fun updateBlurIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 100f)
        _uiState.update { state ->
            state.copy(params = state.params.copy(blurIntensity = clamped))
        }
        scheduleRender()
    }

    fun updateDimming(dimming: Float) {
        val clamped = dimming.coerceIn(0f, 0.75f)
        _uiState.update { state ->
            state.copy(params = state.params.copy(backgroundDimming = clamped))
        }
        scheduleRender()
    }

    fun setPreviewOverlay(mode: PreviewOverlayMode) {
        _uiState.update { it.copy(previewOverlay = mode) }
    }

    fun setShowOriginalHold(hold: Boolean) {
        _uiState.update { it.copy(showOriginalHold = hold) }
    }

    fun resetBlur() {
        val preset = BlurEffectsLibrary.byId("ios_gaussian")
        _uiState.update {
            it.copy(
                selectedPresetId = preset.id,
                params = EditorParams.fromPreset(preset)
            )
        }
        scheduleRender()
    }

    private fun ensurePortraitMask(bitmap: Bitmap) {
        when (val outcome = segmentationEngine.detectSubjectMask(bitmap)) {
            is SegmentationOutcome.Detected -> {
                activeSubjectMask = outcome.mask
                activeMaskWidth = outcome.width
                activeMaskHeight = outcome.height
            }
            is SegmentationOutcome.NoSubjectFound -> {
                activeSubjectMask = outcome.fallbackMask
                activeMaskWidth = outcome.width
                activeMaskHeight = outcome.height
            }
        }
    }

    private fun scheduleRender() {
        val state = _uiState.value
        val source = state.originalBitmap ?: return
        val params = state.params
        val gpu = userSettings.value.gpuAcceleration

        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            _uiState.update { it.copy(isRendering = true) }
            val result = withContext(Dispatchers.Default) {
                BlurEngine.processBitmap(
                    source = source,
                    params = params,
                    subjectMask = activeSubjectMask,
                    maskWidth = activeMaskWidth,
                    maskHeight = activeMaskHeight,
                    useGpuWhenAvailable = gpu
                )
            }
            _uiState.update { it.copy(previewBitmap = result, isRendering = false) }
        }
    }

    private suspend fun renderHighResBitmap(): Bitmap? {
        val state = _uiState.value
        val settings = userSettings.value
        val maxEdge = BitmapLoader.recommendedExportMaxEdge(getApplication(), settings.exportResolution)

        val localFile = activeLocalFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        val fullSource: Bitmap? = when {
            localFile != null -> {
                (BitmapLoader.loadUriSafely(getApplication(), Uri.fromFile(localFile), maxEdge) as? ImageLoadResult.Success)?.bitmap
            }
            activeSourceUri != null -> {
                (BitmapLoader.loadUriSafely(getApplication(), activeSourceUri!!, maxEdge) as? ImageLoadResult.Success)?.bitmap
            }
            activeDrawableResId != null -> {
                (BitmapLoader.loadDrawableSafely(
                    context = getApplication(),
                    resId = activeDrawableResId!!,
                    displayName = state.imageTitle,
                    sourceId = "drawable://${activeDrawableResId}",
                    maxEdgePx = maxEdge
                ) as? ImageLoadResult.Success)?.bitmap
            }
            else -> state.originalBitmap
        }

        val src = fullSource ?: state.originalBitmap ?: return null
        return withContext(Dispatchers.Default) {
            val out = BlurEngine.processBitmap(
                source = src,
                params = state.params,
                subjectMask = activeSubjectMask,
                maskWidth = activeMaskWidth,
                maskHeight = activeMaskHeight,
                useGpuWhenAvailable = settings.gpuAcceleration
            )
            if (src !== state.originalBitmap && src !== out) {
                src.recycle()
            }
            out
        }
    }

    fun saveToGallery() {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplyingOrSaving = true) }
            val bmp = renderHighResBitmap()
            if (bmp == null) {
                _uiState.update { it.copy(isApplyingOrSaving = false) }
                _messages.tryEmit("Please select a photo first.")
                return@launch
            }
            val state = _uiState.value
            val result = BitmapLoader.saveEditedWallpaper(
                context = getApplication(),
                bitmap = bmp,
                title = state.imageTitle,
                quality = userSettings.value.imageQuality
            )
            if (bmp !== state.previewBitmap && bmp !== state.originalBitmap) {
                bmp.recycle()
            }
            _uiState.update { it.copy(isApplyingOrSaving = false) }
            when (result) {
                is SaveImageResult.Success -> _messages.tryEmit(result.message)
                is SaveImageResult.Error -> _messages.tryEmit(result.message)
            }
        }
    }

    fun setAsWallpaper(target: WallpaperTarget) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplyingOrSaving = true) }
            val bmp = renderHighResBitmap()
            if (bmp == null) {
                _uiState.update { it.copy(isApplyingOrSaving = false) }
                _messages.tryEmit("Please select a photo first.")
                return@launch
            }
            val result = WallpaperApplier.applyWallpaper(getApplication(), bmp, target)
            val state = _uiState.value
            if (bmp !== state.previewBitmap && bmp !== state.originalBitmap) {
                bmp.recycle()
            }
            _uiState.update { it.copy(isApplyingOrSaving = false) }
            when (result) {
                is WallpaperApplyResult.Success -> _messages.tryEmit(result.message)
                is WallpaperApplyResult.Error -> _messages.tryEmit(result.message)
            }
        }
    }

    fun setExportResolution(resolution: ExportResolution) {
        viewModelScope.launch { settingsDataStore.setExportResolution(resolution) }
    }

    fun setImageQuality(quality: ImageQuality) {
        viewModelScope.launch { settingsDataStore.setImageQuality(quality) }
    }
}
