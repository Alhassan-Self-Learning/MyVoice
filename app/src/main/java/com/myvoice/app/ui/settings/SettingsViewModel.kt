package com.myvoice.app.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myvoice.app.R
import com.myvoice.app.ai.AiException
import com.myvoice.app.ai.AiProblem
import com.myvoice.app.ai.AiSettings
import com.myvoice.app.ai.gemini.GeminiApi
import com.myvoice.app.ui.components.message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** @property message a string resource about the last attempt to save a key. */
data class KeyEntryState(val checking: Boolean = false, val message: Int? = null)

class SettingsViewModel(private val settings: AiSettings, private val api: GeminiApi) : ViewModel() {
    val ai = settings.state

    private val _keyEntry = MutableStateFlow(KeyEntryState())
    val keyEntry = _keyEntry.asStateFlow()

    /** Saves the key unless Google refuses it. Without a connection it is saved unchecked. */
    fun saveKey(entered: String) {
        // A pasted key can carry line breaks or invisible characters, which a request can't.
        val key = entered.filter { it in '!'..'~' }
        if (key.isEmpty() || _keyEntry.value.checking) return
        _keyEntry.value = KeyEntryState(checking = true)
        viewModelScope.launch { _keyEntry.value = KeyEntryState(message = checkAndSave(key)) }
    }

    private suspend fun checkAndSave(key: String): Int? {
        val problem = try {
            api.checkKey(key)
            null
        } catch (e: AiException) {
            e.problem
        }
        if (problem == AiProblem.KEY_REJECTED) return problem.message
        return try {
            withContext(Dispatchers.IO) { settings.saveKey(key) }
            if (problem == null) null else R.string.settings_ai_key_unchecked
        } catch (e: Exception) {
            Log.w("SettingsViewModel", "Saving the key failed: ${e.javaClass.simpleName}")
            R.string.settings_ai_key_not_stored
        }
    }

    fun removeKey() {
        settings.removeKey()
        _keyEntry.value = KeyEntryState()
    }

    fun setEnabled(enabled: Boolean) = settings.setEnabled(enabled)
}
