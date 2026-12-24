package com.myvoice.app.voice

import android.content.Context
import android.content.res.Resources
import androidx.core.content.edit
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Remembers the language the owner last spoke. */
class SpeechSettings(context: Context) {
    private val preferences = context.getSharedPreferences("speech", Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(
        SpeechLanguage.of(preferences.getString(LANGUAGE, null)) ?: SpeechLanguage.default(phoneLocales()),
    )
    val language: StateFlow<SpeechLanguage> = _language.asStateFlow()

    fun setLanguage(language: SpeechLanguage) {
        _language.value = language
        preferences.edit { putString(LANGUAGE, language.code) }
    }

    private companion object {
        const val LANGUAGE = "language"
    }
}

/** The phone's languages, whatever language the app itself is shown in. */
internal fun phoneLocales(): List<Locale> {
    val locales = Resources.getSystem().configuration.locales
    return List(locales.size()) { locales[it] }
}
