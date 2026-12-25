package com.myvoice.app.ui

import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.MainActivity
import com.myvoice.app.MyVoiceApplication
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the real app and Android's own speech classes: speak, see the words, and find them sorted. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class VoiceFlowTest {
    @get:Rule(order = 0)
    val phone = SpeakingPhoneRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `speaking shows live words and ends as a sorted dump`() {
        speak()
        compose.waitUntilExactlyOneExists(hasText("Listening"), TIMEOUT)

        hear("I need to buy")
        compose.waitUntilExactlyOneExists(hasText("I need to buy"), TIMEOUT)

        compose.onNodeWithText("Done").performClick()
        compose.runOnIdle { phone.recognizer.triggerOnResults(phone.words("I need to buy milk")) }
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)
        // The exact words are kept, but not shown next to the note made of them.
        compose.onNodeWithText("I need to buy milk").assertDoesNotExist()
        val repository = (compose.activity.application as MyVoiceApplication).container.dumpRepository
        assertEquals("I need to buy milk", runBlocking { repository.allDumps() }.single().dump.transcript)
        assertFalse(phone.isListening)
    }

    @Test
    fun `one tap switches the language`() {
        speak()
        hear("buy bread")
        compose.onNodeWithText("العربية").performClick()
        compose.waitUntil(TIMEOUT) {
            phone.isListening &&
                phone.recognizer.lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE) == "ar-AE"
        }
        hear("وحليب")
        compose.waitUntilExactlyOneExists(hasText("buy bread وحليب"), TIMEOUT)
    }

    @Test
    fun `going back keeps what was said`() {
        speak()
        hear("the door is green")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.runOnIdle { phone.recognizer.triggerOnResults(phone.words("the door is green")) }
        compose.waitUntilExactlyOneExists(hasText("the door is green", ignoreCase = true), TIMEOUT)
        compose.waitUntilExactlyOneExists(hasText("Speak"), TIMEOUT)
    }

    @Test
    fun `discarding asks first and leaves nothing`() {
        speak()
        hear("a secret")
        compose.waitUntilExactlyOneExists(hasText("a secret"), TIMEOUT)
        compose.onNodeWithContentDescription("Discard").performClick()
        compose.waitUntilExactlyOneExists(hasText("Discard this dump?"), TIMEOUT)
        compose.onNodeWithText("Discard").performClick()
        compose.waitUntilExactlyOneExists(hasText("Nothing on your mind yet"), TIMEOUT)
        assertFalse(phone.isListening)
    }

    private fun speak() {
        compose.waitUntilExactlyOneExists(hasText("Speak"), TIMEOUT)
        compose.onNodeWithText("Speak").performClick()
        compose.waitUntil(TIMEOUT) { phone.isListening }
        compose.waitUntilExactlyOneExists(hasContentDescription("Type instead"), TIMEOUT)
    }

    private fun hear(words: String) = compose.runOnIdle {
        phone.recognizer.triggerOnReadyForSpeech(Bundle())
        phone.recognizer.triggerOnPartialResults(phone.words(words))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
