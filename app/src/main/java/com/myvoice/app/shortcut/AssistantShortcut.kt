package com.myvoice.app.shortcut

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the first screen says about the power button. */
enum class ShortcutPrompt { NONE, SET_UP, LOST }

/**
 * @property isAssistant whether MyVoice is the phone's digital assistant app right now.
 * @property lastUsedAt when the phone last opened MyVoice as its assistant, or null if it never did.
 */
data class ShortcutState(
    val isAssistant: Boolean = false,
    val lastUsedAt: Long? = null,
    val prompt: ShortcutPrompt = ShortcutPrompt.NONE,
)

/**
 * Keeps track of whether holding the power button can open MyVoice.
 *
 * Android has no message for losing the assistant role, and installing an update may take it away,
 * so call [refresh] whenever a screen that shows the state comes to the front.
 */
class AssistantShortcut(
    private val preferences: SharedPreferences,
    private val holdsRole: () -> Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow(read())
    val state = _state.asStateFlow()

    fun refresh() {
        if (holdsRole()) {
            // Losing the role later is news, even to someone who once hid the prompt.
            preferences.edit {
                putBoolean(WAS_ASSISTANT, true)
                putBoolean(PROMPT_HIDDEN, false)
            }
        }
        _state.value = read()
    }

    fun hidePrompt() {
        preferences.edit { putBoolean(PROMPT_HIDDEN, true) }
        _state.value = read()
    }

    /** Remembers that the phone opened MyVoice as its assistant, which proves that the setup works. */
    fun recordUse() {
        preferences.edit { putLong(LAST_USED, clock()) }
        refresh()
    }

    private fun read(): ShortcutState {
        val isAssistant = holdsRole()
        return ShortcutState(
            isAssistant = isAssistant,
            lastUsedAt = preferences.getLong(LAST_USED, 0).takeIf { it > 0 },
            prompt = when {
                isAssistant || preferences.getBoolean(PROMPT_HIDDEN, false) -> ShortcutPrompt.NONE
                preferences.getBoolean(WAS_ASSISTANT, false) -> ShortcutPrompt.LOST
                else -> ShortcutPrompt.SET_UP
            },
        )
    }

    private companion object {
        const val WAS_ASSISTANT = "was_assistant"
        const val PROMPT_HIDDEN = "prompt_hidden"
        const val LAST_USED = "last_used"
    }
}
