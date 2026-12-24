package com.myvoice.app.voice

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechLanguageTest {
    private fun locales(vararg tags: String) = tags.map(Locale::forLanguageTag)

    @Test
    fun `uses the phone's own dialect when recognizers know it`() {
        assertEquals("ar-OM", SpeechLanguage.ARABIC.tag(locales("en-GB", "ar-OM")))
        assertEquals("en-GB", SpeechLanguage.ENGLISH.tag(locales("en-GB", "ar-OM")))
    }

    @Test
    fun `an English phone in an Arab country still gets both languages`() {
        assertEquals("ar-AE", SpeechLanguage.ARABIC.tag(locales("en-AE")))
        assertEquals("en-US", SpeechLanguage.ENGLISH.tag(locales("en-AE")))
        assertEquals("ar-AE", SpeechLanguage.ARABIC.tag(locales("en-US")))
    }

    @Test
    fun `starts in the phone's first language that the app knows`() {
        assertEquals(SpeechLanguage.ARABIC, SpeechLanguage.default(locales("fr-FR", "ar-AE", "en-US")))
        assertEquals(SpeechLanguage.ENGLISH, SpeechLanguage.default(locales("fr-FR")))
    }

    @Test
    fun `recognizes tags in every spelling`() {
        assertTrue(SpeechLanguage.ARABIC.matches("ar_EG"))
        assertTrue(SpeechLanguage.ENGLISH.matches("en-US"))
        assertFalse(SpeechLanguage.ENGLISH.matches("ar-EG"))
    }
}
