package com.myvoice.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.ai.fakeAiSettings
import com.myvoice.app.ai.gemini.GeminiApi
import com.myvoice.app.ui.settings.SettingsScreen
import com.myvoice.app.ui.settings.SettingsViewModel
import com.myvoice.app.ui.theme.MyVoiceTheme
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val server = MockWebServer()
    private val settings = fakeAiSettings()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun open() {
        val viewModel = SettingsViewModel(settings, GeminiApi(server.url("/").toString().trimEnd('/')))
        compose.setContent { MyVoiceTheme { SettingsScreen(viewModel, onBack = {}) } }
    }

    private fun enterKey(key: String) {
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput(key)
        compose.onNodeWithText("Check and save key").performScrollTo().performClick()
    }

    @Test
    fun `a key Google refuses is not saved`() {
        server.enqueue(MockResponse(code = 400, body = """{"error":{"details":[{"reason":"API_KEY_INVALID"}]}}"""))
        open()

        enterKey("wrong-key")

        compose.waitUntilExactlyOneExists(hasText("Google did not accept the key."), 10_000)
        assertFalse(settings.state.value.hasKey)
    }

    @Test
    fun `a good key turns Gemini on until it is removed`() {
        server.enqueue(MockResponse(code = 200, body = "{}"))
        open()

        enterKey(" good-key-1234 ")

        compose.waitUntilExactlyOneExists(hasText("Key ending in 1234", substring = true), 10_000)
        assertEquals("good-key-1234", settings.apiKey())

        compose.onNodeWithText("Remove key").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasText("Check and save key"), 10_000)
        assertNull(settings.apiKey())
    }
}
