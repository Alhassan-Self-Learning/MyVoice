package com.myvoice.app.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.MainActivity
import com.myvoice.app.MyVoiceApplication
import com.myvoice.app.domain.CaptureSource
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Makes a section in the real app, puts things in it both ways, and deletes it again. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class SectionsFlowTest {
    @get:Rule(order = 0)
    val phone = SpeakingPhoneRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun capture(words: String) = runBlocking {
        (compose.activity.application as MyVoiceApplication).container.dumpRepository.capture(words, CaptureSource.TYPED)
    }

    @Test
    fun `an item goes into a section by hand or by its name`() {
        capture("The door is green")
        compose.waitUntilExactlyOneExists(hasText("The door is green"), TIMEOUT)

        compose.onNodeWithContentDescription("New section").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Garden")
        compose.onNodeWithText("Save").performClick()
        // The new section opens by itself.
        compose.waitUntilExactlyOneExists(hasText("Nothing here yet"), TIMEOUT)

        capture("The garden needs water")
        compose.waitUntilExactlyOneExists(hasText("The garden needs water"), TIMEOUT)
        compose.onNodeWithText("The door is green").assertDoesNotExist()

        compose.onNodeWithText("All").performClick()
        compose.waitUntilExactlyOneExists(hasText("The door is green"), TIMEOUT)
        compose.onNodeWithText("The door is green").performTouchInput { longClick() }
        compose.waitUntilExactlyOneExists(hasText("Put in a section"), TIMEOUT)
        // The first one is the tab behind the dialog.
        compose.onAllNodes(hasText("Garden"))[1].performClick()
        compose.waitUntilDoesNotExist(hasText("Put in a section"), TIMEOUT)

        compose.onNodeWithText("Garden").performClick()
        compose.waitUntilExactlyOneExists(hasText("The door is green"), TIMEOUT)

        compose.onNodeWithText("Edit section").performClick()
        compose.onNodeWithText("Delete this section").performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.waitUntilDoesNotExist(hasText("Garden"), TIMEOUT)
        compose.waitUntilExactlyOneExists(hasText("The door is green"), TIMEOUT)
        compose.waitUntilExactlyOneExists(hasContentDescription("New section"), TIMEOUT)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
