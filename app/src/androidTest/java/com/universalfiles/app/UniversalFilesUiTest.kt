package com.universalfiles.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UniversalFilesUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeScreenDisplaysAllRequiredSectionsAndItems() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("home_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Universal Files").assertIsDisplayed()
        composeRule.onNodeWithText("STORAGE").assertIsDisplayed()
        composeRule.onNodeWithText("Internal Storage").assertIsDisplayed()
        composeRule.onNodeWithText("External SD Card").assertIsDisplayed()

        composeRule.onNodeWithTag("home_list").performScrollToNode(hasText("QUICK ACCESS"))
        composeRule.onNodeWithText("QUICK ACCESS").assertIsDisplayed()
        composeRule.onNodeWithText("Android/data").assertIsDisplayed()
        composeRule.onNodeWithText("Android/obb").assertIsDisplayed()
        composeRule.onNodeWithText("Downloads").assertIsDisplayed()

        // Scroll down to verify lower Quick Access & Tools items
        composeRule.onNodeWithTag("home_list").performTouchInput { swipeUp() }
        composeRule.onNodeWithText("Documents").assertExists()
        composeRule.onNodeWithText("Pictures").assertExists()
        composeRule.onNodeWithText("Movies").assertExists()
        composeRule.onNodeWithText("Music").assertExists()

        composeRule.onNodeWithTag("home_list").performScrollToNode(hasText("TOOLS"))
        composeRule.onNodeWithTag("home_list").performTouchInput { swipeUp() }
        composeRule.onNodeWithText("TOOLS").assertExists()
        composeRule.onNodeWithText("Open System File Manager").assertExists()
        composeRule.onNodeWithText("Select Folder").assertExists()
        composeRule.onNodeWithText("Select File").assertExists()
        composeRule.onNodeWithText("Storage Information").assertExists()
        composeRule.onNodeWithText("About").assertExists()
    }

    @Test
    fun navigatesToStorageInformationAndAboutScreens() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("home_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasText("TOOLS"))
        composeRule.onNodeWithTag("home_list").performTouchInput { swipeUp() }
        composeRule.onNodeWithText("Storage Information").performClick()

        composeRule.onNodeWithText("DEVICE & OS PROFILE").assertIsDisplayed()
        composeRule.onNodeWithTag("storage_info_list")
            .performScrollToNode(hasText("ANDROID/DATA & ANDROID/OBB COMPATIBILITY"))
        composeRule.onNodeWithText("ANDROID/DATA & ANDROID/OBB COMPATIBILITY").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithTag("home_list").performScrollToNode(hasText("TOOLS"))
        composeRule.onNodeWithTag("home_list").performTouchInput { swipeUp() }
        composeRule.onNodeWithText("About").performClick()

        composeRule.onNodeWithText("About Universal Files").assertIsDisplayed()
        composeRule.onNodeWithTag("about_list")
            .performScrollToNode(hasText("PRIVACY & ARCHITECTURE"))
        composeRule.onNodeWithText("PRIVACY & ARCHITECTURE").assertIsDisplayed()
        composeRule.onNodeWithText("Dark").performClick()
        composeRule.onNodeWithText("System").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Universal Files").assertIsDisplayed()
    }
}
