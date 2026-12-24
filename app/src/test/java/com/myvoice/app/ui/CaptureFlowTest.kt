package com.myvoice.app.ui

import android.content.ClipboardManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Drives the real app: write a dump, see it sorted, copy it, and find it again. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CaptureFlowTest {
    @get:Rule(order = 0)
    val phone = SpeakingPhoneRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `a dump is sorted, copied and found again`() {
        writeDump("I need to buy milk. The door is green")

        compose.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)
        compose.onAllNodes(hasContentDescription("Copy")).onFirst().performClick()
        compose.waitForIdle()
        val clipboard = compose.activity.getSystemService(ClipboardManager::class.java)
        assertEquals("Buy milk", clipboard.primaryClip!!.getItemAt(0).text.toString())

        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntilExactlyOneExists(hasText("Open tasks"), TIMEOUT)
        compose.onNodeWithContentDescription("Library").performClick()
        compose.waitUntilExactlyOneExists(hasText("Search everything"), TIMEOUT)
        compose.waitUntilExactlyOneExists(hasText("The door is green"), TIMEOUT)
    }

    @Test
    fun `tapping the mark of a task finishes it`() {
        writeDump("I need to buy milk. The door is green")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)
        compose.onNodeWithContentDescription("Back").performClick()

        compose.waitUntilExactlyOneExists(hasText("Open tasks"), TIMEOUT)
        compose.onNodeWithText("Open tasks").performClick()
        compose.waitUntilDoesNotExist(hasText("The door is green"), TIMEOUT)
        compose.onNodeWithContentDescription("Mark as done").performClick()
        compose.waitUntilExactlyOneExists(hasText("No open tasks"), TIMEOUT)
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun `an item can be corrected`() {
        writeDump("I need to buy milk")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)

        compose.onNodeWithText("Buy milk").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Buy oat milk")
        compose.onNodeWithText("Idea").performClick()
        compose.onNodeWithText("Save").performClick()

        compose.waitUntilExactlyOneExists(hasText("Buy oat milk"), TIMEOUT)
        compose.onNodeWithText("Idea").assertExists()
    }

    private fun writeDump(words: String) {
        compose.waitUntilExactlyOneExists(hasText("Nothing on your mind yet"), TIMEOUT)
        compose.onNodeWithText("Speak").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Type instead"), TIMEOUT)
        compose.onNodeWithContentDescription("Type instead").performClick()
        compose.waitUntilExactlyOneExists(hasSetTextAction(), TIMEOUT)
        compose.onNode(hasSetTextAction()).performTextInput(words)
        compose.onNodeWithText("Save").performClick()
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
