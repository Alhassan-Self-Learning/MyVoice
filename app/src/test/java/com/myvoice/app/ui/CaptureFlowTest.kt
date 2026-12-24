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
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the real app: write a dump, see it sorted, copy it, and find it again. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CaptureFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `a dump is sorted, copied and found again`() {
        compose.waitUntilExactlyOneExists(hasText("Nothing on your mind yet"), TIMEOUT)
        compose.onNodeWithContentDescription("New dump").performClick()
        compose.waitUntilExactlyOneExists(hasSetTextAction(), TIMEOUT)
        compose.onNode(hasSetTextAction()).performTextInput("I need to buy milk. The door is green")
        compose.onNodeWithText("Save").performClick()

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

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
