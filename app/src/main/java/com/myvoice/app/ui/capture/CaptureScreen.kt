package com.myvoice.app.ui.capture

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.voice.VoicePhase
import kotlinx.coroutines.flow.first

private enum class CaptureMode {
    /** Waiting for the owner to allow the microphone. */
    ASKING,
    LISTENING,
    TYPING,
}

/** A new dump. It listens at once, and typing is the quiet option. */
@Composable
fun CaptureScreen(viewModel: CaptureViewModel, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val context = LocalContext.current
    val voice = viewModel.voice
    var mode by rememberSaveable { mutableStateOf(CaptureMode.ASKING) }
    var microphoneDenied by rememberSaveable { mutableStateOf(false) }
    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnSaved by rememberUpdatedState(onSaved)

    fun listen() {
        viewModel.listen()
        microphoneDenied = false
        mode = CaptureMode.LISTENING
    }

    val permissions = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
        // Notifications are optional: without them only the pause and done buttons outside the app are missing.
        if (context.hasMicrophone()) {
            listen()
        } else {
            microphoneDenied = true
            mode = CaptureMode.TYPING
        }
    }

    fun listenOrAsk() {
        if (context.hasMicrophone()) listen() else permissions.launch(voicePermissions)
    }

    LaunchedEffect(Unit) {
        if (mode == CaptureMode.ASKING) listenOrAsk()
    }
    LaunchedEffect(mode) {
        if (mode != CaptureMode.LISTENING) return@LaunchedEffect
        val end = voice.state.first { it.phase == VoicePhase.FINISHED || it.phase == VoicePhase.IDLE }
        if (mode != CaptureMode.LISTENING) return@LaunchedEffect
        voice.clear()
        val dumpId = end.dumpId
        // No dump means that nothing was said, or that it was thrown away.
        if (dumpId != null) currentOnSaved(dumpId) else currentOnBack()
    }

    when (mode) {
        CaptureMode.ASKING -> Unit
        CaptureMode.LISTENING -> ListeningScreen(
            voice = voice,
            onType = {
                mode = CaptureMode.TYPING
                voice.discard()
            },
        )
        CaptureMode.TYPING -> {
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(state.savedDumpId) { state.savedDumpId?.let { currentOnSaved(it) } }
            TypingScreen(
                saving = state.saving,
                microphoneDenied = microphoneDenied,
                onSave = viewModel::save,
                onSpeak = ::listenOrAsk,
                onBack = onBack,
            )
        }
    }
}

private val voicePermissions = buildList {
    add(Manifest.permission.RECORD_AUDIO)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

private fun Context.hasMicrophone() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
