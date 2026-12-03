package com.example.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.TeleprompterViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DashboardAndEditorUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `dashboard displays title and empty state when no scripts exist`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = TeleprompterViewModel(app)

        composeRule.setContent {
            MyApplicationTheme {
                DashboardScreen(
                    viewModel = viewModel,
                    onNavigateToEditor = {},
                    onNavigateToPrompter = {}
                )
            }
        }

        composeRule.onNodeWithTag("app_title").assertIsDisplayed()
        composeRule.onNodeWithText("Your Teleprompter Desk is Empty").assertIsDisplayed()
        composeRule.onNodeWithText("Load Demo Script").assertIsDisplayed()
    }

    @Test
    fun `editor shows unsaved changes dialog when navigating back after typing`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = TeleprompterViewModel(app)
        var navigatedBack = false

        composeRule.setContent {
            MyApplicationTheme {
                EditorScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navigatedBack = true }
                )
            }
        }

        composeRule.onNodeWithTag("script_title_input").performTextInput("My New Script")
        composeRule.onNodeWithTag("script_content_input").performTextInput("Hello world")
        composeRule.onNodeWithContentDescription("Navigate back").performClick()

        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Save").performClick()

        assertTrue(navigatedBack)
    }
}
