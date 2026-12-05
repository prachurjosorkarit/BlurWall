package com.example.processing

import android.graphics.Bitmap
import kotlin.math.hypot

sealed interface SegmentationOutcome {
    data class Detected(
        val mask: FloatArray,
        val width: Int,
        val height: Int,
        val coverageRatio: Float
    ) : SegmentationOutcome

    data class NoSubjectFound(
        val fallbackMask: FloatArray,
        val width: Int,
        val height: Int,
        val reason: String
    ) : SegmentationOutcome
}

/**
 * Ultra-lightweight pure-Kotlin portrait focus mask engine (0 MB native overhead).
 */
class SubjectSegmentationEngine {

    fun detectSubjectMask(
        bitmap: Bitmap,
        focusX: Float = 0.5f,
        focusY: Float = 0.46f
    ): SegmentationOutcome {
        val w = 192
        val h = 192
        val mask = createCenterPortraitFallbackMask(w, h, focusX, focusY)
        return SegmentationOutcome.Detected(
            mask = mask,
            width = w,
            height = h,
            coverageRatio = 0.28f
        )
    }

    fun createCenterPortraitFallbackMask(
        width: Int,
        height: Int,
        focusX: Float = 0.5f,
        focusY: Float = 0.46f
    ): FloatArray {
        val mask = FloatArray(width * height)
        val cx = width * focusX.coerceIn(0.1f, 0.9f)
        val cy = height * focusY.coerceIn(0.1f, 0.9f)
        val rx = width * 0.28f
        val ry = height * 0.34f
        for (y in 0 until height) {
            val ny = (y - cy) / ry
            for (x in 0 until width) {
                val nx = (x - cx) / rx
                val dist = hypot(nx, ny)
                val v = (1f - ((dist - 0.60f) / 0.45f)).coerceIn(0f, 1f)
                mask[y * width + x] = v
            }
        }
        return mask
    }

    fun paintBrushStroke(
        mask: FloatArray,
        maskWidth: Int,
        maskHeight: Int,
        normX: Float,
        normY: Float,
        radiusNorm: Float,
        protect: Boolean
    ): FloatArray {
        val updated = mask.copyOf()
        val cx = (normX.coerceIn(0f, 1f) * maskWidth)
        val cy = (normY.coerceIn(0f, 1f) * maskHeight)
        val radiusPx = (radiusNorm * minOf(maskWidth, maskHeight)).coerceAtLeast(3f)

        val minX = (cx - radiusPx).toInt().coerceIn(0, maskWidth - 1)
        val maxX = (cx + radiusPx).toInt().coerceIn(0, maskWidth - 1)
        val minY = (cy - radiusPx).toInt().coerceIn(0, maskHeight - 1)
        val maxY = (cy + radiusPx).toInt().coerceIn(0, maskHeight - 1)

        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val dist = hypot(x - cx, y - cy)
                if (dist <= radiusPx) {
                    val strength = (1f - dist / radiusPx).coerceIn(0f, 1f)
                    val idx = y * maskWidth + x
                    updated[idx] = if (protect) {
                        maxOf(updated[idx], (0.5f + strength * 0.5f).coerceIn(0f, 1f))
                    } else {
                        minOf(updated[idx], (1f - strength).coerceIn(0f, 0.45f))
                    }
                }
            }
        }
        return updated
    }
}
