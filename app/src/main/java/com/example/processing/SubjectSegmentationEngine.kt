package com.example.processing

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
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

class SubjectSegmentationEngine {
    private val segmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        Segmentation.getClient(options)
    }

    suspend fun detectSubjectMask(bitmap: Bitmap): SegmentationOutcome = withContext(Dispatchers.Default) {
        try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val result = suspendCancellableCoroutine { cont ->
                segmenter.process(inputImage)
                    .addOnSuccessListener { segMask ->
                        if (cont.isActive) cont.resume(Result.success(segMask))
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resume(Result.failure(err))
                    }
            }

            val segMask = result.getOrNull()
            if (segMask == null) {
                val fb = createCenterPortraitFallbackMask(256, 256)
                return@withContext SegmentationOutcome.NoSubjectFound(
                    fallbackMask = fb,
                    width = 256,
                    height = 256,
                    reason = "Automatic detection unavailable. Switched to manual subject focus mask — paint or adjust freely."
                )
            }

            val maskW = segMask.width
            val maskH = segMask.height
            val buffer = segMask.buffer
            buffer.rewind()
            val raw = FloatArray(maskW * maskH)
            var subjectCount = 0
            for (i in raw.indices) {
                val conf = buffer.float.coerceIn(0f, 1f)
                raw[i] = conf
                if (conf >= 0.5f) subjectCount++
            }

            val coverage = subjectCount.toFloat() / raw.size.coerceAtLeast(1)
            if (coverage < 0.03f || coverage > 0.94f) {
                val fb = createCenterPortraitFallbackMask(maskW, maskH)
                return@withContext SegmentationOutcome.NoSubjectFound(
                    fallbackMask = fb,
                    width = maskW,
                    height = maskH,
                    reason = "No clear person detected. Using smart center subject mask — use Manual Brush to refine."
                )
            }

            val smoothed = smoothMask3x3(raw, maskW, maskH)
            SegmentationOutcome.Detected(
                mask = smoothed,
                width = maskW,
                height = maskH,
                coverageRatio = coverage
            )
        } catch (_: Throwable) {
            val fb = createCenterPortraitFallbackMask(256, 256)
            SegmentationOutcome.NoSubjectFound(
                fallbackMask = fb,
                width = 256,
                height = 256,
                reason = "Offline segmentation fallback active. Use Manual Brush to paint subject protection."
            )
        }
    }

    fun createCenterPortraitFallbackMask(width: Int, height: Int): FloatArray {
        val mask = FloatArray(width * height)
        val cx = width * 0.5f
        val cy = height * 0.48f
        val rx = width * 0.28f
        val ry = height * 0.34f
        for (y in 0 until height) {
            val ny = (y - cy) / ry
            for (x in 0 until width) {
                val nx = (x - cx) / rx
                val dist = hypot(nx, ny)
                val v = (1f - ((dist - 0.65f) / 0.45f)).coerceIn(0f, 1f)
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

    private fun smoothMask3x3(src: FloatArray, w: Int, h: Int): FloatArray {
        val dst = FloatArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0f
                var weightSum = 0f
                for (ky in -1..1) {
                    val sy = (y + ky).coerceIn(0, h - 1)
                    for (kx in -1..1) {
                        val sx = (x + kx).coerceIn(0, w - 1)
                        val weight = if (kx == 0 && ky == 0) 4f else if (kx == 0 || ky == 0) 2f else 1f
                        sum += src[sy * w + sx] * weight
                        weightSum += weight
                    }
                }
                dst[y * w + x] = (sum / weightSum).coerceIn(0f, 1f)
            }
        }
        return dst
    }
}
