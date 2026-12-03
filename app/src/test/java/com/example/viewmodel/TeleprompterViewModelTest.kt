package com.example.viewmodel

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.Script
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TeleprompterViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: TeleprompterViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val app = ApplicationProvider.getApplicationContext<Application>()
        viewModel = TeleprompterViewModel(app)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `selectScript applies script settings to state flows`() {
        val script = Script(
            id = 7,
            title = "Keynote",
            content = "Welcome everyone",
            speed = 45f,
            fontSize = 32f,
            isMirrored = true,
            fontColor = "#00FF66"
        )

        viewModel.selectScript(script)

        assertEquals(script, viewModel.selectedScript.value)
        assertEquals(45f, viewModel.scrollSpeed.value)
        assertEquals(32f, viewModel.fontSize.value)
        assertTrue(viewModel.isMirrored.value)
        assertEquals("#00FF66", viewModel.textColor.value)

        viewModel.selectScript(null)
        assertNull(viewModel.selectedScript.value)
    }

    @Test
    fun `importScriptsFromJson parses valid array and rejects malformed json`() = runTest {
        var importedCount = 0
        var errorMessage: String? = null

        val validJson = """
            [
              {
                "title": "Imported One",
                "content": "Line one line two",
                "speed": 30.0,
                "fontSize": 28.0,
                "isMirrored": true,
                "fontColor": "#00FFFF"
              }
            ]
        """.trimIndent()

        viewModel.importScriptsFromJson(
            jsonString = validJson,
            onSuccess = { importedCount = it },
            onError = { errorMessage = it }
        )
        advanceUntilIdle()

        assertEquals(1, importedCount)
        assertNull(errorMessage)

        viewModel.importScriptsFromJson(
            jsonString = "{not valid json",
            onSuccess = { importedCount = it },
            onError = { errorMessage = it }
        )
        advanceUntilIdle()

        assertFalse(errorMessage.isNullOrBlank())
    }
}
