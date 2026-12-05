package com.example.model

enum class ImageQuality(val label: String, val jpegQuality: Int) {
    STANDARD("Balanced (90%)", 90),
    HIGH("High (96%)", 96),
    LOSSLESS("Lossless PNG", 100)
}

enum class ExportResolution(val label: String, val maxLongEdgePx: Int) {
    HD_1080P("1080 × 2400 (Full HD+)", 2400),
    QHD_1440P("1440 × 3200 (QHD+)", 3200),
    UHD_4K("2160 × 3840 (4K)", 3840),
    ORIGINAL("Original Sensor Size", Int.MAX_VALUE)
}

data class UserSettings(
    val themeMode: com.example.ui.theme.AppThemeMode = com.example.ui.theme.AppThemeMode.AMOLED_DARK,
    val imageQuality: ImageQuality = ImageQuality.HIGH,
    val exportResolution: ExportResolution = ExportResolution.QHD_1440P,
    val gpuAcceleration: Boolean = true
)
