package com.myvoice.app.voice

import android.os.SystemClock
import android.util.Log
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.domain.CaptureSource
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class VoicePhase { IDLE, LISTENING, PAUSED, FINISHING, FINISHED }

enum class VoiceNotice {
    /** No recognizer works, so the voice itself is being kept. */
    RECORDING_ONLY,

    /** Another app, such as a call, has the microphone. */
    MICROPHONE_BUSY,

    /** Paused after a long silence. */
    LONG_SILENCE,
}

data class VoiceState(
    val phase: VoicePhase = VoicePhase.IDLE,
    /** Words the recognizer is sure of. */
    val settled: String = "",
    /** The newest words, which may still change. */
    val guess: String = "",
    val language: SpeechLanguage = SpeechLanguage.ENGLISH,
    val notice: VoiceNotice? = null,
    /** Listening time before [listeningSince]. */
    val listenedMs: Long = 0,
    /** On the clock of [SystemClock.elapsedRealtime]. Null while paused. */
    val listeningSince: Long? = null,
    /** The saved dump. Null until there is something to save. */
    val dumpId: Long? = null,
) {
    val hasWords get() = settled.isNotEmpty() || guess.isNotEmpty()

    fun elapsed(now: Long) = listenedMs + (listeningSince?.let { now - it } ?: 0)
}

/**
 * One voice dump from the first word to the last.
 *
 * Recognizers stop at every pause, lose their connection and crash. This class starts them again, moves on to
 * the next one, and in the end records the plain voice. Words go to the database while they are being said.
 *
 * It belongs to the app, not to a screen, and [VoiceService] keeps it alive in the background.
 * Call it on the main thread.
 */
class VoiceCapture(
    private val repository: DumpRepository,
    private val engine: SpeechEngine,
    private val recorder: VoiceRecorder,
    private val recordings: Recordings,
    private val settings: SpeechSettings,
    private val scope: CoroutineScope,
    /** Called when listening starts, to keep the app alive in the background. */
    private val onStarted: () -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
    private val elapsed: () -> Long = SystemClock::elapsedRealtime,
) {
    private val _state = MutableStateFlow(VoiceState(language = settings.language.value))
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    private val _level = MutableStateFlow(0f)

    /** Loudness from 0 to 1. Changes many times a second, so it is apart from [state]. */
    val level: StateFlow<Float> = _level.asStateFlow()

    private var draft = DumpDraft(repository, CaptureSource.VOICE, now)
    private var transcript = Transcript()
    private var languages = mutableSetOf<SpeechLanguage>()
    private var audioFile: File? = null

    /** The recognizers left to try, best first. */
    private var recognizers = emptyList<Recognizer>()
    private var plain = false
    private var failures = 0

    /** True once the current recognizer has returned words in this dump. */
    private var recognizerWorked = false

    private var sessionRunning = false
    private var sessionReady = false
    private var sessionStartedAt = 0L
    private var lastEventAt = 0L
    private var lastVoiceAt = 0L

    /** The next step: start a session, try again or give up waiting. Only one is planned at a time. */
    private var step: Job? = null
    private var watch: Job? = null
    private var saver: Job? = null
    private var unsaved = false

    /** Starts a new dump. Does nothing when one is already running. */
    fun start(source: CaptureSource = CaptureSource.VOICE) {
        if (isActive) return
        draft = DumpDraft(repository, source, now)
        transcript = Transcript()
        languages = mutableSetOf()
        audioFile = null
        unsaved = false
        _state.value = VoiceState(language = settings.language.value)
        onStarted()
        listen()
    }

    fun pause() = pause(notice = null)

    fun resume() {
        if (_state.value.phase == VoicePhase.PAUSED) listen()
    }

    /** Switches the spoken language. Words so far stay as they are. */
    fun setLanguage(language: SpeechLanguage) {
        if (language == _state.value.language) return
        settings.setLanguage(language)
        _state.update { it.copy(language = language) }
        if (_state.value.phase == VoicePhase.LISTENING) {
            languages += language
            if (audioFile == null) {
                stopSession()
                chooseRecognizer()
            }
        }
    }

    /** Stops listening, waits a moment for the last words, saves, and hands the dump over for sorting. */
    fun finish() {
        when (_state.value.phase) {
            VoicePhase.LISTENING -> {
                stopClock(VoicePhase.FINISHING)
                step?.cancel()
                if (sessionRunning && sessionReady) {
                    engine.finish()
                    plan(LAST_WORDS_WAIT) { complete() }
                } else {
                    complete()
                }
            }
            VoicePhase.PAUSED -> complete()
            else -> Unit
        }
    }

    /** Throws the dump away, with everything saved for it. */
    fun discard() {
        if (!isActive) return
        stopAll()
        unsaved = false
        val discarded = draft
        val audio = audioFile
        _state.value = VoiceState(language = _state.value.language)
        scope.launch {
            discarded.discard()
            audio?.delete()
        }
    }

    /** Call when the finished dump has been shown. */
    fun clear() {
        if (_state.value.phase == VoicePhase.FINISHED) _state.value = VoiceState(language = _state.value.language)
    }

    val isActive get() = _state.value.phase !in setOf(VoicePhase.IDLE, VoicePhase.FINISHED)

    // Listening

    private fun listen() {
        val time = elapsed()
        lastVoiceAt = time
        languages += _state.value.language
        _state.update {
            it.copy(
                phase = VoicePhase.LISTENING,
                listeningSince = time,
                notice = if (audioFile != null) VoiceNotice.RECORDING_ONLY else null,
            )
        }
        watch?.cancel()
        watch = scope.launch {
            while (true) {
                delay(WATCH_INTERVAL.milliseconds)
                checkListening()
            }
        }
        // Once a dump has a recording it stays with it, so that its words keep their order.
        if (audioFile != null) recordVoice() else chooseRecognizer()
    }

    private fun chooseRecognizer() {
        failures = 0
        plain = false
        recognizerWorked = false
        plan {
            recognizers = engine.recognizers()
            startWithRecognizer()
        }
    }

    private suspend fun startWithRecognizer() {
        if (recognizers.firstOrNull()?.offline == true) engine.prepare()
        startSession()
    }

    private fun startSession() {
        val recognizer = recognizers.firstOrNull() ?: return recordVoice()
        transcript.startSession()
        val time = elapsed()
        sessionRunning = true
        sessionReady = false
        sessionStartedAt = time
        lastEventAt = time
        engine.listen(SpeechRequest(recognizer, _state.value.language, plain), ::onEvent)
    }

    private fun onEvent(event: SpeechEvent) {
        if (!sessionRunning) return
        lastEventAt = elapsed()
        when (event) {
            SpeechEvent.Ready -> sessionReady = true
            is SpeechEvent.Level -> _level.value = event.value
            is SpeechEvent.Guess -> {
                transcript.hear(event.words)
                onWords()
            }
            is SpeechEvent.Settled -> {
                transcript.settle(event.words)
                onWords()
            }
            SpeechEvent.Ended -> onSessionEnd(problem = null)
            is SpeechEvent.Failed -> onSessionEnd(event.problem)
        }
    }

    private fun onWords() {
        failures = 0
        recognizerWorked = true
        lastVoiceAt = elapsed()
        publishWords()
    }

    private fun onSessionEnd(problem: SpeechProblem?) {
        val lasted = elapsed() - sessionStartedAt
        stopSession()
        if (_state.value.phase == VoicePhase.FINISHING) return complete()
        when {
            problem == SpeechProblem.MICROPHONE -> {
                failures++
                if (failures > MICROPHONE_TRIES) pause(VoiceNotice.MICROPHONE_BUSY) else tryAgain()
            }
            problem == SpeechProblem.OFFLINE && !recognizerWorked -> dropRecognizer()
            problem == SpeechProblem.UNUSABLE && plain -> dropRecognizer()
            problem == SpeechProblem.UNUSABLE -> {
                plain = true
                tryAgain()
            }
            // A pause in the speech is normal. Ending at once, again and again, is not.
            (problem == null || problem == SpeechProblem.SILENCE) && lasted > SHORT_SESSION -> plan { startSession() }
            else -> {
                failures++
                if (failures >= 2) plain = true
                if (failures > TRIES) dropRecognizer() else tryAgain()
            }
        }
    }

    private fun tryAgain() = plan(RETRY_WAIT * failures) { startSession() }

    private fun dropRecognizer() {
        recognizers = recognizers.drop(1)
        failures = 0
        plain = false
        recognizerWorked = false
        plan { startWithRecognizer() }
    }

    /** The last resort: keeps the sound, to be turned into text later. */
    private fun recordVoice() {
        val file = audioFile ?: recordings.newFile(now())
        if (!recorder.start(file) { _level.value = it }) return pause(VoiceNotice.MICROPHONE_BUSY)
        audioFile = file
        _state.update { it.copy(notice = VoiceNotice.RECORDING_ONLY) }
        requestSave()
    }

    private fun checkListening() {
        val time = elapsed()
        if (audioFile != null && _level.value > VOICE_LEVEL) lastVoiceAt = time
        when {
            _state.value.phase != VoicePhase.LISTENING -> Unit
            time - lastVoiceAt > LONG_SILENCE -> pause(VoiceNotice.LONG_SILENCE)
            // Some recognizers go quiet without saying that they stopped.
            sessionRunning && time - lastEventAt > NO_EVENTS -> {
                onSessionEnd(if (sessionReady) null else SpeechProblem.TROUBLE)
            }
        }
    }

    private fun pause(notice: VoiceNotice?) {
        if (_state.value.phase != VoicePhase.LISTENING) return
        stopAll()
        stopClock(VoicePhase.PAUSED)
        _state.update { it.copy(notice = notice ?: it.notice.takeIf { _ -> audioFile != null }) }
        requestSave()
    }

    private fun complete() {
        stopAll()
        unsaved = false
        _state.update { it.copy(phase = VoicePhase.FINISHING) }
        val finished = draft
        scope.launch {
            val id = save(finished)
            if (id == null && (_state.value.hasWords || audioFile != null)) {
                // Saving failed. Keep the words on screen, where they can still be copied.
                _state.update { it.copy(phase = VoicePhase.PAUSED) }
                return@launch
            }
            if (id != null && _state.value.hasWords) repository.requestOrganize(id)
            _state.update { it.copy(phase = VoicePhase.FINISHED, dumpId = id) }
        }
    }

    private fun stopSession() {
        sessionRunning = false
        engine.release()
        transcript.settleGuess()
        publishWords()
        _level.value = 0f
    }

    private fun stopAll() {
        step?.cancel()
        watch?.cancel()
        stopSession()
        recorder.stop()
        _level.value = 0f
    }

    private fun stopClock(phase: VoicePhase) {
        _state.update { it.copy(phase = phase, listenedMs = it.elapsed(elapsed()), listeningSince = null) }
    }

    private fun plan(wait: Long = 0, action: suspend () -> Unit) {
        step?.cancel()
        step = scope.launch {
            delay(wait.milliseconds)
            action()
        }
    }

    // Saving

    private fun publishWords() {
        val settled = transcript.settled
        val guess = transcript.guess
        if (settled == _state.value.settled && guess == _state.value.guess) return
        _state.update { it.copy(settled = settled, guess = guess) }
        requestSave()
    }

    /** Saves soon, and at most every [SAVE_INTERVAL]. */
    private fun requestSave() {
        unsaved = true
        if (saver?.isActive == true) return
        saver = scope.launch {
            while (unsaved) {
                unsaved = false
                save(draft)
                delay(SAVE_INTERVAL.milliseconds)
            }
        }
    }

    private suspend fun save(draft: DumpDraft): Long? = try {
        draft.save(
            words = transcript.text,
            languageTag = languages.singleOrNull()?.code,
            audioFile = audioFile?.name,
            durationMs = _state.value.elapsed(elapsed()),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Log the type only: messages could carry the user's words.
        Log.w("VoiceCapture", "Saving failed: ${e.javaClass.simpleName}")
        null
    }

    private companion object {
        const val SAVE_INTERVAL = 400L
        const val WATCH_INTERVAL = 1_000L
        const val LAST_WORDS_WAIT = 2_000L
        const val RETRY_WAIT = 300L
        const val TRIES = 4
        const val MICROPHONE_TRIES = 2

        /** A session that ends sooner than this did not really listen. */
        const val SHORT_SESSION = 700L

        const val NO_EVENTS = 8_000L
        const val LONG_SILENCE = 3 * 60_000L

        /** Louder than a quiet room. */
        const val VOICE_LEVEL = 0.35f
    }
}

/** The database side of one voice dump. Saves run one after another, and none can bring back a discarded dump. */
private class DumpDraft(
    private val repository: DumpRepository,
    private val source: CaptureSource,
    now: () -> Long,
) {
    private val lock = Mutex()
    private val startedAt = now()
    private var id: Long? = null
    private var discarded = false

    /** Returns the id of the dump, or null while there is nothing worth saving. */
    suspend fun save(words: String, languageTag: String?, audioFile: String?, durationMs: Long): Long? = lock.withLock {
        if (discarded || (words.isBlank() && audioFile == null && id == null)) return id
        id = repository.saveVoice(id, words, source, languageTag, audioFile, durationMs, startedAt)
        id
    }

    suspend fun discard() = lock.withLock {
        discarded = true
        id?.let { repository.deleteDump(it) }
    }
}
