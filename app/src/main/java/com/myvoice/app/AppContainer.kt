package com.myvoice.app

import android.app.role.RoleManager
import android.content.Context
import com.myvoice.app.ai.AiFirstOrganizer
import com.myvoice.app.ai.AiSettings
import com.myvoice.app.ai.KeystoreCipher
import com.myvoice.app.ai.gemini.GeminiApi
import com.myvoice.app.ai.gemini.GeminiOrganizer
import com.myvoice.app.backup.BackupFile
import com.myvoice.app.backup.Backups
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.MyVoiceDatabase
import com.myvoice.app.domain.organize.OnDeviceOrganizer
import com.myvoice.app.reminder.ReminderNotifications
import com.myvoice.app.reminder.ReminderReceiver
import com.myvoice.app.reminder.ReminderSettings
import com.myvoice.app.reminder.Reminders
import com.myvoice.app.shortcut.AssistantShortcut
import com.myvoice.app.ui.theme.AppearanceSettings
import com.myvoice.app.ui.theme.applyNightMode
import com.myvoice.app.voice.AndroidSpeechEngine
import com.myvoice.app.voice.RecordingTranscriber
import com.myvoice.app.voice.Recordings
import com.myvoice.app.voice.SpeechSettings
import com.myvoice.app.voice.VoiceCapture
import com.myvoice.app.voice.VoiceService
import com.myvoice.app.voice.WavRecorder
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Builds the app's shared objects by hand. Everything is created on first use. */
class AppContainer(context: Context) {
    private val context = context.applicationContext
    private val database by lazy { MyVoiceDatabase.open(context) }

    val aiSettings by lazy {
        AiSettings(context.getSharedPreferences("ai", Context.MODE_PRIVATE), KeystoreCipher())
    }

    val geminiApi by lazy { GeminiApi() }

    val organizer by lazy {
        AiFirstOrganizer(aiSettings, ai = GeminiOrganizer(geminiApi, aiSettings::apiKey), onDevice = OnDeviceOrganizer())
    }

    val dumpRepository by lazy {
        DumpRepository(database.dumpDao(), organizer, deleteRecording = recordings::delete).also { it.organizeLeftovers() }
    }

    val assistantShortcut by lazy {
        val app = context.applicationContext
        AssistantShortcut(
            preferences = app.getSharedPreferences("shortcut", Context.MODE_PRIVATE),
            holdsRole = { app.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_ASSISTANT) },
        )
    }

    val recordings by lazy { Recordings(File(context.filesDir, "recordings")) }

    val reminderSettings by lazy {
        ReminderSettings(context.getSharedPreferences("reminders", Context.MODE_PRIVATE))
    }

    val reminders by lazy {
        Reminders(dumpRepository, reminderSettings, ReminderReceiver.wakeUp(context), ReminderNotifications(context))
    }

    val appearanceSettings by lazy {
        AppearanceSettings(context.getSharedPreferences("appearance", Context.MODE_PRIVATE), context::applyNightMode)
    }

    val backups by lazy { Backups(context, dumpRepository, BackupFile(recordings), mainScope) }

    val speechSettings by lazy { SpeechSettings(context) }

    val speechEngine by lazy { AndroidSpeechEngine(context) }

    val voiceCapture by lazy {
        VoiceCapture(
            repository = dumpRepository,
            engine = speechEngine,
            recorder = WavRecorder(),
            recordings = recordings,
            settings = speechSettings,
            scope = mainScope,
            onStarted = {
                recordingTranscriber.cancel()
                VoiceService.start(context)
            },
        )
    }

    val recordingTranscriber by lazy {
        RecordingTranscriber(dumpRepository, recordings, AndroidSpeechEngine(context), mainScope)
    }

    private val mainScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
}
