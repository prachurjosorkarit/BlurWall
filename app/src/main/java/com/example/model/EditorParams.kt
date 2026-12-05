package com.example.model

data class EditorParams(
    val blurMode: BlurMode = BlurMode.FULL_BLUR,
    val effectId: String = "ios_gaussian",
    val blurIntensity: Float = 48f,          // 0..100
    val brightness: Float = 0f,              // -1..1
    val contrast: Float = 1f,                // 0.5..1.8
    val saturation: Float = 1f,              // 0..2
    val exposure: Float = 0f,                // -1..1
    val temperature: Float = 0f,             // -1..1
    val vignette: Float = 0f,                // 0..1
    val backgroundDimming: Float = 0f,       // 0..0.85
    val edgeRefinement: Float = 0.55f,       // 0..1
    val protectSubject: Boolean = true,
    val depthClockOverlap: Boolean = true
) {
    companion object {
        fun fromPreset(preset: BlurEffectPreset, modeOverride: BlurMode? = null): EditorParams {
            val chosenMode = modeOverride ?: preset.recommendedMode
            return EditorParams(
                blurMode = chosenMode,
                effectId = preset.id,
                blurIntensity = preset.defaultIntensity,
                contrast = preset.defaultContrast,
                saturation = preset.defaultSaturation,
                temperature = preset.defaultTemperature,
                vignette = preset.defaultVignette,
                backgroundDimming = preset.defaultDimming,
                protectSubject = chosenMode != BlurMode.FULL_BLUR,
                depthClockOverlap = chosenMode == BlurMode.DEPTH
            )
        }
    }
}
