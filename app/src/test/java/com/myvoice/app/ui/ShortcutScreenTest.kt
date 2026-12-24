package com.myvoice.app.ui

import android.app.Application
import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.shortcut.AssistantShortcut
import com.myvoice.app.shortcut.PhoneMaker
import com.myvoice.app.ui.shortcut.ShortcutScreen
import com.myvoice.app.ui.theme.MyVoiceTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class ShortcutScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var holdsRole = false
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val shortcut =
        AssistantShortcut(app.getSharedPreferences("test", Context.MODE_PRIVATE), holdsRole = { holdsRole })

    private fun open(maker: PhoneMaker) =
        compose.setContent { MyVoiceTheme { ShortcutScreen(shortcut, onBack = {}, maker) } }

    @Test
    fun `a Xiaomi phone is told about its lock screen permission`() {
        open(PhoneMaker.XIAOMI)
        compose.onNodeWithText("Launch digital assistant", substring = true).assertExists()
        compose.onNodeWithText("Let it open over the lock screen").assertExists()
    }

    @Test
    fun `a Samsung phone is told about its side button`() {
        open(PhoneMaker.SAMSUNG)
        compose.onNodeWithText("Side button", substring = true).assertExists()
        compose.onNodeWithText("Let it open over the lock screen").assertDoesNotExist()
    }

    @Test
    fun `the first step opens the assistant settings`() {
        open(PhoneMaker.OTHER)
        compose.onNodeWithText("Open assistant settings").performScrollTo().performClick()
        assertEquals(Settings.ACTION_VOICE_INPUT_SETTINGS, shadowOf(compose.activity).nextStartedActivity.action)
    }

    @Test
    fun `finished steps say so`() {
        holdsRole = true
        shortcut.recordUse()
        open(PhoneMaker.XIAOMI)
        compose.onNodeWithText("MyVoice is the phone's assistant.").assertExists()
        compose.onNodeWithText("Open assistant settings").assertDoesNotExist()
        compose.onNodeWithText("It works.", substring = true).assertExists()
    }
}
