package com.myvoice.app.voice

import android.os.Build
import android.os.ParcelFileDescriptor
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.DumpEntity
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface Transcription {
    data class Running(val progress: Float) : Transcription
    data object Failed : Transcription
}

/**
 * Turns saved recordings into words with the phone's own recognizers. Nothing is sent anywhere by the app itself.
 *
 * Reading a file works from Android 13, and only with recognizers that support it. Where it fails, the
 * recording stays untouched.
 */
class RecordingTranscriber(
    private val repository: DumpRepository,
    private val recordings: Recordings,
    private val engine: SpeechEngine,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null
    private val _state = MutableStateFlow(emptyMap<Long, Transcription>())

    /** What is happening to each dump's recording, by dump id. */
    val state: StateFlow<Map<Long, Transcription>> = _state.asStateFlow()

    val isSupported get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** Returns at once. Runs one recording at a time, because the phone has one recognizer. */
    fun transcribe(dump: DumpEntity, language: SpeechLanguage) {
        val name = dump.audioFile ?: return
        if (_state.value.values.any { it is Transcription.Running }) return
        _state.update { it + (dump.id to Transcription.Running(0f)) }
        job = scope.launch {
            val words = try {
                words(recordings.file(name), language) { progress ->
                    _state.update { it + (dump.id to Transcription.Running(progress)) }
                }
            } catch (_: IOException) {
                null
            } finally {
                engine.release()
            }
            if (words.isNullOrBlank()) {
                _state.update { it + (dump.id to Transcription.Failed) }
            } else {
                repository.addTranscribedWords(dump.id, words, recordings.markTranscribed(name))
                _state.update { it - dump.id }
            }
        }
    }

    /** Frees the phone's recognizer for live listening. The recording stays as it was. */
    fun cancel() {
        job?.cancel()
        _state.update { all -> all.filterValues { it !is Transcription.Running } }
    }

    /** Null when any part could not be read, so that a recording never counts as done with parts missing. */
    private suspend fun words(file: File, language: SpeechLanguage, onProgress: (Float) -> Unit): String? {
        val parts = withContext(Dispatchers.IO) { splitAtPauses(file) }
        engine.prepare()
        for (recognizer in engine.recognizers()) {
            val words = mutableListOf<String>()
            val complete = parts.withIndex().all { (index, part) ->
                onProgress(index.toFloat() / parts.size)
                val heard = words(file, part, SpeechRequest(recognizer, language))
                    ?: words(file, part, SpeechRequest(recognizer, language, plain = true))
                heard?.let(words::add) != null
            }
            if (complete) return words.filter { it.isNotEmpty() }.joinToString(" ")
        }
        return null
    }

    /** The words of one part, empty when nobody speaks in it, or null when the recognizer failed. */
    private suspend fun words(file: File, part: SoundPart, request: SpeechRequest): String? {
        val (output, input) = ParcelFileDescriptor.createPipe()
        val transcript = Transcript()
        val result = CompletableDeferred<Boolean>()
        val fed = CompletableDeferred<Boolean>()
        scope.launch(Dispatchers.IO) { fed.complete(feed(file, part, input)) }
        engine.listen(request.copy(audio = output)) { event ->
            when (event) {
                is SpeechEvent.Guess -> transcript.hear(event.words)
                is SpeechEvent.Settled -> transcript.settle(event.words)
                SpeechEvent.Ended -> result.complete(true)
                is SpeechEvent.Failed -> result.complete(event.problem == SpeechProblem.SILENCE)
                else -> Unit
            }
        }
        val heard = withTimeoutOrNull(PART_TIMEOUT) { result.await() } ?: false
        engine.release()
        // Closing our end stops the feeding when the recognizer never read it.
        output.close()
        // A recognizer without support for files listens to the microphone instead and leaves the pipe full.
        val read = withTimeoutOrNull(CLOSE_TIMEOUT) { fed.await() } ?: false
        if (!read || !heard) return null
        transcript.settleGuess()
        return transcript.text
    }

    private fun feed(file: File, part: SoundPart, input: ParcelFileDescriptor): Boolean = try {
        ParcelFileDescriptor.AutoCloseOutputStream(input).use { out ->
            FileInputStream(file).use { sound ->
                sound.channel.position(WAV_HEADER + part.start)
                val buffer = ByteArray(BYTES_PER_SECOND / 10)
                var left = part.length
                while (left > 0) {
                    val read = sound.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    left -= read
                }
            }
            // As much silence as a pipe holds. Once it is in, the recognizer has read all of the speech.
            out.write(ByteArray(PIPE_SIZE))
        }
        true
    } catch (_: IOException) {
        false
    }

    private companion object {
        const val PART_TIMEOUT = 90_000L
        const val CLOSE_TIMEOUT = 2_000L
        const val PIPE_SIZE = 64 * 1024
    }
}

/** A stretch of sound, in bytes after the header. */
internal data class SoundPart(val start: Long, val length: Long)

/**
 * Cuts a recording at pauses into parts that a recognizer takes in one go. Services limit a request to about
 * a minute, and some stop at the first pause.
 */
internal fun splitAtPauses(file: File): List<SoundPart> {
    val frame = BYTES_PER_SECOND / FRAMES_PER_SECOND
    val parts = mutableListOf<SoundPart>()
    var start = 0L
    var position = 0L
    var quiet = 0
    var hasVoice = false
    fun cut() {
        if (hasVoice) parts += SoundPart(start, position - start)
        start = position
        quiet = 0
        hasVoice = false
    }
    file.inputStream().buffered(BYTES_PER_SECOND).use { sound ->
        sound.skip(WAV_HEADER.toLong())
        val buffer = ByteArray(frame)
        while (true) {
            val read = sound.read(buffer, 0, frame)
            if (read <= 0) break
            position += read
            if (loudness(buffer, read) > QUIET) {
                hasVoice = true
                quiet = 0
            } else {
                quiet++
            }
            val frames = (position - start) / frame
            // The longer a part gets, the shorter the pause that ends it.
            val pause = if (frames > 15 * FRAMES_PER_SECOND) FRAMES_PER_SECOND / 4 else FRAMES_PER_SECOND
            if (quiet >= pause || frames >= LONGEST_PART * FRAMES_PER_SECOND) cut()
        }
        cut()
    }
    return parts
}

private const val FRAMES_PER_SECOND = 20
private const val LONGEST_PART = 45
private const val QUIET = 0.12f
