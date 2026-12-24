package com.myvoice.app.shortcut

import android.Manifest.permission.RECORD_AUDIO
import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.myvoice.app.MainActivity
import com.myvoice.app.MyVoiceApplication
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.ui.capture.CaptureScreen
import com.myvoice.app.ui.capture.CaptureViewModel
import com.myvoice.app.ui.shortcut.SavedScreen
import com.myvoice.app.ui.theme.MyVoiceTheme
import com.myvoice.app.ui.theme.voice
import com.myvoice.app.voice.VoicePhase
import java.lang.ref.WeakReference
import kotlinx.coroutines.delay

/**
 * Opens already listening, from the power button, the tile, the widget or the app icon.
 *
 * It shows over the lock screen, so it must never show anything caught earlier.
 */
class ListenActivity : ComponentActivity() {
    private val container get() = (application as MyVoiceApplication).container
    private val voice get() = container.voiceCapture
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }

    /** Counts the captures made in this window, so that each starts with a fresh screen. */
    private var round by mutableIntStateOf(0)
    private var source by mutableStateOf(CaptureSource.WIDGET)

    /** False while the phone has to be unlocked before Android can ask for the microphone. */
    private var ready by mutableStateOf(false)
    private var savedDumpId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The assistant opens this in a window layer of its own, so an earlier one can still exist.
        current.get()?.finish()
        current = WeakReference(this)
        savedDumpId = savedInstanceState?.getLong(SAVED_DUMP, 0)?.takeIf { it > 0 }
        begin(intent, isNew = savedInstanceState == null)

        setContent {
            MyVoiceTheme {
                val state by voice.state.collectAsStateWithLifecycle()
                val dumpId = savedDumpId
                val listening = dumpId != null || state.phase != VoicePhase.IDLE
                Scaffold(
                    containerColor =
                        if (listening) MaterialTheme.voice.listening else MaterialTheme.colorScheme.background,
                ) { padding ->
                    Box(
                        Modifier
                            .padding(padding)
                            .consumeWindowInsets(padding),
                    ) {
                        if (dumpId != null) {
                            LaunchedEffect(dumpId) {
                                delay(SAVED_SHOWN_MS)
                                finish()
                            }
                            SavedScreen(onOpen = { unlockThen { open(dumpId) } })
                        } else if (ready) {
                            BackHandler(onBack = ::leave)
                            CaptureScreen(
                                viewModel = viewModel(key = "capture-$round") {
                                    CaptureViewModel(container.dumpRepository, voice, source)
                                },
                                onBack = ::leave,
                                onSaved = ::onSaved,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (savedDumpId != null) {
            savedDumpId = null
            round++
        }
        begin(intent, isNew = true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        savedDumpId?.let { outState.putLong(SAVED_DUMP, it) }
    }

    private fun begin(intent: Intent, isNew: Boolean) {
        val fromAssistant = intent.action == Intent.ACTION_ASSIST
        source = if (fromAssistant) CaptureSource.ASSISTANT else CaptureSource.WIDGET
        if (isNew && fromAssistant) {
            container.assistantShortcut.recordUse()
            // Holding the button always means "listen", also when the running dump was paused.
            voice.resume()
        }
        // The question about the microphone can't appear over the lock screen.
        if (checkSelfPermission(RECORD_AUDIO) == PERMISSION_GRANTED) {
            ready = true
        } else {
            unlockThen(orElse = ::finish) { ready = true }
        }
    }

    /** Leaving while it listens keeps what was said. */
    private fun leave() {
        voice.finish()
        finish()
    }

    private fun onSaved(dumpId: Long) = when {
        // Finished from the notification while the owner is doing something else.
        !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) -> finish()
        keyguard.isKeyguardLocked -> savedDumpId = dumpId
        else -> open(dumpId)
    }

    private fun open(dumpId: Long) {
        startActivity(MainActivity.openDump(this, dumpId))
        finish()
    }

    private fun unlockThen(orElse: () -> Unit = {}, action: () -> Unit) {
        if (!keyguard.isKeyguardLocked) return action()
        keyguard.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = action()
                override fun onDismissCancelled() = orElse()
                override fun onDismissError() = orElse()
            },
        )
    }

    companion object {
        private const val SAVED_DUMP = "saved_dump"
        private const val SAVED_SHOWN_MS = 6_000L
        private var current = WeakReference<ListenActivity>(null)

        fun intent(context: Context, action: String = Intent.ACTION_VIEW): Intent =
            Intent(context, ListenActivity::class.java)
                .setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        fun pendingIntent(context: Context): PendingIntent =
            PendingIntent.getActivity(context, 0, intent(context), PendingIntent.FLAG_IMMUTABLE)
    }
}
