package com.myvoice.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.MainActivity
import com.myvoice.app.ui.navigation.Motion
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MotionTest {
    @get:Rule(order = 0)
    val phone = SpeakingPhoneRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `a screen has opened or closed within a quarter of a second`() {
        compose.waitUntilExactlyOneExists(hasText("Speak"), 10_000)
        compose.mainClock.autoAdvance = false

        compose.onNodeWithContentDescription("Settings").performClick()
        compose.mainClock.advanceTimeBy(Motion.DURATION + FRAMES)
        compose.onNodeWithText("Speak").assertDoesNotExist()
        compose.onNodeWithText("Settings").assertIsDisplayed()

        compose.onNodeWithContentDescription("Back").performClick()
        compose.mainClock.advanceTimeBy(Motion.DURATION + FRAMES)
        compose.onNodeWithText("Speak").assertIsDisplayed()
        compose.onNodeWithText("Settings").assertDoesNotExist()
    }

    private companion object {
        /** A few frames to notice the tap and to put the old screen away. */
        const val FRAMES = 80L
    }
}
