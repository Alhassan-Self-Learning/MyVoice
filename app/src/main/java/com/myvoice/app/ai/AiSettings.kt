package com.myvoice.app.ai

import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * @property keyEnding the last characters of the saved key, or null when there is none.
 * @property enabled false when the owner wants sorting to stay on the phone although a key is saved.
 * @property problem why the last request failed, or null when it worked.
 */
data class AiState(val keyEnding: String? = null, val enabled: Boolean = false, val problem: AiProblem? = null) {
    val hasKey get() = keyEnding != null
    val active get() = hasKey && enabled
}

/** The owner's API key and choices. The key is stored encrypted and must never be logged or exported. */
class AiSettings(private val preferences: SharedPreferences, private val cipher: KeyCipher) {
    private val _state = MutableStateFlow(
        AiState(
            keyEnding = preferences.getString(KEY_ENDING, null),
            enabled = preferences.getBoolean(ENABLED, false),
        ),
    )
    val state = _state.asStateFlow()

    /** The key, or null when there is none or it can no longer be decrypted. */
    fun apiKey(): String? {
        val encrypted = preferences.getString(KEY, null) ?: return null
        return try {
            cipher.decrypt(encrypted)
        } catch (e: Exception) {
            Log.w("AiSettings", "The saved key can't be read: ${e.javaClass.simpleName}")
            null
        }
    }

    /** Saves [key] and turns AI sorting on. Throws when the phone can't encrypt it. */
    fun saveKey(key: String) {
        val ending = key.takeLast(ENDING_LENGTH)
        val encrypted = cipher.encrypt(key)
        preferences.edit {
            putString(KEY, encrypted)
            putString(KEY_ENDING, ending)
            putBoolean(ENABLED, true)
        }
        _state.value = AiState(keyEnding = ending, enabled = true)
    }

    fun removeKey() {
        preferences.edit { clear() }
        _state.value = AiState()
    }

    fun setEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(ENABLED, enabled) }
        _state.update { it.copy(enabled = enabled, problem = null) }
    }

    fun reportResult(problem: AiProblem?) = _state.update { it.copy(problem = problem) }

    private companion object {
        const val KEY = "key"
        const val KEY_ENDING = "key_ending"
        const val ENABLED = "enabled"
        const val ENDING_LENGTH = 4
    }
}
