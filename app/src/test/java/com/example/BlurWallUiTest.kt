package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
    fun `app launches immediately to home screen and navigates across all five tabs`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_start_editing_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_full_blur_shortcut").assertIsDisplayed()
        composeRule.onNodeWithTag("home_portrait_blur_shortcut").assertIsDisplayed()

        // Navigate to Explore
        composeRule.onNodeWithTag("nav_explore").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Explore Studio").assertIsDisplayed()

        // Navigate to Favorites
        composeRule.onNodeWithTag("nav_favorites").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Favorites & Library").assertIsDisplayed()

        // Navigate to Settings
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_theme_row").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_quality_row").assertIsDisplayed()

        // Navigate to Editor
        composeRule.onNodeWithTag("nav_editor").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_blur_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_apply_button").assertIsDisplayed()
    }
}
