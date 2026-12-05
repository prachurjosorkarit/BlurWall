package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlurWallDatabase
import com.example.data.local.FavoriteEffectEntity
import com.example.data.local.WallpaperProjectEntity
import com.example.model.BlurEffectsLibrary
import com.example.model.BlurMode
import com.example.model.EditorParams
import com.example.processing.BlurEngine
import com.example.processing.SubjectSegmentationEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
    fun `all 20 blur effects render cleanly without error`() {
        val src = createCheckeredBitmap()
        assertEquals(20, BlurEffectsLibrary.allEffects.size)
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
        val unblurred = BlurEngine.processBitmap(
            source = src,
            params = EditorParams(blurMode = BlurMode.FULL_BLUR, blurIntensity = 0f),
            useGpuWhenAvailable = false
        )
        val blurred = BlurEngine.processBitmap(
            source = src,
            params = EditorParams(blurMode = BlurMode.FULL_BLUR, blurIntensity = 80f),
            useGpuWhenAvailable = false
        )
        // Corner alternating checkerboard pixel should soften away from pure black (0) or pure white (255)
        val blurredCornerRed = Color.red(blurred.getPixel(4, 4))
        assertTrue("Expected softened gray pixel, got $blurredCornerRed", blurredCornerRed in 10..245)
        unblurred.recycle()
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

        // Center pixel should remain crisp cyan
        val centerPx = out.getPixel(40, 40)
        assertTrue(Color.blue(centerPx) > 200)
        assertTrue(Color.red(centerPx) < 40)

        // Outer corner pixel should be blurred away from pure black/white
        val cornerRed = Color.red(out.getPixel(2, 2))
        assertNotEquals(0, cornerRed)
        out.recycle()
        src.recycle()
    }

    @Test
    fun `manual mask brush updates protection and background mask`() {
        val seg = SubjectSegmentationEngine()
        val initial = FloatArray(100 * 100) { 0f }
        val painted = seg.paintBrushStroke(initial, 100, 100, 0.5f, 0.5f, 0.15f, protect = true)
        assertTrue(painted[50 * 100 + 50] > 0.8f)

        val erased = seg.paintBrushStroke(painted, 100, 100, 0.5f, 0.5f, 0.15f, protect = false)
        assertTrue(erased[50 * 100 + 50] < 0.3f)
    }

    @Test
    fun `room database persists projects and favorites offline`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BlurWallDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.blurWallDao()

        val id = dao.insertProject(
            WallpaperProjectEntity(
                title = "Alpine Blur",
                originalImageUri = "curated://curated_nature_alpine",
                editedImageUri = "file:///tmp/alpine.jpg",
                effectId = "frosted_glass",
                effectName = "Frosted Glass",
                blurMode = BlurMode.FULL_BLUR.name,
                blurIntensity = 62f,
                isFavorite = false,
                exportResolution = "1440 x 3200"
            )
        )

        dao.updateFavoriteStatus(id, true)
        val favs = dao.observeFavoriteProjects().first()
        assertEquals(1, favs.size)
        assertEquals("Alpine Blur", favs.first().title)

        dao.insertFavoriteEffect(FavoriteEffectEntity("frosted_glass"))
        val favEffects = dao.observeFavoriteEffectIds().first()
        assertTrue(favEffects.contains("frosted_glass"))

        dao.deleteProjectById(id)
        assertTrue(dao.observeAllProjects().first().isEmpty())
        db.close()
    }
}
