package com.example.model

import androidx.annotation.DrawableRes

enum class GalleryCategory(val label: String) {
    ALL("All"),
    ABSTRACT("Abstract"),
    NATURE("Nature"),
    AMOLED("AMOLED"),
    MINIMAL("Minimal"),
    GRADIENT("Gradient"),
    IOS_STYLE("iOS Style"),
    GLASS("Glass"),
    PORTRAIT("Portrait"),
    DARK("Dark"),
    PREMIUM("Premium")
}

enum class ProceduralWallpaperStyle {
    IOS_MESH_CYAN_BLUE,
    LIQUID_GLASS_ORBS,
    MINIMAL_HORIZON_DUSK,
    DARK_CARBON_SILK,
    PREMIUM_AURORA_SILK,
    GRADIENT_COBALT_WAVE,
    GLASS_PRISM_STACK,
    DARK_ECLIPSE_RING
}

enum class GallerySortOrder(val label: String) {
    FEATURED("Featured"),
    NAME_ASC("Name A–Z"),
    CATEGORY("Category")
}

data class CuratedWallpaper(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: GalleryCategory,
    @DrawableRes val drawableResId: Int? = null,
    val proceduralStyle: ProceduralWallpaperStyle? = null,
    val recommendedEffectId: String,
    val supportsPortraitDepth: Boolean = false
)
