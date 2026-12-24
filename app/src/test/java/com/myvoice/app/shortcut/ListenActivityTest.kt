package com.myvoice.app.shortcut

import android.app.Application
import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.myvoice.app.MainActivity
import com.myvoice.app.MyVoiceApplication
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.ui.SpeakingPhoneRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Holding the power button, from the first word to the saved dump. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ListenActivityTest {
    @get:Rule(order = 0)
    val phone = SpeakingPhoneRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val container = (app as MyVoiceApplication).container

    private fun lockPhone() =
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)

    private fun holdPowerButton(test: (ActivityScenario<ListenActivity>) -> Unit) =
        ActivityScenario.launch<ListenActivity>(ListenActivity.intent(app, Intent.ACTION_ASSIST)).use(test)

    private fun say(words: String) {
        compose.waitUntil(TIMEOUT) { phone.isListening }
        compose.runOnIdle {
            phone.recognizer.triggerOnReadyForSpeech(Bundle())
            phone.recognizer.triggerOnPartialResults(phone.words(words))
        }
        compose.waitUntilExactlyOneExists(hasText(words), TIMEOUT)
    }

    private fun finishSaying(words: String) {
        compose.onNodeWithText("Done").performClick()
        compose.runOnIdle { phone.recognizer.triggerOnResults(phone.words(words)) }
    }

    @Test
    fun `a locked phone listens, saves and does not show the words again`() {
        lockPhone()
        holdPowerButton {
            say("buy a secret present")
            finishSaying("buy a secret present")

            compose.waitUntilExactlyOneExists(hasText("Saved"), TIMEOUT)
            compose.onNodeWithText("secret", substring = true).assertDoesNotExist()
            assertNull(shadowOf(app).nextStartedActivity?.takeIf { it.component?.className == MainActivity::class.java.name })
        }
        val dump = runBlocking { container.dumpRepository.observeRecentDumps().first { it.isNotEmpty() } }.single().dump
        assertEquals("buy a secret present", dump.transcript)
        assertEquals(CaptureSource.ASSISTANT, dump.source)
        assertNotNull(container.assistantShortcut.state.value.lastUsedAt)
    }

    @Test
    fun `an unlocked phone goes on to the finished dump`() {
        holdPowerButton { scenario ->
            say("buy milk")
            finishSaying("buy milk")
            compose.waitUntil(TIMEOUT) {
                var finishing = false
                scenario.onActivity { finishing = it.isFinishing }
                finishing
            }
        }
        val dump = runBlocking { container.dumpRepository.observeRecentDumps().first { it.isNotEmpty() } }.single().dump
        val opened = generateSequence { shadowOf(app).nextStartedActivity }
            .single { it.component?.className == MainActivity::class.java.name }
        assertEquals(MainActivity.openDump(app, dump.id).extras.toString(), opened.extras.toString())
    }

    @Test
    fun `holding the button again carries on with the same dump`() {
        holdPowerButton { scenario ->
            say("buy milk")
            scenario.onActivity { activity ->
                InstrumentationRegistry.getInstrumentation()
                    .callActivityOnNewIntent(activity, ListenActivity.intent(activity, Intent.ACTION_ASSIST))
            }
            compose.waitUntilExactlyOneExists(hasText("buy milk"), TIMEOUT)
            finishSaying("buy milk")
        }
        val dumps = runBlocking { container.dumpRepository.observeRecentDumps().first { it.isNotEmpty() } }
        assertEquals(1, dumps.size)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
