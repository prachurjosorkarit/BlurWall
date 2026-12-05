package com.example.model

enum class BlurMode(val title: String) {
    FULL_BLUR("Full Blur"),
    PORTRAIT_BLUR("Portrait"),
    DEPTH("Depth")
}

enum class BlurEffectType {
    IOS_GAUSSIAN,
    FROSTED_GLASS,
    DSLR_PORTRAIT,
    SOFT_FOCUS,
    CINEMATIC,
    BACKGROUND_BLUR,
    RADIAL_BLUR,
    GRADIENT_BLUR,
    DARK_GLASS,
    LIGHT_GLASS,
    DREAM_BLUR,
    BOKEH_BLUR,
    MOTION_SOFT,
    VINTAGE_SOFT,
    NEON_GLASS,
    DEPTH_INSPIRED,
    MINIMAL_BLUR,
    PREMIUM_IOS,
    SMOOTH_BACKGROUND,
    CUSTOM_BLUR
}

data class BlurEffectPreset(
    val id: String,
    val name: String,
    val shortName: String,
    val description: String,
    val type: BlurEffectType,
    val recommendedMode: BlurMode,
    val defaultIntensity: Float,
    val defaultDimming: Float = 0f,
    val defaultSaturation: Float = 1f,
    val defaultContrast: Float = 1f,
    val defaultTemperature: Float = 0f,
    val defaultVignette: Float = 0f,
    val isPopular: Boolean = false
)

object BlurEffectsLibrary {
    val allEffects: List<BlurEffectPreset> = listOf(
        BlurEffectPreset(
            id = "ios_gaussian",
            name = "iOS Gaussian Blur",
            shortName = "iOS Gauss",
            description = "Silky full-screen Gaussian blur calibrated for clean home screens.",
            type = BlurEffectType.IOS_GAUSSIAN,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 48f,
            defaultSaturation = 1.08f,
            isPopular = true
        ),
        BlurEffectPreset(
            id = "frosted_glass",
            name = "Frosted Glass",
            shortName = "Frosted",
            description = "Apple-style translucent frosted pane with micro-diffusion grain.",
            type = BlurEffectType.FROSTED_GLASS,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 62f,
            defaultDimming = 0.14f,
            defaultSaturation = 1.15f,
            isPopular = true
        ),
        BlurEffectPreset(
            id = "dslr_portrait",
            name = "DSLR Portrait Blur",
            shortName = "DSLR f/1.4",
            description = "Keeps the detected subject tack-sharp while melting the background.",
            type = BlurEffectType.DSLR_PORTRAIT,
            recommendedMode = BlurMode.PORTRAIT_BLUR,
            defaultIntensity = 58f,
            defaultContrast = 1.06f,
            isPopular = true
        ),
        BlurEffectPreset(
            id = "soft_focus",
            name = "Soft Focus",
            shortName = "Soft Focus",
            description = "Gentle optical bloom blended over crisp underlying detail.",
            type = BlurEffectType.SOFT_FOCUS,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 36f,
            defaultSaturation = 1.05f
        ),
        BlurEffectPreset(
            id = "cinematic_blur",
            name = "Cinematic Blur",
            shortName = "Cinematic",
            description = "Anamorphic moody contrast with deep twilight vignette.",
            type = BlurEffectType.CINEMATIC,
            recommendedMode = BlurMode.PORTRAIT_BLUR,
            defaultIntensity = 55f,
            defaultContrast = 1.16f,
            defaultTemperature = -0.15f,
            defaultVignette = 0.42f,
            isPopular = true
        ),
        BlurEffectPreset(
            id = "background_blur",
            name = "Background Blur",
            shortName = "Bg Blur",
            description = "Balanced background separation for uncluttered app icons.",
            type = BlurEffectType.BACKGROUND_BLUR,
            recommendedMode = BlurMode.PORTRAIT_BLUR,
            defaultIntensity = 50f
        ),
        BlurEffectPreset(
            id = "radial_blur",
            name = "Radial Blur",
            shortName = "Radial",
            description = "Crisp focal center fading smoothly into blurred outer edges.",
            type = BlurEffectType.RADIAL_BLUR,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 56f,
            defaultVignette = 0.25f
        ),
        BlurEffectPreset(
            id = "gradient_blur",
            name = "Gradient Blur",
            shortName = "Gradient",
            description = "Progressive top-to-bottom blur ideal for lock-screen clock legibility.",
            type = BlurEffectType.GRADIENT_BLUR,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 60f
        ),
        BlurEffectPreset(
            id = "dark_glass",
            name = "Dark Glass",
            shortName = "Dark Glass",
            description = "Smoked obsidian glass finish with rich contrast for OLED displays.",
            type = BlurEffectType.DARK_GLASS,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 54f,
            defaultDimming = 0.36f,
            defaultContrast = 1.12f,
            isPopular = true
        ),
        BlurEffectPreset(
            id = "light_glass",
            name = "Light Glass",
            shortName = "Light Glass",
            description = "Airy bright frosted veil inspired by iOS light-mode lock screens.",
            type = BlurEffectType.LIGHT_GLASS,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 52f,
            defaultSaturation = 0.92f
        ),
        BlurEffectPreset(
            id = "dream_blur",
            name = "Dream Blur",
            shortName = "Dream",
            description = "Ethereal pastel highlight halo with luminous soft glow.",
            type = BlurEffectType.DREAM_BLUR,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 44f,
            defaultSaturation = 1.22f,
            defaultTemperature = 0.14f
        ),
        BlurEffectPreset(
            id = "bokeh_blur",
            name = "Bokeh Blur",
            shortName = "Bokeh",
            description = "Luminous specular bokeh discs layered over creamy background blur.",
            type = BlurEffectType.BOKEH_BLUR,
            recommendedMode = BlurMode.PORTRAIT_BLUR,
            defaultIntensity = 65f,
            defaultContrast = 1.08f,
            isPopular = true
        ),
        BlurEffectPreset(
            id = "motion_soft_blur",
            name = "Motion-inspired Soft Blur",
            shortName = "Motion",
            description = "Directional velocity sweep blended with silky horizontal softness.",
            type = BlurEffectType.MOTION_SOFT,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 46f
        ),
        BlurEffectPreset(
            id = "vintage_soft_focus",
            name = "Vintage Soft Focus",
            shortName = "Vintage",
            description = "Warm analog film halation with gentle muted shadows and vignette.",
            type = BlurEffectType.VINTAGE_SOFT,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 38f,
            defaultTemperature = 0.28f,
            defaultSaturation = 0.85f,
            defaultVignette = 0.35f
        ),
        BlurEffectPreset(
            id = "neon_glass_blur",
            name = "Neon Glass Blur",
            shortName = "Neon Glass",
            description = "Vivid cyan-magenta edge refraction over deep frosted glass.",
            type = BlurEffectType.NEON_GLASS,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 58f,
            defaultSaturation = 1.38f,
            defaultContrast = 1.15f,
            isPopular = true
        ),
        BlurEffectPreset(
            id = "depth_inspired_blur",
            name = "Depth-inspired Blur",
            shortName = "Depth",
            description = "Foreground subject separation tuned for spatial lock-screen previews.",
            type = BlurEffectType.DEPTH_INSPIRED,
            recommendedMode = BlurMode.DEPTH,
            defaultIntensity = 52f,
            defaultContrast = 1.08f,
            isPopular = true
        ),
        BlurEffectPreset(
            id = "minimal_blur",
            name = "Minimal Blur",
            shortName = "Minimal",
            description = "Ultra-subtle atmospheric haze that preserves composition.",
            type = BlurEffectType.MINIMAL_BLUR,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 22f
        ),
        BlurEffectPreset(
            id = "premium_ios_blur",
            name = "Premium iOS Blur",
            shortName = "Pro iOS",
            description = "Signature multi-stage vibrant blur with balanced contrast & glow.",
            type = BlurEffectType.PREMIUM_IOS,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 64f,
            defaultSaturation = 1.24f,
            defaultDimming = 0.10f,
            isPopular = true
        ),
        BlurEffectPreset(
            id = "smooth_background_blur",
            name = "Smooth Background Blur",
            shortName = "Smooth Bg",
            description = "Feathered subject edge protection with ultra-creamy backdrop.",
            type = BlurEffectType.SMOOTH_BACKGROUND,
            recommendedMode = BlurMode.PORTRAIT_BLUR,
            defaultIntensity = 60f
        ),
        BlurEffectPreset(
            id = "custom_blur",
            name = "Custom Blur",
            shortName = "Custom",
            description = "Start clean and dial every color, blur, and glass slider manually.",
            type = BlurEffectType.CUSTOM_BLUR,
            recommendedMode = BlurMode.FULL_BLUR,
            defaultIntensity = 40f
        )
    )

    fun byId(id: String): BlurEffectPreset =
        allEffects.firstOrNull { it.id == id } ?: allEffects.first()
}
