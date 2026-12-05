package com.example.processing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.HardwareRenderer
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.media.ImageReader
import android.os.Build
import androidx.annotation.RequiresApi
import com.example.model.BlurEffectPreset
import com.example.model.BlurEffectType
import com.example.model.BlurEffectsLibrary
import com.example.model.BlurMode
import com.example.model.EditorParams
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

object BlurEngine {

    /**
     * Renders a complete non-destructive edit from [source] according to [params].
     * Optionally uses [subjectMask] (values 0f..1f per pixel at [maskWidth] x [maskHeight])
     * when blurMode is PORTRAIT_BLUR or DEPTH.
     */
    fun processBitmap(
        source: Bitmap,
        params: EditorParams,
        subjectMask: FloatArray? = null,
        maskWidth: Int = 0,
        maskHeight: Int = 0,
        useGpuWhenAvailable: Boolean = true
    ): Bitmap {
        val preset = BlurEffectsLibrary.byId(params.effectId)
        val width = source.width
        val height = source.height
        val safeSource = if (source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false)
        }

        // Convert 0..100 intensity to pixel radius proportional to image resolution
        val scaleFactor = max(width, height) / 1080f
        val baseRadius = ((params.blurIntensity / 100f) * 44f * scaleFactor).roundToInt().coerceIn(0, 90)

        // Step 1: Produce blurred background bitmap according to effect type
        val blurredBitmap: Bitmap = if (baseRadius <= 0 && preset.type != BlurEffectType.VINTAGE_SOFT) {
            safeSource.copy(Bitmap.Config.ARGB_8888, true)
        } else {
            when (preset.type) {
                BlurEffectType.MOTION_SOFT -> {
                    applyDirectionalMotionBlur(safeSource, max(1, (baseRadius * 1.15f).roundToInt()))
                }
                BlurEffectType.BOKEH_BLUR -> {
                    val boosted = boostSpecularHighlights(safeSource, params.blurIntensity / 100f)
                    val out = applyGaussianBlur(boosted, max(1, baseRadius), useGpuWhenAvailable)
                    if (boosted !== safeSource) boosted.recycle()
                    out
                }
                else -> {
                    applyGaussianBlur(safeSource, max(1, baseRadius), useGpuWhenAvailable)
                }
            }
        }

        // Step 2: Apply effect-specific optical compositing (Radial, Gradient, SoftFocus, Dream, Glass, etc.)
        val stylized = applyEffectStylization(
            original = safeSource,
            blurred = blurredBitmap,
            preset = preset,
            params = params
        )
        if (blurredBitmap !== stylized) {
            blurredBitmap.recycle()
        }

        // Step 3: Subject protection for Portrait & Depth modes
        val composited = if (
            params.blurMode != BlurMode.FULL_BLUR &&
            params.protectSubject &&
            subjectMask != null &&
            maskWidth > 0 &&
            maskHeight > 0
        ) {
            compositeWithSubjectMask(
                original = safeSource,
                background = stylized,
                mask = subjectMask,
                maskWidth = maskWidth,
                maskHeight = maskHeight,
                edgeRefinement = params.edgeRefinement,
                backgroundDimming = params.backgroundDimming
            ).also {
                if (stylized !== it) stylized.recycle()
            }
        } else {
            if (params.backgroundDimming > 0.005f) {
                applyDimOverlay(stylized, params.backgroundDimming)
            } else {
                stylized
            }
        }

        // Step 4: Non-destructive color grading (Brightness, Contrast, Saturation, Exposure, Temperature) + Vignette
        val finalBitmap = applyColorGradingAndVignette(composited, params)
        if (composited !== finalBitmap) {
            composited.recycle()
        }
        if (safeSource !== source && safeSource !== finalBitmap) {
            safeSource.recycle()
        }
        return finalBitmap
    }

    /**
     * Extracts a transparent foreground cutout bitmap for Depth lock-screen clock overlap preview.
     */
    fun extractForegroundCutout(
        source: Bitmap,
        subjectMask: FloatArray,
        maskWidth: Int,
        maskHeight: Int,
        edgeRefinement: Float = 0.55f
    ): Bitmap {
        val width = source.width
        val height = source.height
        val srcPixels = IntArray(width * height)
        source.getPixels(srcPixels, 0, width, 0, 0, width, height)

        val outPixels = IntArray(width * height)
        val featherWidth = 0.14f + (1f - edgeRefinement) * 0.18f
        val threshold = 0.50f

        for (y in 0 until height) {
            val my = (y * maskHeight / height).coerceIn(0, maskHeight - 1)
            val rowOffset = y * width
            val maskRowOffset = my * maskWidth
            for (x in 0 until width) {
                val mx = (x * maskWidth / width).coerceIn(0, maskWidth - 1)
                val conf = subjectMask[maskRowOffset + mx]
                val alphaFactor = smoothStep(threshold - featherWidth, threshold + featherWidth, conf)
                val px = srcPixels[rowOffset + x]
                val origA = (px ushr 24) and 0xFF
                val newA = (origA * alphaFactor).roundToInt().coerceIn(0, 255)
                outPixels[rowOffset + x] = (newA shl 24) or (px and 0x00FFFFFF)
            }
        }

        return Bitmap.createBitmap(outPixels, width, height, Bitmap.Config.ARGB_8888)
    }

    @Volatile
    private var gpuOffscreenReadbackAvailable: Boolean = true

    /**
     * Real Gaussian Blur: tries GPU RenderEffect on API 31+ if enabled and supported,
     * falling back automatically to fast 3-pass separable Gaussian blur.
     */
    fun applyGaussianBlur(
        source: Bitmap,
        radius: Int,
        useGpuWhenAvailable: Boolean = true
    ): Bitmap {
        if (radius <= 0) return source.copy(Bitmap.Config.ARGB_8888, true)
        if (
            useGpuWhenAvailable &&
            gpuOffscreenReadbackAvailable &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !isSoftwareEmulator()
        ) {
            val gpuResult = runCatching {
                applyGpuRenderEffectBlur(source, radius.toFloat())
            }.getOrNull()
            if (gpuResult != null) return gpuResult
            gpuOffscreenReadbackAvailable = false
        }
        return applySeparableGaussianBlur(source, radius)
    }

    private fun isSoftwareEmulator(): Boolean {
        val hw = Build.HARDWARE.lowercase()
        val fp = Build.FINGERPRINT.lowercase()
        return hw.contains("ranchu") || hw.contains("goldfish") || fp.contains("emulator") || fp.contains("generic")
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun applyGpuRenderEffectBlur(source: Bitmap, radius: Float): Bitmap? {
        val width = source.width
        val height = source.height
        if (width <= 0 || height <= 0) return null
        val usage = android.hardware.HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or
            android.hardware.HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or
            android.hardware.HardwareBuffer.USAGE_CPU_READ_OFTEN
        if (!android.hardware.HardwareBuffer.isSupported(
                width,
                height,
                android.hardware.HardwareBuffer.RGBA_8888,
                1,
                usage
            )
        ) {
            return null
        }

        val sigma = (radius * 0.65f).coerceIn(0.5f, 80f)

        val imageReader = ImageReader.newInstance(
            width,
            height,
            android.graphics.PixelFormat.RGBA_8888,
            1,
            usage
        )
        val hardwareRenderer = HardwareRenderer()
        val renderNode = RenderNode("BlurWallGaussianNode")
        try {
            hardwareRenderer.setSurface(imageReader.surface)
            hardwareRenderer.setContentRoot(renderNode)
            renderNode.setPosition(0, 0, width, height)
            renderNode.setRenderEffect(
                RenderEffect.createBlurEffect(sigma, sigma, Shader.TileMode.CLAMP)
            )
            val canvas = renderNode.beginRecording()
            canvas.drawBitmap(source, 0f, 0f, null)
            renderNode.endRecording()

            hardwareRenderer.createRenderRequest()
                .setWaitForPresent(true)
                .syncAndDraw()

            val image = imageReader.acquireNextImage() ?: return null
            image.use { img ->
                val hb = img.hardwareBuffer ?: return null
                hb.use { hardwareBuffer ->
                    val hwBitmap = Bitmap.wrapHardwareBuffer(
                        hardwareBuffer,
                        android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB)
                    ) ?: return null
                    val mutableCopy = hwBitmap.copy(Bitmap.Config.ARGB_8888, true)
                    hwBitmap.recycle()
                    return mutableCopy
                }
            }
        } catch (_: Throwable) {
            return null
        } finally {
            renderNode.discardDisplayList()
            hardwareRenderer.destroy()
            imageReader.close()
        }
    }

    /**
     * Genuine O(W*H) 3-pass separable box-to-Gaussian blur using sliding prefix sums.
     * Converges to true Gaussian convolution with zero allocation overhead per pixel.
     */
    fun applySeparableGaussianBlur(source: Bitmap, radius: Int): Bitmap {
        val w = source.width
        val h = source.height
        val safeRadius = radius.coerceIn(1, max(1, min(w, h) / 2))
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val dst = IntArray(w * h)

        // Compute 3 box radii whose variances sum to Gaussian variance
        val boxes = boxesForGaussian(safeRadius.toFloat(), 3)
        var currentSrc = src
        var currentDst = dst
        for (boxSize in boxes) {
            val r = (boxSize - 1) / 2
            if (r > 0) {
                boxBlurHorizontal(currentSrc, currentDst, w, h, r)
                boxBlurVertical(currentDst, currentSrc, w, h, r)
            }
        }
        return Bitmap.createBitmap(currentSrc, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun boxesForGaussian(sigma: Float, n: Int): IntArray {
        val wIdeal = sqrt((12.0 * sigma * sigma / n) + 1.0)
        var wl = wIdeal.toInt()
        if (wl % 2 == 0) wl--
        val wu = wl + 2
        val mIdeal = (12.0 * sigma * sigma - n * wl * wl - 4.0 * n * wl - 3.0 * n) / (-4.0 * wl - 4.0)
        val m = mIdeal.roundToInt()
        return IntArray(n) { i -> if (i < m) wl else wu }
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = r + r + 1
        for (y in 0 until h) {
            val rowOffset = y * w
            var rSum = 0
            var gSum = 0
            var bSum = 0
            var aSum = 0

            for (i in -r..r) {
                val px = src[rowOffset + i.coerceIn(0, w - 1)]
                aSum += (px ushr 24) and 0xFF
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }

            for (x in 0 until w) {
                dst[rowOffset + x] =
                    ((aSum / div) shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)

                val addIdx = (x + r + 1).coerceAtMost(w - 1)
                val remIdx = (x - r).coerceAtLeast(0)
                val addPx = src[rowOffset + addIdx]
                val remPx = src[rowOffset + remIdx]

                aSum += ((addPx ushr 24) and 0xFF) - ((remPx ushr 24) and 0xFF)
                rSum += ((addPx ushr 16) and 0xFF) - ((remPx ushr 16) and 0xFF)
                gSum += ((addPx ushr 8) and 0xFF) - ((remPx ushr 8) and 0xFF)
                bSum += (addPx and 0xFF) - (remPx and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = r + r + 1
        for (x in 0 until w) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            var aSum = 0

            for (i in -r..r) {
                val px = src[i.coerceIn(0, h - 1) * w + x]
                aSum += (px ushr 24) and 0xFF
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }

            for (y in 0 until h) {
                dst[y * w + x] =
                    ((aSum / div) shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)

                val addIdx = (y + r + 1).coerceAtMost(h - 1)
                val remIdx = (y - r).coerceAtLeast(0)
                val addPx = src[addIdx * w + x]
                val remPx = src[remIdx * w + x]

                aSum += ((addPx ushr 24) and 0xFF) - ((remPx ushr 24) and 0xFF)
                rSum += ((addPx ushr 16) and 0xFF) - ((remPx ushr 16) and 0xFF)
                gSum += ((addPx ushr 8) and 0xFF) - ((remPx ushr 8) and 0xFF)
                bSum += (addPx and 0xFF) - (remPx and 0xFF)
            }
        }
    }

    private fun applyDirectionalMotionBlur(source: Bitmap, radius: Int): Bitmap {
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val dst = IntArray(w * h)
        val r = radius.coerceIn(1, max(1, w / 3))
        // Two horizontal passes + slight vertical softening for creamy motion sweep
        boxBlurHorizontal(src, dst, w, h, r)
        boxBlurHorizontal(dst, src, w, h, max(1, r / 2))
        boxBlurVertical(src, dst, w, h, max(1, r / 6))
        return Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun boostSpecularHighlights(source: Bitmap, intensityRatio: Float): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val boost = 1f + intensityRatio * 0.85f
        for (i in pixels.indices) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            var r = (px ushr 16) and 0xFF
            var g = (px ushr 8) and 0xFF
            var b = px and 0xFF
            val luma = (0.299f * r + 0.587f * g + 0.114f * b)
            if (luma > 185f) {
                val factor = 1f + ((luma - 185f) / 70f) * (boost - 1f)
                r = (r * factor).roundToInt().coerceIn(0, 255)
                g = (g * factor).roundToInt().coerceIn(0, 255)
                b = (b * factor).roundToInt().coerceIn(0, 255)
                pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyEffectStylization(
        original: Bitmap,
        blurred: Bitmap,
        preset: BlurEffectPreset,
        params: EditorParams
    ): Bitmap {
        val w = original.width
        val h = original.height
        val intensityNorm = (params.blurIntensity / 100f).coerceIn(0f, 1f)

        return when (preset.type) {
            BlurEffectType.SOFT_FOCUS, BlurEffectType.DREAM_BLUR -> {
                val origPx = IntArray(w * h)
                val blurPx = IntArray(w * h)
                original.getPixels(origPx, 0, w, 0, 0, w, h)
                blurred.getPixels(blurPx, 0, w, 0, 0, w, h)
                val isDream = preset.type == BlurEffectType.DREAM_BLUR
                val blend = (0.35f + intensityNorm * 0.45f).coerceIn(0f, 0.85f)
                for (i in origPx.indices) {
                    val op = origPx[i]
                    val bp = blurPx[i]
                    val or = (op ushr 16) and 0xFF
                    val og = (op ushr 8) and 0xFF
                    val ob = op and 0xFF
                    val br = (bp ushr 16) and 0xFF
                    val bg = (bp ushr 8) and 0xFF
                    val bb = bp and 0xFF

                    // Screen-like optical bloom
                    val sr = 255 - ((255 - or) * (255 - br)) / 255
                    val sg = 255 - ((255 - og) * (255 - bg)) / 255
                    val sb = 255 - ((255 - ob) * (255 - bb)) / 255

                    val targetR = if (isDream) (sr * 0.65f + br * 0.35f) else (or * (1f - blend) + sr * blend)
                    val targetG = if (isDream) (sg * 0.65f + bg * 0.35f) else (og * (1f - blend) + sg * blend)
                    val targetB = if (isDream) (sb * 0.65f + bb * 0.35f) else (ob * (1f - blend) + sb * blend)

                    origPx[i] = (0xFF shl 24) or
                        (targetR.roundToInt().coerceIn(0, 255) shl 16) or
                        (targetG.roundToInt().coerceIn(0, 255) shl 8) or
                        targetB.roundToInt().coerceIn(0, 255)
                }
                Bitmap.createBitmap(origPx, w, h, Bitmap.Config.ARGB_8888)
            }

            BlurEffectType.RADIAL_BLUR -> {
                val origPx = IntArray(w * h)
                val blurPx = IntArray(w * h)
                original.getPixels(origPx, 0, w, 0, 0, w, h)
                blurred.getPixels(blurPx, 0, w, 0, 0, w, h)
                val cx = w * 0.5f
                val cy = h * 0.48f
                val maxDist = hypot(cx, cy).coerceAtLeast(1f)
                for (y in 0 until h) {
                    val dy = y - cy
                    val row = y * w
                    for (x in 0 until w) {
                        val d = hypot(x - cx, dy) / maxDist
                        val t = smoothStep(0.18f, 0.78f, d)
                        origPx[row + x] = lerpColor(origPx[row + x], blurPx[row + x], t)
                    }
                }
                Bitmap.createBitmap(origPx, w, h, Bitmap.Config.ARGB_8888)
            }

            BlurEffectType.GRADIENT_BLUR -> {
                val origPx = IntArray(w * h)
                val blurPx = IntArray(w * h)
                original.getPixels(origPx, 0, w, 0, 0, w, h)
                blurred.getPixels(blurPx, 0, w, 0, 0, w, h)
                for (y in 0 until h) {
                    val normY = y.toFloat() / h.toFloat()
                    // Frosted upper half for lock-screen clock + crisp lower subject
                    val t = 1f - smoothStep(0.22f, 0.72f, normY)
                    val row = y * w
                    for (x in 0 until w) {
                        origPx[row + x] = lerpColor(origPx[row + x], blurPx[row + x], t)
                    }
                }
                Bitmap.createBitmap(origPx, w, h, Bitmap.Config.ARGB_8888)
            }

            BlurEffectType.FROSTED_GLASS, BlurEffectType.LIGHT_GLASS, BlurEffectType.NEON_GLASS -> {
                val out = blurred.copy(Bitmap.Config.ARGB_8888, true)
                val px = IntArray(w * h)
                out.getPixels(px, 0, w, 0, 0, w, h)
                val isLight = preset.type == BlurEffectType.LIGHT_GLASS
                val isNeon = preset.type == BlurEffectType.NEON_GLASS
                // Deterministic lightweight micro-frost grain (no Random allocations)
                var seed = 1337
                for (i in px.indices) {
                    seed = (seed * 1664525 + 1013904223)
                    val noise = (((seed ushr 24) and 0xFF) - 128) * 0.055f * (0.4f + intensityNorm * 0.6f)
                    val c = px[i]
                    var r = ((c ushr 16) and 0xFF).toFloat() + noise
                    var g = ((c ushr 8) and 0xFF).toFloat() + noise
                    var b = (c and 0xFF).toFloat() + noise
                    if (isLight) {
                        val lift = 36f * intensityNorm
                        r = r * 0.85f + 255f * 0.15f + lift * 0.4f
                        g = g * 0.85f + 255f * 0.15f + lift * 0.4f
                        b = b * 0.84f + 255f * 0.16f + lift * 0.45f
                    } else if (isNeon) {
                        b = b + 18f * intensityNorm
                        g = g + 8f * intensityNorm
                    } else {
                        // Frosted glass cool luminous frost
                        r += 8f * intensityNorm
                        g += 10f * intensityNorm
                        b += 14f * intensityNorm
                    }
                    px[i] = (0xFF shl 24) or
                        (r.roundToInt().coerceIn(0, 255) shl 16) or
                        (g.roundToInt().coerceIn(0, 255) shl 8) or
                        b.roundToInt().coerceIn(0, 255)
                }
                out.setPixels(px, 0, w, 0, 0, w, h)
                out
            }

            else -> blurred
        }
    }

    private fun compositeWithSubjectMask(
        original: Bitmap,
        background: Bitmap,
        mask: FloatArray,
        maskWidth: Int,
        maskHeight: Int,
        edgeRefinement: Float,
        backgroundDimming: Float
    ): Bitmap {
        val w = original.width
        val h = original.height
        val origPx = IntArray(w * h)
        val bgPx = IntArray(w * h)
        original.getPixels(origPx, 0, w, 0, 0, w, h)
        background.getPixels(bgPx, 0, w, 0, 0, w, h)

        val feather = 0.14f + (1f - edgeRefinement.coerceIn(0f, 1f)) * 0.22f
        val dimFactor = (1f - backgroundDimming.coerceIn(0f, 0.85f))

        for (y in 0 until h) {
            val my = (y * maskHeight / h).coerceIn(0, maskHeight - 1)
            val rowOffset = y * w
            val maskRowOffset = my * maskWidth
            for (x in 0 until w) {
                val mx = (x * maskWidth / w).coerceIn(0, maskWidth - 1)
                val conf = mask[maskRowOffset + mx]
                val subjectWeight = smoothStep(0.48f - feather, 0.48f + feather, conf)

                val bg = bgPx[rowOffset + x]
                val bgR = (((bg ushr 16) and 0xFF) * dimFactor).roundToInt()
                val bgG = (((bg ushr 8) and 0xFF) * dimFactor).roundToInt()
                val bgB = ((bg and 0xFF) * dimFactor).roundToInt()
                val dimmedBg = (0xFF shl 24) or (bgR shl 16) or (bgG shl 8) or bgB

                origPx[rowOffset + x] = lerpColor(dimmedBg, origPx[rowOffset + x], subjectWeight)
            }
        }
        return Bitmap.createBitmap(origPx, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyDimOverlay(bitmap: Bitmap, dimming: Float): Bitmap {
        val target = if (bitmap.isMutable) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, true).also {
            bitmap.recycle()
        }
        val canvas = Canvas(target)
        val alpha = (dimming.coerceIn(0f, 0.85f) * 255f).roundToInt()
        canvas.drawColor(Color.argb(alpha, 0, 0, 0))
        return target
    }

    private fun applyColorGradingAndVignette(source: Bitmap, params: EditorParams): Bitmap {
        val needsColorMatrix =
            params.brightness != 0f ||
                params.contrast != 1f ||
                params.saturation != 1f ||
                params.exposure != 0f ||
                params.temperature != 0f
        val needsVignette = params.vignette > 0.01f

        if (!needsColorMatrix && !needsVignette) return source

        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (needsColorMatrix) {
            val matrix = ColorMatrix()

            // Saturation
            if (params.saturation != 1f) {
                val satMatrix = ColorMatrix()
                satMatrix.setSaturation(params.saturation.coerceIn(0f, 2f))
                matrix.postConcat(satMatrix)
            }

            // Contrast + Brightness + Exposure
            val contrast = params.contrast.coerceIn(0.4f, 2f)
            val exposureScale = 2.0.pow(params.exposure.toDouble()).toFloat()
            val scale = contrast * exposureScale
            val translate = (-0.5f * contrast + 0.5f) * 255f + (params.brightness * 110f)

            val tempWarm = params.temperature.coerceIn(-1f, 1f)
            val rBoost = 1f + max(0f, tempWarm) * 0.16f - max(0f, -tempWarm) * 0.12f
            val bBoost = 1f + max(0f, -tempWarm) * 0.18f - max(0f, tempWarm) * 0.14f

            val cbMatrix = ColorMatrix(
                floatArrayOf(
                    scale * rBoost, 0f, 0f, 0f, translate,
                    0f, scale, 0f, 0f, translate,
                    0f, 0f, scale * bBoost, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            matrix.postConcat(cbMatrix)
            paint.colorFilter = ColorMatrixColorFilter(matrix)
        }

        canvas.drawBitmap(source, 0f, 0f, paint)

        if (needsVignette) {
            val cx = source.width * 0.5f
            val cy = source.height * 0.5f
            val radius = max(source.width, source.height) * 0.72f
            val edgeAlpha = (params.vignette.coerceIn(0f, 1f) * 215f).roundToInt()
            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx,
                    cy,
                    radius,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb((edgeAlpha * 0.35f).roundToInt(), 0, 0, 0),
                        Color.argb(edgeAlpha, 0, 0, 0)
                    ),
                    floatArrayOf(0.38f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, source.width.toFloat(), source.height.toFloat(), vignettePaint)
        }

        return out
    }

    private fun lerpColor(c1: Int, c2: Int, t: Float): Int {
        val clamped = t.coerceIn(0f, 1f)
        val inv = 1f - clamped
        val a = (((c1 ushr 24) and 0xFF) * inv + ((c2 ushr 24) and 0xFF) * clamped).roundToInt()
        val r = (((c1 ushr 16) and 0xFF) * inv + ((c2 ushr 16) and 0xFF) * clamped).roundToInt()
        val g = (((c1 ushr 8) and 0xFF) * inv + ((c2 ushr 8) and 0xFF) * clamped).roundToInt()
        val b = ((c1 and 0xFF) * inv + (c2 and 0xFF) * clamped).roundToInt()
        return (a.coerceIn(0, 255) shl 24) or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
