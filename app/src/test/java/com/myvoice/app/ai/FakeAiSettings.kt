package com.myvoice.app.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider

/** Reverses the text. Android Keystore does not exist off a phone. */
class FakeCipher : KeyCipher {
    override fun encrypt(plain: String) = plain.reversed()
    override fun decrypt(encrypted: String) = encrypted.reversed()
}

fun fakeAiSettings(cipher: KeyCipher = FakeCipher()) = AiSettings(
    ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("ai-test", Context.MODE_PRIVATE),
    cipher,
)
