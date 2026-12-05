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
    fun `studio opens with custom photo picker sheet and wallpaper controls`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_pick_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_blur_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_save_button").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_set_wallpaper_button").assertIsDisplayed()

        // Open custom in-app Photo Picker sheet
        composeRule.onNodeWithTag("studio_pick_photo_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("picker_gallery_button").assertIsDisplayed()
        composeRule.onNodeWithTag("picker_files_button").assertIsDisplayed()
    }
}
