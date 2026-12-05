package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BlurWallUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `studio opens immediately with blur controls and wallpaper sheet`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_pick_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_blur_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_save_button").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_set_wallpaper_button").assertIsDisplayed()

        // Switch preview overlays: Lock and Home
        composeRule.onNodeWithTag("overlay_mode_lock_screen").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overlay_mode_home_screen").performClick()
        composeRule.waitForIdle()

        // Switch iOS preset chip
        composeRule.onNodeWithTag("ios_preset_frosted_glass").performClick()
        composeRule.waitForIdle()

        // Open Set Wallpaper bottom sheet
        composeRule.onNodeWithTag("studio_set_wallpaper_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("apply_both_button").assertIsDisplayed()
        composeRule.onNodeWithTag("apply_home_button").assertIsDisplayed()
        composeRule.onNodeWithTag("apply_lock_button").assertIsDisplayed()
    }
}
