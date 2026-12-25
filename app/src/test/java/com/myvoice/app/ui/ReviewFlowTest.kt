package com.myvoice.app.ui

import android.app.Application
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.MainActivity
import com.myvoice.app.MyVoiceApplication
import com.myvoice.app.domain.CaptureSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class ReviewFlowTest {
    @get:Rule(order = 0)
    val phone = SpeakingPhoneRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val repository = (app as MyVoiceApplication).container.dumpRepository

    private fun add(words: String) = runBlocking {
        val id = repository.capture(words, CaptureSource.TYPED)
        repository.observeDump(id).first { it!!.items.isNotEmpty() }
        id
    }

    @Test
    fun `the review moves a task to tomorrow and copies the day`() {
        add("I need to buy milk. The door is green")

        ActivityScenario.launch<MainActivity>(MainActivity.openReview(app)).use {
            compose.waitUntilExactlyOneExists(hasText("No date yet"), TIMEOUT)
            compose.onNodeWithText("The door is green").assertExists()
            compose.onNodeWithText("Copy today").performClick()
            compose.waitForIdle()
            val clipboard = app.getSystemService(ClipboardManager::class.java)
            assertEquals("Tasks\n- [ ] Buy milk\n\nNotes\n- The door is green", clipboard.primaryClip!!.getItemAt(0).text.toString())

            compose.onNodeWithText("Move to tomorrow").performClick()
            compose.waitUntilDoesNotExist(hasText("No date yet"), TIMEOUT)
            assertNotNull(runBlocking { repository.observeOpenTasks().first() }.single().dueAt)

            compose.onNodeWithContentDescription("Back").performClick()
            compose.waitUntilExactlyOneExists(hasContentDescription("New section"), TIMEOUT)
        }
    }

    @Test
    fun `an item can be pinned, and a dump can be shared`() {
        val dump = add("The door is green")

        ActivityScenario.launch<MainActivity>(MainActivity.openDump(app, dump)).use {
            compose.waitUntilExactlyOneExists(hasText("Copy all"), TIMEOUT)
            compose.onNodeWithText("Note").performClick()
            compose.onNodeWithText("Pin to the top").performClick()
            compose.waitUntilExactlyOneExists(hasText("Pinned · Note"), TIMEOUT)
            compose.onNodeWithText("Cancel").performClick()

            compose.onNodeWithContentDescription("Share").performClick()
            val chooser = shadowOf(app).nextStartedActivity
            val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
            assertEquals("Notes\n- The door is green", send.getStringExtra(Intent.EXTRA_TEXT))
        }
    }

    @Test
    fun `text shared from another app becomes a dump`() {
        val send = Intent(app, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "I need to read this")
        ActivityScenario.launch<MainActivity>(send).use {
            compose.waitUntilExactlyOneExists(hasText("Read this"), TIMEOUT)
            assertEquals(CaptureSource.SHARED, runBlocking { repository.allDumps() }.single().dump.source)
        }
    }

    @Test
    fun `older dumps appear while scrolling`() {
        repeat(45) { add("Thought number $it here") }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasText("Thought number 44 here"), TIMEOUT)
            repeat(3) {
                compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Thought number ${40 - it * 15} here"))
                compose.waitForIdle()
            }
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Thought number 0 here"))
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
