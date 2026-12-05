package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.BlurWallDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.local.WallpaperProjectEntity
import com.example.data.repository.CuratedGalleryProvider
import com.example.data.repository.WallpaperRepository
import com.example.model.BlurEffectPreset
import com.example.model.BlurEffectsLibrary
import com.example.model.BlurMode
import com.example.model.CuratedWallpaper
import com.example.model.EditorParams
import com.example.model.ExportResolution
import com.example.model.GalleryCategory
import com.example.model.GallerySortOrder
import com.example.model.ImageQuality
import com.example.model.ProceduralWallpaperStyle
import com.example.model.UserSettings
import com.example.processing.BitmapLoader
import com.example.processing.BlurEngine
import com.example.processing.ImageLoadResult
import com.example.processing.SaveImageResult
import com.example.processing.SegmentationOutcome
import com.example.processing.SubjectSegmentationEngine
import com.example.ui.theme.AppThemeMode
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MaskBrushAction {
    PROTECT_SUBJECT,
    BLUR_BACKGROUND
}

data class EditorUiState(
    val imageTitle: String = "Cyan Silk Ribbon",
    val sourceUri: String = "curated://curated_abstract_aurora",
    val originalBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val depthForegroundBitmap: Bitmap? = null,
    val params: EditorParams = EditorParams(),
    val undoStack: List<EditorParams> = emptyList(),
    val redoStack: List<EditorParams> = emptyList(),
    val isLoadingImage: Boolean = false,
    val isProcessingBlur: Boolean = false,
    val isSegmenting: Boolean = false,
    val isSavingOrApplying: Boolean = false,
    val segmentationNotice: String? = null,
    val subjectDetected: Boolean = false,
    val manualMaskEditEnabled: Boolean = false,
    val maskBrushAction: MaskBrushAction = MaskBrushAction.PROTECT_SUBJECT,
    val showBeforeAfter: Boolean = false,
    val effectThumbnails: Map<String, Bitmap> = emptyMap()
)

data class ExploreUiState(
    val searchQuery: String = "",
    val selectedCategory: GalleryCategory = GalleryCategory.ALL,
    val sortOrder: GallerySortOrder = GallerySortOrder.FEATURED,
    val wallpapers: List<CuratedWallpaper> = CuratedGalleryProvider.curatedWallpapers,
    val proceduralPreviews: Map<String, Bitmap> = emptyMap()
)

class BlurWallViewModel(application: Application) : AndroidViewModel(application) {

    private val database = BlurWallDatabase.getInstance(application)
    private val settingsDataStore = SettingsDataStore(application)
    private val repository = WallpaperRepository(database.blurWallDao(), settingsDataStore)
    private val segmentationEngine = SubjectSegmentationEngine()

    val userSettings: StateFlow<UserSettings> = repository.userSettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    val allProjects: StateFlow<List<WallpaperProjectEntity>> = repository.allProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentProjects: StateFlow<List<WallpaperProjectEntity>> = repository.recentProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favoriteProjects: StateFlow<List<WallpaperProjectEntity>> = repository.favoriteProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val savedProjects: StateFlow<List<WallpaperProjectEntity>> = repository.savedProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favoriteEffectIds: StateFlow<Set<String>> = repository.favoriteEffectIds
        .combine(MutableStateFlow(Unit)) { ids, _ -> ids.toSet() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _exploreQuery = MutableStateFlow("")
    private val _exploreCategory = MutableStateFlow(GalleryCategory.ALL)
    private val _exploreSort = MutableStateFlow(GallerySortOrder.FEATURED)
    private val _proceduralPreviews = MutableStateFlow<Map<String, Bitmap>>(emptyMap())

    val exploreState: StateFlow<ExploreUiState> = combine(
        _exploreQuery,
        _exploreCategory,
        _exploreSort,
        _proceduralPreviews
    ) { query, category, sort, procMap ->
        val filtered = CuratedGalleryProvider.curatedWallpapers
            .filter { item ->
                val catMatch = category == GalleryCategory.ALL || item.category == category
                val qMatch = query.isBlank() ||
                    item.title.contains(query, ignoreCase = true) ||
                    item.subtitle.contains(query, ignoreCase = true) ||
                    item.category.label.contains(query, ignoreCase = true)
                catMatch && qMatch
            }
            .let { list ->
                when (sort) {
                    GallerySortOrder.FEATURED -> list
                    GallerySortOrder.NAME_ASC -> list.sortedBy { it.title }
                    GallerySortOrder.CATEGORY -> list.sortedBy { it.category.label }
                }
            }
        ExploreUiState(
            searchQuery = query,
            selectedCategory = category,
            sortOrder = sort,
            wallpapers = filtered,
            proceduralPreviews = procMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ExploreUiState()
    )

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    // Active subject mask kept in ViewModel (not serialized into Compose state diffs)
    private var activeSubjectMask: FloatArray? = null
    private var activeMaskWidth: Int = 0
    private var activeMaskHeight: Int = 0
    private var activeSourceWallpaper: CuratedWallpaper? = CuratedGalleryProvider.curatedWallpapers.first()
    private var activeSourceUriObj: Uri? = null

    private var renderJob: Job? = null
    private var segmentJob: Job? = null

    init {
        refreshCacheSize()
        generateProceduralThumbnailsAsync()
        // Preload default curated photo into Editor asynchronously after first frame
        loadCuratedWallpaper(CuratedGalleryProvider.curatedWallpapers.first(), preserveMode = null)
    }

    fun updateSearchQuery(query: String) {
        _exploreQuery.value = query
    }

    fun selectCategory(category: GalleryCategory) {
        _exploreCategory.value = category
    }

    fun selectSortOrder(sortOrder: GallerySortOrder) {
        _exploreSort.value = sortOrder
    }

    fun loadUserPhoto(uri: Uri, initialMode: BlurMode? = null) {
        viewModelScope.launch {
            _editorState.update { it.copy(isLoadingImage = true, segmentationNotice = null) }
            when (val result = BitmapLoader.loadUriSafely(getApplication(), uri)) {
                is ImageLoadResult.Success -> {
                    activeSourceWallpaper = null
                    activeSourceUriObj = uri
                    activeSubjectMask = null
                    activeMaskWidth = 0
                    activeMaskHeight = 0

                    val mode = initialMode ?: _editorState.value.params.blurMode
                    val startParams = if (initialMode != null) {
                        val presetId = if (initialMode == BlurMode.PORTRAIT_BLUR) "dslr_portrait"
                        else if (initialMode == BlurMode.DEPTH) "depth_inspired_blur"
                        else "ios_gaussian"
                        EditorParams.fromPreset(BlurEffectsLibrary.byId(presetId), modeOverride = initialMode)
                    } else {
                        _editorState.value.params
                    }

                    _editorState.update {
                        it.copy(
                            imageTitle = result.displayName,
                            sourceUri = result.sourceUri,
                            originalBitmap = result.bitmap,
                            previewBitmap = result.bitmap,
                            depthForegroundBitmap = null,
                            params = startParams,
                            undoStack = emptyList(),
                            redoStack = emptyList(),
                            isLoadingImage = false,
                            subjectDetected = false,
                            manualMaskEditEnabled = false
                        )
                    }
                    buildEffectThumbnails(result.bitmap)
                    if (startParams.blurMode != BlurMode.FULL_BLUR) {
                        runSubjectSegmentation(result.bitmap)
                    }
                    schedulePreviewRender()
                }
                is ImageLoadResult.Error -> {
                    _editorState.update { it.copy(isLoadingImage = false) }
                    _uiMessages.tryEmit(result.message)
                }
            }
        }
    }

    fun loadCuratedWallpaper(wallpaper: CuratedWallpaper, preserveMode: BlurMode? = null) {
        viewModelScope.launch {
            _editorState.update { it.copy(isLoadingImage = true, segmentationNotice = null) }
            val result: ImageLoadResult = if (wallpaper.drawableResId != null) {
                BitmapLoader.loadDrawableSafely(
                    context = getApplication(),
                    resId = wallpaper.drawableResId,
                    displayName = wallpaper.title,
                    sourceId = "curated://${wallpaper.id}"
                )
            } else if (wallpaper.proceduralStyle != null) {
                val maxEdge = BitmapLoader.recommendedPreviewMaxEdge(getApplication())
                val w = (maxEdge * 9f / 16f).toInt().coerceAtLeast(360)
                val bmp = BitmapLoader.generateProceduralWallpaper(wallpaper.proceduralStyle, w, maxEdge)
                ImageLoadResult.Success(
                    bitmap = bmp,
                    displayName = wallpaper.title,
                    sourceUri = "curated://${wallpaper.id}",
                    originalWidth = w,
                    originalHeight = maxEdge
                )
            } else {
                ImageLoadResult.Error("Wallpaper asset missing.")
            }

            when (result) {
                is ImageLoadResult.Success -> {
                    activeSourceWallpaper = wallpaper
                    activeSourceUriObj = null
                    activeSubjectMask = null
                    activeMaskWidth = 0
                    activeMaskHeight = 0

                    val preset = BlurEffectsLibrary.byId(wallpaper.recommendedEffectId)
                    val params = EditorParams.fromPreset(preset, modeOverride = preserveMode)

                    _editorState.update {
                        it.copy(
                            imageTitle = result.displayName,
                            sourceUri = result.sourceUri,
                            originalBitmap = result.bitmap,
                            previewBitmap = result.bitmap,
                            depthForegroundBitmap = null,
                            params = params,
                            undoStack = emptyList(),
                            redoStack = emptyList(),
                            isLoadingImage = false,
                            subjectDetected = false,
                            manualMaskEditEnabled = false
                        )
                    }
                    buildEffectThumbnails(result.bitmap)
                    if (params.blurMode != BlurMode.FULL_BLUR) {
                        runSubjectSegmentation(result.bitmap)
                    }
                    schedulePreviewRender()
                }
                is ImageLoadResult.Error -> {
                    _editorState.update { it.copy(isLoadingImage = false) }
                    _uiMessages.tryEmit(result.message)
                }
            }
        }
    }

    fun loadProjectIntoEditor(project: WallpaperProjectEntity) {
        viewModelScope.launch {
            val uri = project.originalImageUri
            if (uri.startsWith("curated://")) {
                val id = uri.removePrefix("curated://")
                val curated = CuratedGalleryProvider.curatedWallpapers.firstOrNull { it.id == id }
                if (curated != null) {
                    val mode = runCatching { BlurMode.valueOf(project.blurMode) }.getOrDefault(BlurMode.FULL_BLUR)
                    loadCuratedWallpaper(curated, preserveMode = mode)
                    updateParams(
                        EditorParams.fromPreset(BlurEffectsLibrary.byId(project.effectId), mode)
                            .copy(blurIntensity = project.blurIntensity),
                        recordUndo = false
                    )
                    return@launch
                }
            }

            val parsedUri = runCatching { uri.toUri() }.getOrNull()
            if (parsedUri != null) {
                val mode = runCatching { BlurMode.valueOf(project.blurMode) }.getOrNull()
                loadUserPhoto(parsedUri, initialMode = mode)
            } else {
                _uiMessages.tryEmit("Unable to reopen original photo URI.")
            }
        }
    }

    fun switchBlurMode(mode: BlurMode) {
        val current = _editorState.value
        if (current.params.blurMode == mode) return

        val nextEffectId = when (mode) {
            BlurMode.FULL_BLUR -> if (BlurEffectsLibrary.byId(current.params.effectId).recommendedMode != BlurMode.FULL_BLUR) "ios_gaussian" else current.params.effectId
            BlurMode.PORTRAIT_BLUR -> if (BlurEffectsLibrary.byId(current.params.effectId).recommendedMode == BlurMode.FULL_BLUR) "dslr_portrait" else current.params.effectId
            BlurMode.DEPTH -> "depth_inspired_blur"
        }

        val updated = current.params.copy(
            blurMode = mode,
            effectId = nextEffectId,
            protectSubject = mode != BlurMode.FULL_BLUR,
            depthClockOverlap = mode == BlurMode.DEPTH
        )
        pushUndoAndApply(updated)

        val orig = current.originalBitmap
        if (mode != BlurMode.FULL_BLUR && orig != null && activeSubjectMask == null) {
            runSubjectSegmentation(orig)
        } else if (mode == BlurMode.DEPTH && orig != null && activeSubjectMask != null) {
            generateDepthCutoutAsync(orig, updated.edgeRefinement)
        }
    }

    fun selectEffectPreset(preset: BlurEffectPreset) {
        val currentMode = _editorState.value.params.blurMode
        val targetMode = if (preset.recommendedMode != BlurMode.FULL_BLUR && currentMode == BlurMode.FULL_BLUR) {
            preset.recommendedMode
        } else {
            currentMode
        }
        val nextParams = EditorParams.fromPreset(preset, modeOverride = targetMode)
        pushUndoAndApply(nextParams)

        val orig = _editorState.value.originalBitmap
        if (targetMode != BlurMode.FULL_BLUR && orig != null && activeSubjectMask == null) {
            runSubjectSegmentation(orig)
        }
    }

    fun updateParams(newParams: EditorParams, recordUndo: Boolean = true) {
        if (recordUndo) {
            pushUndoAndApply(newParams)
        } else {
            _editorState.update { it.copy(params = newParams) }
            schedulePreviewRender()
        }
    }

    fun commitSliderCheckpoint(previousParams: EditorParams) {
        val current = _editorState.value.params
        if (previousParams == current) return
        _editorState.update { state ->
            val trimmed = (state.undoStack + previousParams).takeLast(25)
            state.copy(undoStack = trimmed, redoStack = emptyList())
        }
    }

    private fun pushUndoAndApply(nextParams: EditorParams) {
        _editorState.update { state ->
            if (state.params == nextParams) return@update state
            val trimmed = (state.undoStack + state.params).takeLast(25)
            state.copy(
                params = nextParams,
                undoStack = trimmed,
                redoStack = emptyList()
            )
        }
        schedulePreviewRender()
    }

    fun undo() {
        _editorState.update { state ->
            val prev = state.undoStack.lastOrNull() ?: return@update state
            state.copy(
                params = prev,
                undoStack = state.undoStack.dropLast(1),
                redoStack = (state.redoStack + state.params).takeLast(25)
            )
        }
        schedulePreviewRender()
    }

    fun redo() {
        _editorState.update { state ->
            val next = state.redoStack.lastOrNull() ?: return@update state
            state.copy(
                params = next,
                undoStack = (state.undoStack + state.params).takeLast(25),
                redoStack = state.redoStack.dropLast(1)
            )
        }
        schedulePreviewRender()
    }

    fun resetEdits() {
        val currentMode = _editorState.value.params.blurMode
        val clean = EditorParams(
            blurMode = currentMode,
            effectId = if (currentMode == BlurMode.PORTRAIT_BLUR) "dslr_portrait" else if (currentMode == BlurMode.DEPTH) "depth_inspired_blur" else "ios_gaussian",
            blurIntensity = 0f,
            protectSubject = currentMode != BlurMode.FULL_BLUR,
            depthClockOverlap = currentMode == BlurMode.DEPTH
        )
        pushUndoAndApply(clean)
    }

    fun toggleBeforeAfter(showOriginal: Boolean) {
        _editorState.update { it.copy(showBeforeAfter = showOriginal) }
    }

    fun toggleManualMaskEditor() {
        val orig = _editorState.value.originalBitmap ?: return
        if (activeSubjectMask == null) {
            activeMaskWidth = 256
            activeMaskHeight = 256
            activeSubjectMask = segmentationEngine.createCenterPortraitFallbackMask(256, 256)
        }
        _editorState.update { it.copy(manualMaskEditEnabled = !it.manualMaskEditEnabled) }
        if (_editorState.value.params.blurMode == BlurMode.FULL_BLUR) {
            switchBlurMode(BlurMode.PORTRAIT_BLUR)
        } else {
            schedulePreviewRender()
            generateDepthCutoutAsync(orig, _editorState.value.params.edgeRefinement)
        }
    }

    fun setMaskBrushAction(action: MaskBrushAction) {
        _editorState.update { it.copy(maskBrushAction = action) }
    }

    fun paintMaskAt(normX: Float, normY: Float) {
        val mask = activeSubjectMask ?: return
        if (activeMaskWidth <= 0 || activeMaskHeight <= 0) return
        val protect = _editorState.value.maskBrushAction == MaskBrushAction.PROTECT_SUBJECT
        activeSubjectMask = segmentationEngine.paintBrushStroke(
            mask = mask,
            maskWidth = activeMaskWidth,
            maskHeight = activeMaskHeight,
            normX = normX,
            normY = normY,
            radiusNorm = 0.085f,
            protect = protect
        )
        schedulePreviewRender()
    }

    fun rerunSubjectDetection() {
        val orig = _editorState.value.originalBitmap ?: return
        runSubjectSegmentation(orig)
    }

    private fun runSubjectSegmentation(bitmap: Bitmap) {
        segmentJob?.cancel()
        segmentJob = viewModelScope.launch {
            _editorState.update { it.copy(isSegmenting = true, segmentationNotice = null) }
            when (val outcome = segmentationEngine.detectSubjectMask(bitmap)) {
                is SegmentationOutcome.Detected -> {
                    activeSubjectMask = outcome.mask
                    activeMaskWidth = outcome.width
                    activeMaskHeight = outcome.height
                    _editorState.update {
                        it.copy(
                            isSegmenting = false,
                            subjectDetected = true,
                            segmentationNotice = null
                        )
                    }
                    schedulePreviewRender()
                    generateDepthCutoutAsync(bitmap, _editorState.value.params.edgeRefinement)
                }
                is SegmentationOutcome.NoSubjectFound -> {
                    activeSubjectMask = outcome.fallbackMask
                    activeMaskWidth = outcome.width
                    activeMaskHeight = outcome.height
                    _editorState.update {
                        it.copy(
                            isSegmenting = false,
                            subjectDetected = false,
                            segmentationNotice = outcome.reason
                        )
                    }
                    schedulePreviewRender()
                    generateDepthCutoutAsync(bitmap, _editorState.value.params.edgeRefinement)
                }
            }
        }
    }

    private fun generateDepthCutoutAsync(source: Bitmap, edgeRefinement: Float) {
        val mask = activeSubjectMask ?: return
        val mw = activeMaskWidth
        val mh = activeMaskHeight
        if (mw <= 0 || mh <= 0) return
        viewModelScope.launch(Dispatchers.Default) {
            val cutout = BlurEngine.extractForegroundCutout(source, mask, mw, mh, edgeRefinement)
            _editorState.update { it.copy(depthForegroundBitmap = cutout) }
        }
    }

    private fun schedulePreviewRender() {
        val state = _editorState.value
        val source = state.originalBitmap ?: return
        val params = state.params
        val gpuEnabled = userSettings.value.gpuAcceleration

        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            _editorState.update { it.copy(isProcessingBlur = true) }
            val rendered = withContext(Dispatchers.Default) {
                BlurEngine.processBitmap(
                    source = source,
                    params = params,
                    subjectMask = activeSubjectMask,
                    maskWidth = activeMaskWidth,
                    maskHeight = activeMaskHeight,
                    useGpuWhenAvailable = gpuEnabled
                )
            }
            _editorState.update { current ->
                current.copy(
                    previewBitmap = rendered,
                    isProcessingBlur = false
                )
            }
            if (params.blurMode == BlurMode.DEPTH && activeSubjectMask != null) {
                generateDepthCutoutAsync(source, params.edgeRefinement)
            }
        }
    }

    private suspend fun renderHighResForExport(): Bitmap? {
        val settings = userSettings.value
        val maxEdge = BitmapLoader.recommendedExportMaxEdge(getApplication(), settings.exportResolution)
        val state = _editorState.value

        val highResSource: Bitmap? = when {
            activeSourceUriObj != null -> {
                val res = BitmapLoader.loadUriSafely(getApplication(), activeSourceUriObj!!, maxEdge)
                (res as? ImageLoadResult.Success)?.bitmap
            }
            activeSourceWallpaper?.drawableResId != null -> {
                val res = BitmapLoader.loadDrawableSafely(
                    context = getApplication(),
                    resId = activeSourceWallpaper!!.drawableResId!!,
                    displayName = activeSourceWallpaper!!.title,
                    sourceId = state.sourceUri,
                    maxEdgePx = maxEdge
                )
                (res as? ImageLoadResult.Success)?.bitmap
            }
            activeSourceWallpaper?.proceduralStyle != null -> {
                val capped = minOf(maxEdge, 2880)
                val w = (capped * 9f / 16f).toInt().coerceAtLeast(720)
                BitmapLoader.generateProceduralWallpaper(activeSourceWallpaper!!.proceduralStyle!!, w, capped)
            }
            else -> state.originalBitmap
        }

        val src = highResSource ?: state.originalBitmap ?: return null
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

    fun saveWallpaperProject(markFavorite: Boolean = false) {
        viewModelScope.launch {
            _editorState.update { it.copy(isSavingOrApplying = true) }
            val exportBmp = renderHighResForExport()
            if (exportBmp == null) {
                _editorState.update { it.copy(isSavingOrApplying = false) }
                _uiMessages.tryEmit("No image loaded to save.")
                return@launch
            }
            val state = _editorState.value
            val settings = userSettings.value
            val saveRes = BitmapLoader.saveEditedWallpaper(
                context = getApplication(),
                bitmap = exportBmp,
                title = state.imageTitle,
                quality = settings.imageQuality
            )
            if (exportBmp !== state.previewBitmap && exportBmp !== state.originalBitmap) {
                exportBmp.recycle()
            }

            when (saveRes) {
                is SaveImageResult.Success -> {
                    val preset = BlurEffectsLibrary.byId(state.params.effectId)
                    repository.saveProject(
                        WallpaperProjectEntity(
                            title = state.imageTitle,
                            originalImageUri = state.sourceUri,
                            editedImageUri = saveRes.internalFileUri,
                            effectId = preset.id,
                            effectName = preset.name,
                            blurMode = state.params.blurMode.name,
                            blurIntensity = state.params.blurIntensity,
                            isFavorite = markFavorite,
                            exportResolution = settings.exportResolution.label,
                            isSavedToGallery = saveRes.exportedToSystemGallery
                        )
                    )
                    refreshCacheSize()
                    _editorState.update { it.copy(isSavingOrApplying = false) }
                    _uiMessages.tryEmit(saveRes.message)
                }
                is SaveImageResult.Error -> {
                    _editorState.update { it.copy(isSavingOrApplying = false) }
                    _uiMessages.tryEmit(saveRes.message)
                }
            }
        }
    }

    fun applyWallpaper(target: WallpaperTarget) {
        viewModelScope.launch {
            _editorState.update { it.copy(isSavingOrApplying = true) }
            val exportBmp = renderHighResForExport()
            if (exportBmp == null) {
                _editorState.update { it.copy(isSavingOrApplying = false) }
                _uiMessages.tryEmit("Select or load a wallpaper first.")
                return@launch
            }

            val result = WallpaperApplier.applyWallpaper(getApplication(), exportBmp, target)
            val state = _editorState.value
            if (result is WallpaperApplyResult.Success) {
                // Record applied edit in Room history
                val saveRes = BitmapLoader.saveEditedWallpaper(
                    context = getApplication(),
                    bitmap = exportBmp,
                    title = state.imageTitle,
                    quality = userSettings.value.imageQuality
                )
                if (saveRes is SaveImageResult.Success) {
                    val preset = BlurEffectsLibrary.byId(state.params.effectId)
                    repository.saveProject(
                        WallpaperProjectEntity(
                            title = state.imageTitle,
                            originalImageUri = state.sourceUri,
                            editedImageUri = saveRes.internalFileUri,
                            effectId = preset.id,
                            effectName = preset.name,
                            blurMode = state.params.blurMode.name,
                            blurIntensity = state.params.blurIntensity,
                            isFavorite = false,
                            exportResolution = userSettings.value.exportResolution.label,
                            isSavedToGallery = saveRes.exportedToSystemGallery
                        )
                    )
                    refreshCacheSize()
                }
            }
            if (exportBmp !== state.previewBitmap && exportBmp !== state.originalBitmap) {
                exportBmp.recycle()
            }
            _editorState.update { it.copy(isSavingOrApplying = false) }
            when (result) {
                is WallpaperApplyResult.Success -> _uiMessages.tryEmit(result.message)
                is WallpaperApplyResult.Error -> _uiMessages.tryEmit(result.message)
            }
        }
    }

    fun toggleProjectFavorite(project: WallpaperProjectEntity) {
        viewModelScope.launch {
            repository.setFavoriteProject(project.id, !project.isFavorite)
        }
    }

    fun deleteProject(project: WallpaperProjectEntity) {
        viewModelScope.launch {
            repository.deleteProject(project.id)
            refreshCacheSize()
            _uiMessages.tryEmit("Project removed")
        }
    }

    fun toggleFavoriteEffect(effectId: String) {
        viewModelScope.launch {
            val isFav = favoriteEffectIds.value.contains(effectId)
            repository.toggleFavoriteEffect(effectId, isFav)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setImageQuality(quality: ImageQuality) {
        viewModelScope.launch { repository.setImageQuality(quality) }
    }

    fun setExportResolution(resolution: ExportResolution) {
        viewModelScope.launch { repository.setExportResolution(resolution) }
    }

    fun setGpuAcceleration(enabled: Boolean) {
        viewModelScope.launch {
            repository.setGpuAcceleration(enabled)
            schedulePreviewRender()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = BitmapLoader.clearAppCache(getApplication())
            refreshCacheSize()
            val kb = freed / 1024L
            _uiMessages.tryEmit("Cleared ${kb} KB of temporary cache")
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            refreshCacheSize()
            _uiMessages.tryEmit("Cleared project history")
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheSizeBytes.value = BitmapLoader.calculateCacheSizeBytes(getApplication())
        }
    }

    private fun generateProceduralThumbnailsAsync() {
        viewModelScope.launch(Dispatchers.Default) {
            val map = mutableMapOf<String, Bitmap>()
            CuratedGalleryProvider.curatedWallpapers
                .filter { it.proceduralStyle != null }
                .forEach { item ->
                    map[item.id] = BitmapLoader.generateProceduralWallpaper(item.proceduralStyle!!, 270, 480)
                }
            _proceduralPreviews.value = map
        }
    }

    private fun buildEffectThumbnails(source: Bitmap) {
        viewModelScope.launch(Dispatchers.Default) {
            val thumbW = 128
            val thumbH = 168
            val smallSource = Bitmap.createScaledBitmap(source, thumbW, thumbH, true)
            val centerMask = segmentationEngine.createCenterPortraitFallbackMask(thumbW, thumbH)
            val thumbs = mutableMapOf<String, Bitmap>()
            for (preset in BlurEffectsLibrary.allEffects) {
                val p = EditorParams.fromPreset(preset)
                thumbs[preset.id] = BlurEngine.processBitmap(
                    source = smallSource,
                    params = p,
                    subjectMask = if (p.blurMode != BlurMode.FULL_BLUR) centerMask else null,
                    maskWidth = thumbW,
                    maskHeight = thumbH,
                    useGpuWhenAvailable = false
                )
            }
            smallSource.recycle()
            _editorState.update { it.copy(effectThumbnails = thumbs) }
        }
    }
}
