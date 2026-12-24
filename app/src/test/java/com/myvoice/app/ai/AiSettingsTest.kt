package com.myvoice.app.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AiSettingsTest {
    @Test
    fun `a saved key turns the AI on and survives a restart`() {
        fakeAiSettings().saveKey("secret-key-1234")

        val restarted = fakeAiSettings()
        assertEquals("secret-key-1234", restarted.apiKey())
        assertEquals("1234", restarted.state.value.keyEnding)
        assertTrue(restarted.state.value.active)
    }

    @Test
    fun `the key is never stored as it was typed`() {
        fakeAiSettings().saveKey("secret-key-1234")

        val stored = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("ai-test", Context.MODE_PRIVATE).all.values
        assertFalse(stored.any { "secret-key" in it.toString() })
    }

    @Test
    fun `the owner can switch the AI off and keep the key`() {
        val settings = fakeAiSettings().apply { saveKey("secret-key-1234") }

        settings.setEnabled(false)

        assertFalse(fakeAiSettings().state.value.active)
        assertEquals("secret-key-1234", settings.apiKey())
    }

    @Test
    fun `removing the key leaves nothing behind`() {
        val settings = fakeAiSettings().apply { saveKey("secret-key-1234") }

        settings.removeKey()

        assertNull(settings.apiKey())
        assertEquals(AiState(), fakeAiSettings().state.value)
    }

    @Test
    fun `a key that can't be decrypted counts as missing`() {
        fakeAiSettings().saveKey("secret-key-1234")
        val broken = object : KeyCipher {
            override fun encrypt(plain: String) = plain
            override fun decrypt(encrypted: String): String = error("key gone")
        }

        assertNull(fakeAiSettings(broken).apiKey())
    }
}
