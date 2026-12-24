package com.myvoice.app

import android.app.role.RoleManager
import android.content.Context
import com.myvoice.app.ai.AiFirstOrganizer
import com.myvoice.app.ai.AiSettings
import com.myvoice.app.ai.KeystoreCipher
import com.myvoice.app.ai.gemini.GeminiApi
import com.myvoice.app.ai.gemini.GeminiOrganizer
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.MyVoiceDatabase
import com.myvoice.app.domain.organize.OnDeviceOrganizer
import com.myvoice.app.shortcut.AssistantShortcut

/** Builds the app's shared objects by hand. Everything is created on first use. */
class AppContainer(context: Context) {
    private val database by lazy { MyVoiceDatabase.open(context.applicationContext) }

    val aiSettings by lazy {
        AiSettings(context.applicationContext.getSharedPreferences("ai", Context.MODE_PRIVATE), KeystoreCipher())
    }

    val geminiApi by lazy { GeminiApi() }

    val organizer by lazy {
        AiFirstOrganizer(aiSettings, ai = GeminiOrganizer(geminiApi, aiSettings::apiKey), onDevice = OnDeviceOrganizer())
    }

    val dumpRepository by lazy {
        DumpRepository(database.dumpDao(), organizer).also { it.organizeLeftovers() }
    }

    val assistantShortcut by lazy {
        val app = context.applicationContext
        AssistantShortcut(
            preferences = app.getSharedPreferences("shortcut", Context.MODE_PRIVATE),
            holdsRole = { app.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_ASSISTANT) },
        )
    }
}
