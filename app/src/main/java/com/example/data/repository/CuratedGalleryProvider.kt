package com.example.data.repository

import com.example.R
import com.example.model.CuratedWallpaper
import com.example.model.GalleryCategory
import com.example.model.ProceduralWallpaperStyle

object CuratedGalleryProvider {
    val curatedWallpapers: List<CuratedWallpaper> = listOf(
        CuratedWallpaper(
            id = "curated_abstract_aurora",
            title = "Cyan Silk Ribbon",
            subtitle = "Liquid Glass Flow",
            category = GalleryCategory.ABSTRACT,
            drawableResId = R.drawable.img_wall_abstract_aurora,
            recommendedEffectId = "frosted_glass"
        ),
        CuratedWallpaper(
            id = "curated_nature_alpine",
            title = "Alpine Mirror Dusk",
            subtitle = "Highland Mist & Sky",
            category = GalleryCategory.NATURE,
            drawableResId = R.drawable.img_wall_nature_alpine,
            recommendedEffectId = "ios_gaussian"
        ),
        CuratedWallpaper(
            id = "curated_amoled_prism",
            title = "Refractive Prism",
            subtitle = "Pure #000000 Caustics",
            category = GalleryCategory.AMOLED,
            drawableResId = R.drawable.img_wall_amoled_prism,
            recommendedEffectId = "dark_glass"
        ),
        CuratedWallpaper(
            id = "curated_portrait_sculpture",
            title = "Frosted Bust Studio",
            subtitle = "Subject Depth Ready",
            category = GalleryCategory.PORTRAIT,
            drawableResId = R.drawable.img_wall_portrait_sculpture,
            recommendedEffectId = "dslr_portrait",
            supportsPortraitDepth = true
        ),
        CuratedWallpaper(
            id = "curated_ios_mesh",
            title = "iOS Mesh Cyan",
            subtitle = "Electric Sphere Bloom",
            category = GalleryCategory.IOS_STYLE,
            proceduralStyle = ProceduralWallpaperStyle.IOS_MESH_CYAN_BLUE,
            recommendedEffectId = "premium_ios_blur"
        ),
        CuratedWallpaper(
            id = "curated_glass_orbs",
            title = "Liquid Glass Orbs",
            subtitle = "Translucent Refraction",
            category = GalleryCategory.GLASS,
            proceduralStyle = ProceduralWallpaperStyle.LIQUID_GLASS_ORBS,
            recommendedEffectId = "frosted_glass"
        ),
        CuratedWallpaper(
            id = "curated_minimal_horizon",
            title = "Minimal Horizon",
            subtitle = "Subtle Slate Dawn",
            category = GalleryCategory.MINIMAL,
            proceduralStyle = ProceduralWallpaperStyle.MINIMAL_HORIZON_DUSK,
            recommendedEffectId = "minimal_blur"
        ),
        CuratedWallpaper(
            id = "curated_gradient_cobalt",
            title = "Cobalt Flow Wave",
            subtitle = "Smooth Dual Gradient",
            category = GalleryCategory.GRADIENT,
            proceduralStyle = ProceduralWallpaperStyle.GRADIENT_COBALT_WAVE,
            recommendedEffectId = "gradient_blur"
        ),
        CuratedWallpaper(
            id = "curated_dark_carbon",
            title = "Obsidian Carbon Silk",
            subtitle = "Deep Smoked Glass",
            category = GalleryCategory.DARK,
            proceduralStyle = ProceduralWallpaperStyle.DARK_CARBON_SILK,
            recommendedEffectId = "dark_glass"
        ),
        CuratedWallpaper(
            id = "curated_premium_aurora",
            title = "Aurora Pro Halo",
            subtitle = "Studio Signature",
            category = GalleryCategory.PREMIUM,
            proceduralStyle = ProceduralWallpaperStyle.PREMIUM_AURORA_SILK,
            recommendedEffectId = "neon_glass_blur"
        ),
        CuratedWallpaper(
            id = "curated_glass_prism_stack",
            title = "Frosted Prism Stack",
            subtitle = "Layered Specular Planes",
            category = GalleryCategory.GLASS,
            proceduralStyle = ProceduralWallpaperStyle.GLASS_PRISM_STACK,
            recommendedEffectId = "light_glass"
        ),
        CuratedWallpaper(
            id = "curated_dark_eclipse",
            title = "Cyan Solar Eclipse",
            subtitle = "Radial Halo Void",
            category = GalleryCategory.AMOLED,
            proceduralStyle = ProceduralWallpaperStyle.DARK_ECLIPSE_RING,
            recommendedEffectId = "radial_blur"
        )
    )
}
