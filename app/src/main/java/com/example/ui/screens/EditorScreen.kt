package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BlurEffectPreset
import com.example.model.BlurEffectsLibrary
import com.example.model.BlurMode
import com.example.model.EditorParams
import com.example.ui.theme.BlueAccent
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.pressScale
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.MaskBrushAction
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    state: EditorUiState,
    onBack: () -> Unit,
    onPickPhoto: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onApplyPreview: () -> Unit,
    onReset: () -> Unit,
    onSwitchMode: (BlurMode) -> Unit,
    onSelectEffect: (BlurEffectPreset) -> Unit,
    onUpdateParams: (EditorParams, Boolean) -> Unit,
    onCommitSliderCheckpoint: (EditorParams) -> Unit,
    onToggleBeforeAfter: (Boolean) -> Unit,
    onToggleManualMask: () -> Unit,
    onSetBrushAction: (MaskBrushAction) -> Unit,
    onPaintMaskAt: (Float, Float) -> Unit,
    onRerunSegmentation: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAdjustmentsSheet by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var sliderStartParams by remember { mutableStateOf<EditorParams?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // TOP BAR: Back, Image Name, Undo, Redo, Save
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("editor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onPickPhoto)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = state.imageTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Tap to change photo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onUndo,
                    enabled = state.undoStack.isNotEmpty(),
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = if (state.undoStack.isNotEmpty()) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(0.35f)
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = state.redoStack.isNotEmpty(),
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        tint = if (state.redoStack.isNotEmpty()) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(0.35f)
                    )
                }
                IconButton(
                    onClick = onPickPhoto,
                    modifier = Modifier.testTag("editor_pick_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = "Pick Photo",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = onSave,
                    enabled = !state.isSavingOrApplying && state.previewBitmap != null,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .testTag("editor_save_button")
                ) {
                    if (state.isSavingOrApplying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = "Save",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // CENTER: Large Interactive Image Preview + Zoom/Pan + Before/After + Mode Switcher
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF07090F))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(26.dp))
        ) {
            val canvasWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val canvasHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            val displayedBitmap = if (state.showBeforeAfter) state.originalBitmap else (state.previewBitmap ?: state.originalBitmap)

            if (displayedBitmap != null) {
                val gestureModifier = if (state.manualMaskEditEnabled) {
                    Modifier.pointerInput(state.maskBrushAction) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val nx = (change.position.x / canvasWidthPx).coerceIn(0f, 1f)
                            val ny = (change.position.y / canvasHeightPx).coerceIn(0f, 1f)
                            onPaintMaskAt(nx, ny)
                        }
                    }
                } else {
                    Modifier
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (zoomScale * zoom).coerceIn(1f, 3.5f)
                                zoomScale = newScale
                                if (newScale > 1.02f) {
                                    val maxX = (canvasWidthPx * (newScale - 1f)) / 2f
                                    val maxY = (canvasHeightPx * (newScale - 1f)) / 2f
                                    panOffset = Offset(
                                        x = (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                                        y = (panOffset.y + pan.y).coerceIn(-maxY, maxY)
                                    )
                                } else {
                                    panOffset = Offset.Zero
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                }
                            )
                        }
                }

                Image(
                    bitmap = displayedBitmap.asImageBitmap(),
                    contentDescription = if (state.showBeforeAfter) "Original photo" else "Blurred wallpaper preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                        .then(gestureModifier)
                )

                // Depth mode floating clock simulation hint
                if (state.params.blurMode == BlurMode.DEPTH && !state.showBeforeAfter && state.params.depthClockOverlap) {
                    Text(
                        text = "09:41",
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 56.dp)
                    )
                    state.depthForegroundBitmap?.let { fg ->
                        Image(
                            bitmap = fg.asImageBitmap(),
                            contentDescription = "Depth foreground overlap",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = panOffset.x
                                    translationY = panOffset.y
                                }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "Pick a photo to start blurring",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Button(onClick = onPickPhoto) {
                        Text("Choose Photo")
                    }
                }
            }

            // Mode switcher pills at Top-Center of preview
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BlurMode.entries.forEach { mode ->
                    val selected = state.params.blurMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) Brush.linearGradient(listOf(CyanAccent, BlueAccent))
                                else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                            )
                            .clickable { onSwitchMode(mode) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                            .testTag("editor_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Processing / Segmenting indicator
            if (state.isLoadingImage || state.isSegmenting || state.isProcessingBlur) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = CyanAccent
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.isSegmenting) "Detecting subject…" else "Rendering…",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            // Bottom overlay bar on Preview: Hold-to-Compare + Manual Mask Brush (Portrait/Depth)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.params.blurMode != BlurMode.FULL_BLUR) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (state.manualMaskEditEnabled) CyanAccent else Color.Black.copy(alpha = 0.65f)
                                )
                                .border(1.dp, Color.White.copy(0.2f), RoundedCornerShape(50))
                                .clickable { onToggleManualMask() }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("editor_manual_mask_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Brush,
                                    contentDescription = "Manual Subject Mask",
                                    tint = if (state.manualMaskEditEnabled) Color.Black else Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (state.manualMaskEditEnabled) "Done Mask" else "Refine Mask",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (state.manualMaskEditEnabled) Color.Black else Color.White
                                )
                            }
                        }

                        if (!state.manualMaskEditEnabled) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .border(1.dp, Color.White.copy(0.18f), RoundedCornerShape(50))
                                    .clickable { onRerunSegmentation() }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Re-detect subject",
                                    tint = CyanAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                // Hold-to-Compare / Tap Toggle
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (state.showBeforeAfter) CyanAccent else Color.Black.copy(alpha = 0.65f)
                        )
                        .border(1.dp, Color.White.copy(0.2f), RoundedCornerShape(50))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    onToggleBeforeAfter(true)
                                    tryAwaitRelease()
                                    onToggleBeforeAfter(false)
                                }
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("editor_compare_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Compare,
                            contentDescription = "Hold to compare",
                            tint = if (state.showBeforeAfter) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.showBeforeAfter) "Original" else "Hold Compare",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.showBeforeAfter) Color.Black else Color.White
                        )
                    }
                }
            }
        }

        // Manual Mask Brush Controls (if active) or Segmentation Notice
        AnimatedVisibility(visible = state.manualMaskEditEnabled || state.segmentationNotice != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.segmentationNotice?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanAccent
                    )
                }
                if (state.manualMaskEditEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Drag finger on photo:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MaskToolChip(
                            label = "Keep Sharp",
                            selected = state.maskBrushAction == MaskBrushAction.PROTECT_SUBJECT,
                            onClick = { onSetBrushAction(MaskBrushAction.PROTECT_SUBJECT) }
                        )
                        MaskToolChip(
                            label = "Blur Bg",
                            selected = state.maskBrushAction == MaskBrushAction.BLUR_BACKGROUND,
                            onClick = { onSetBrushAction(MaskBrushAction.BLUR_BACKGROUND) }
                        )
                    }
                }
            }
        }

        // BOTTOM PANEL: Blur Intensity Slider, Effect Selection, Background Settings, Reset, Apply
        LiquidGlassCard(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Blur Intensity Slider (0% - 100%)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Blur Intensity",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${state.params.blurIntensity.roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = state.params.blurIntensity,
                    onValueChange = { value ->
                        if (sliderStartParams == null) sliderStartParams = state.params
                        onUpdateParams(state.params.copy(blurIntensity = value), false)
                    },
                    onValueChangeFinished = {
                        sliderStartParams?.let { onCommitSliderCheckpoint(it) }
                        sliderStartParams = null
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = CyanAccent,
                        activeTrackColor = CyanAccent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .height(28.dp)
                        .testTag("editor_blur_slider")
                )

                // Effect Selection Strip (20 Effects with thumbnails)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(BlurEffectsLibrary.allEffects, key = { it.id }) { preset ->
                        val selected = preset.id == state.params.effectId
                        val thumb = state.effectThumbnails[preset.id]
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectEffect(preset) }
                                .padding(2.dp)
                                .testTag("editor_effect_${preset.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) CyanAccent else Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = preset.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(CyanAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.Black,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = preset.shortName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) CyanAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Bottom Action Row: Background Settings, Reset, Apply
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showAdjustmentsSheet = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("editor_adjustments_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Adjust", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onReset,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("editor_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset edits",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }

                    Button(
                        onClick = onApplyPreview,
                        enabled = state.previewBitmap != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanAccent,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(48.dp)
                            .pressScale()
                            .testTag("editor_apply_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Background Settings & Full Color Grading Bottom Sheet
    if (showAdjustmentsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAdjustmentsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Color & Background Settings",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                AdjustmentSliderRow(
                    label = "Brightness",
                    valueText = "${(state.params.brightness * 100).roundToInt()}",
                    value = state.params.brightness,
                    range = -1f..1f,
                    onValueChange = { onUpdateParams(state.params.copy(brightness = it), false) },
                    onFinish = { onUpdateParams(state.params, true) }
                )
                AdjustmentSliderRow(
                    label = "Contrast",
                    valueText = String.format("%.2fx", state.params.contrast),
                    value = state.params.contrast,
                    range = 0.5f..1.8f,
                    onValueChange = { onUpdateParams(state.params.copy(contrast = it), false) },
                    onFinish = { onUpdateParams(state.params, true) }
                )
                AdjustmentSliderRow(
                    label = "Saturation",
                    valueText = "${(state.params.saturation * 100).roundToInt()}%",
                    value = state.params.saturation,
                    range = 0f..2f,
                    onValueChange = { onUpdateParams(state.params.copy(saturation = it), false) },
                    onFinish = { onUpdateParams(state.params, true) }
                )
                AdjustmentSliderRow(
                    label = "Exposure",
                    valueText = String.format("%+.2f EV", state.params.exposure),
                    value = state.params.exposure,
                    range = -1f..1f,
                    onValueChange = { onUpdateParams(state.params.copy(exposure = it), false) },
                    onFinish = { onUpdateParams(state.params, true) }
                )
                AdjustmentSliderRow(
                    label = "Temperature",
                    valueText = if (state.params.temperature >= 0) "Warm ${(state.params.temperature * 100).roundToInt()}" else "Cool ${(-state.params.temperature * 100).roundToInt()}",
                    value = state.params.temperature,
                    range = -1f..1f,
                    onValueChange = { onUpdateParams(state.params.copy(temperature = it), false) },
                    onFinish = { onUpdateParams(state.params, true) }
                )
                AdjustmentSliderRow(
                    label = "Vignette",
                    valueText = "${(state.params.vignette * 100).roundToInt()}%",
                    value = state.params.vignette,
                    range = 0f..1f,
                    onValueChange = { onUpdateParams(state.params.copy(vignette = it), false) },
                    onFinish = { onUpdateParams(state.params, true) }
                )
                AdjustmentSliderRow(
                    label = "Background Dimming",
                    valueText = "${(state.params.backgroundDimming * 100).roundToInt()}%",
                    value = state.params.backgroundDimming,
                    range = 0f..0.85f,
                    onValueChange = { onUpdateParams(state.params.copy(backgroundDimming = it), false) },
                    onFinish = { onUpdateParams(state.params, true) }
                )

                if (state.params.blurMode != BlurMode.FULL_BLUR) {
                    AdjustmentSliderRow(
                        label = "Edge Refinement",
                        valueText = "${(state.params.edgeRefinement * 100).roundToInt()}%",
                        value = state.params.edgeRefinement,
                        range = 0f..1f,
                        onValueChange = { onUpdateParams(state.params.copy(edgeRefinement = it), false) },
                        onFinish = { onUpdateParams(state.params, true) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Protect Subject Face & Body", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = state.params.protectSubject,
                            onCheckedChange = { onUpdateParams(state.params.copy(protectSubject = it), true) }
                        )
                    }
                    if (state.params.blurMode == BlurMode.DEPTH) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Depth Clock Overlap Simulation", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = state.params.depthClockOverlap,
                                onCheckedChange = { onUpdateParams(state.params.copy(depthClockOverlap = it), true) }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun MaskToolChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) CyanAccent else Color.White.copy(alpha = 0.1f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.Black else Color.White,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AdjustmentSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onFinish: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = CyanAccent)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onFinish,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = CyanAccent,
                activeTrackColor = CyanAccent
            )
        )
    }
}
