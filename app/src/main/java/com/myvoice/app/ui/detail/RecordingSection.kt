package com.myvoice.app.ui.detail

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.MyVoiceApplication
import com.myvoice.app.R
import com.myvoice.app.data.local.DumpEntity
import com.myvoice.app.ui.components.LineMark
import com.myvoice.app.ui.components.LineRow
import com.myvoice.app.ui.components.RowOutline
import com.myvoice.app.voice.Recordings
import com.myvoice.app.voice.SpeechLanguage
import com.myvoice.app.voice.Transcription
import java.io.File
import java.io.IOException

/** Plays the recording of a dump whose speech could not be shown as words, and turns it into text. */
@Composable
fun RecordingSection(dump: DumpEntity) {
    val audioFile = dump.audioFile ?: return
    val container = (LocalContext.current.applicationContext as MyVoiceApplication).container
    val transcriber = container.recordingTranscriber
    val transcriptions by transcriber.state.collectAsStateWithLifecycle()
    val language by container.speechSettings.language.collectAsStateWithLifecycle()

    LineRow(LineMark.TALK, outline = RowOutline.WHOLE, trailing = { PlayButton(container.recordings.file(audioFile)) }) {
        Text(
            stringResource(R.string.recording_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        if (Recordings.isTranscribed(audioFile)) return@LineRow
        val transcription = transcriptions[dump.id]
        when {
            !transcriber.isSupported -> Note(stringResource(R.string.recording_unsupported))
            transcription is Transcription.Running ->
                Note(stringResource(R.string.recording_transcribing, (transcription.progress * 100).toInt()))
            else -> {
                if (transcription is Transcription.Failed) Note(stringResource(R.string.recording_failed))
                Text(stringResource(R.string.recording_transcribe), style = MaterialTheme.typography.bodyMedium)
                // The recording may be in either language, whatever was chosen while speaking.
                val spoken = SpeechLanguage.of(dump.languageTag) ?: language
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf(spoken) + (SpeechLanguage.entries - spoken)).forEach { option ->
                        OutlinedButton(onClick = { transcriber.transcribe(dump, option) }) {
                            Text(option.ownName, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PlayButton(file: File) {
    var player by remember(file) { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(file) {
        onDispose { player?.release() }
    }
    IconButton(
        onClick = {
            player?.release()
            player = if (player == null) play(file) { player = null } else null
        },
    ) {
        Icon(
            painterResource(if (player == null) R.drawable.ic_play else R.drawable.ic_pause),
            contentDescription = stringResource(if (player == null) R.string.recording_play else R.string.recording_stop),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun play(file: File, onEnd: () -> Unit): MediaPlayer? {
    val player = MediaPlayer()
    return try {
        player.setDataSource(file.path)
        player.setOnCompletionListener {
            it.release()
            onEnd()
        }
        player.prepare()
        player.start()
        player
    } catch (_: IOException) {
        player.release()
        null
    }
}
