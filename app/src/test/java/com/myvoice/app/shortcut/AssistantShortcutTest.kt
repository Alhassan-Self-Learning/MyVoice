package com.myvoice.app.shortcut

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AssistantShortcutTest {
    private var holdsRole = false
    private val shortcut = AssistantShortcut(
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("test", Context.MODE_PRIVATE),
        holdsRole = { holdsRole },
        clock = { 1_000 },
    )

    private fun setRole(held: Boolean) {
        holdsRole = held
        shortcut.refresh()
    }

    @Test
    fun `the prompt is offered until it is set up`() {
        assertEquals(ShortcutPrompt.SET_UP, shortcut.state.value.prompt)
        setRole(true)
        assertEquals(ShortcutPrompt.NONE, shortcut.state.value.prompt)
    }

    @Test
    fun `a hidden prompt stays hidden`() {
        shortcut.hidePrompt()
        setRole(false)
        assertEquals(ShortcutPrompt.NONE, shortcut.state.value.prompt)
    }

    @Test
    fun `losing the role is reported even after the prompt was hidden`() {
        shortcut.hidePrompt()
        setRole(true)
        setRole(false)
        assertEquals(ShortcutPrompt.LOST, shortcut.state.value.prompt)

        shortcut.hidePrompt()
        setRole(false)
        assertEquals(ShortcutPrompt.NONE, shortcut.state.value.prompt)
    }

    @Test
    fun `being opened by the phone is remembered`() {
        assertNull(shortcut.state.value.lastUsedAt)
        shortcut.recordUse()
        assertEquals(1_000L, shortcut.state.value.lastUsedAt)
    }
}
