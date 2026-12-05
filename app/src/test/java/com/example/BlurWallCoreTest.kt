package com.example

import android.graphics.Bitmap
import android.graphics.Color
import com.example.model.BlurEffectsLibrary
import com.example.model.BlurMode
import com.example.model.EditorParams
import com.example.processing.BlurEngine
import com.example.processing.SubjectSegmentationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BlurWallCoreTest {

    private fun createCheckeredBitmap(width: Int = 80, height: Int = 80): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val isCenter = x in 24..56 && y in 24..56
                val color = when {
                    isCenter -> Color.rgb(0, 217, 255)
                    (x / 4 + y / 4) % 2 == 0 -> Color.WHITE
                    else -> Color.BLACK
                }
                bmp.setPixel(x, y, color)
            }
        }
        return bmp
    }

    @Test
    fun `ios blur effects render cleanly without error`() {
        val src = createCheckeredBitmap()
        for (preset in BlurEffectsLibrary.allEffects) {
            val params = EditorParams.fromPreset(preset)
            val out = BlurEngine.processBitmap(
                source = src,
                params = params,
                useGpuWhenAvailable = false
            )
            assertEquals(src.width, out.width)
            assertEquals(src.height, out.height)
            out.recycle()
        }
        src.recycle()
    }

    @Test
    fun `full blur alters sharp edge contrast proportionally`() {
        val src = createCheckeredBitmap()
        val blurred = BlurEngine.processBitmap(
            source = src,
            params = EditorParams(blurMode = BlurMode.FULL_BLUR, blurIntensity = 80f),
            useGpuWhenAvailable = false
        )
        val blurredCornerRed = Color.red(blurred.getPixel(4, 4))
        assertTrue("Expected softened gray pixel, got $blurredCornerRed", blurredCornerRed in 10..245)
        blurred.recycle()
        src.recycle()
    }

    @Test
    fun `portrait blur preserves subject center while blurring background`() {
        val src = createCheckeredBitmap(80, 80)
        val seg = SubjectSegmentationEngine()
        val mask = seg.createCenterPortraitFallbackMask(80, 80)

        val out = BlurEngine.processBitmap(
            source = src,
            params = EditorParams(
                blurMode = BlurMode.PORTRAIT_BLUR,
                effectId = "dslr_portrait",
                blurIntensity = 75f,
                protectSubject = true
            ),
            subjectMask = mask,
            maskWidth = 80,
            maskHeight = 80,
            useGpuWhenAvailable = false
        )

        val centerPx = out.getPixel(40, 40)
        assertTrue(Color.blue(centerPx) > 200)
        assertTrue(Color.red(centerPx) < 40)

        val cornerRed = Color.red(out.getPixel(2, 2))
        assertNotEquals(0, cornerRed)
        out.recycle()
        src.recycle()
    }
}
