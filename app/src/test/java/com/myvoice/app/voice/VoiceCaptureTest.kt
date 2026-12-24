package com.myvoice.app.voice

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.DumpEntity
import com.myvoice.app.data.local.MyVoiceDatabase
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.organize.OnDeviceOrganizer
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class VoiceCaptureTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = TestScope()
    private val dispatcher = UnconfinedTestDispatcher(scope.testScheduler)
    private val database = Room.inMemoryDatabaseBuilder<MyVoiceDatabase>(context)
        .setDriver(AndroidSQLiteDriver())
        .setQueryCoroutineContext(dispatcher)
        .build()
    private val recordings by lazy { Recordings(folder.root) }
    private val repository = DumpRepository(
        dao = database.dumpDao(),
        organizer = OnDeviceOrganizer(),
        scope = scope.backgroundScope,
        deleteRecording = { recordings.delete(it) },
    )
    private val engine = FakeEngine()
    private val recorder = FakeRecorder()
    private val settings = SpeechSettings(context)
    private val voice by lazy {
        VoiceCapture(
            repository = repository,
            engine = engine,
            recorder = recorder,
            recordings = recordings,
            settings = settings,
            scope = scope.backgroundScope,
            elapsed = { scope.currentTime },
        )
    }

    @After
    fun close() = database.close()

    private suspend fun dumps() = repository.observeRecentDumps().first()

    private suspend fun onlyDump(): DumpEntity = dumps().single().dump

    @Test
    fun `words are in the database before the dump is finished`() = scope.runTest {
        voice.start()
        runCurrent()
        engine.send(SpeechEvent.Ready, SpeechEvent.Guess("I need to buy"))
        runCurrent()
        assertEquals("I need to buy", onlyDump().transcript)
        assertEquals(DumpStatus.CAPTURED, onlyDump().status)

        engine.send(SpeechEvent.Guess("I need to buy milk"))
        advanceTimeBy(1_000)
        assertEquals("I need to buy milk", onlyDump().transcript)
        assertEquals(CaptureSource.VOICE, onlyDump().source)
    }

    @Test
    fun `finishing waits for the last words, then sorts`() = scope.runTest {
        voice.start()
        runCurrent()
        engine.send(SpeechEvent.Ready, SpeechEvent.Guess("I need to buy mil"))
        voice.finish()
        assertEquals(VoicePhase.FINISHING, voice.state.value.phase)
        assertTrue(engine.finishing)

        engine.send(SpeechEvent.Settled("I need to buy milk"), SpeechEvent.Ended)
        advanceTimeBy(100)

        assertEquals(VoicePhase.FINISHED, voice.state.value.phase)
        val dump = dumps().single()
        assertEquals(dump.dump.id, voice.state.value.dumpId)
        assertEquals("I need to buy milk", dump.dump.transcript)
        assertEquals("Buy milk", dump.items.single().text)
    }

    @Test
    fun `finishing does not wait forever for a silent recognizer`() = scope.runTest {
        voice.start()
        runCurrent()
        engine.send(SpeechEvent.Ready, SpeechEvent.Guess("remember this"))
        voice.finish()
        advanceTimeBy(3_000)

        assertEquals(VoicePhase.FINISHED, voice.state.value.phase)
        assertEquals("remember this", onlyDump().transcript)
    }

    @Test
    fun `listens on after every pause and joins the words`() = scope.runTest {
        voice.start()
        runCurrent()
        engine.send(SpeechEvent.Ready, SpeechEvent.Settled("first"))
        advanceTimeBy(3_000)
        engine.send(SpeechEvent.Ended)
        runCurrent()
        engine.send(SpeechEvent.Ready)
        advanceTimeBy(5_000)
        engine.send(SpeechEvent.Failed(SpeechProblem.SILENCE))
        runCurrent()
        engine.send(SpeechEvent.Ready, SpeechEvent.Guess("second"), SpeechEvent.Failed(SpeechProblem.TROUBLE))
        advanceTimeBy(1_000)

        assertEquals(4, engine.requests.size)
        assertEquals("first second", voice.state.value.settled)
        assertEquals("first second", onlyDump().transcript)
    }

    @Test
    fun `moves to the offline recognizer when the connection is missing`() = scope.runTest {
        engine.recognizers = listOf(FakeRecognizer(offline = false), FakeRecognizer(offline = true))
        voice.start()
        runCurrent()
        engine.send(SpeechEvent.Failed(SpeechProblem.OFFLINE))
        runCurrent()

        assertTrue(engine.requests.last().recognizer.offline)
        assertTrue(engine.prepared)
        assertNull(voice.state.value.notice)
    }

    @Test
    fun `records the voice when no recognizer works, and saves that at once`() = scope.runTest {
        voice.start()
        runCurrent()
        // First without the newer options, then not at all.
        engine.send(SpeechEvent.Failed(SpeechProblem.UNUSABLE))
        runCurrent()
        assertTrue(engine.requests.last().plain)
        engine.send(SpeechEvent.Failed(SpeechProblem.UNUSABLE))
        advanceTimeBy(100)

        assertEquals(VoiceNotice.RECORDING_ONLY, voice.state.value.notice)
        assertEquals(recorder.file!!.name, onlyDump().audioFile)

        voice.pause()
        assertFalse(recorder.running)
        voice.resume()
        assertTrue(recorder.running)
        voice.finish()
        runCurrent()

        assertEquals(VoicePhase.FINISHED, voice.state.value.phase)
        assertEquals("", onlyDump().transcript)
        // There is nothing to sort until it is turned into text.
        assertEquals(DumpStatus.CAPTURED, onlyDump().status)
    }

    @Test
    fun `a recognizer that keeps failing is given up`() = scope.runTest {
        voice.start()
        advanceTimeBy(100)
        repeat(20) {
            if (!recorder.running) engine.send(SpeechEvent.Failed(SpeechProblem.TROUBLE))
            advanceTimeBy(2_000)
        }
        assertTrue(recorder.running)
        assertEquals(5, engine.requests.size)
    }

    @Test
    fun `a recognizer that says nothing at all is replaced`() = scope.runTest {
        voice.start()
        advanceTimeBy(60_000)
        assertTrue(recorder.running)
    }

    @Test
    fun `pausing keeps the words and stops the microphone`() = scope.runTest {
        voice.start()
        runCurrent()
        engine.send(SpeechEvent.Ready, SpeechEvent.Guess("before"))
        advanceTimeBy(4_000)
        voice.pause()
        assertNull(engine.listener)
        advanceTimeBy(60_000)
        assertEquals(4_000, voice.state.value.elapsed(currentTime))

        voice.resume()
        runCurrent()
        engine.send(SpeechEvent.Ready, SpeechEvent.Guess("after"))
        runCurrent()
        assertEquals("before after", voice.state.value.settled + " " + voice.state.value.guess)
    }

    @Test
    fun `a long silence pauses by itself`() = scope.runTest {
        voice.start()
        repeat(40) {
            runCurrent()
            engine.send(SpeechEvent.Ready)
            advanceTimeBy(5_000)
            engine.send(SpeechEvent.Failed(SpeechProblem.SILENCE))
        }
        assertEquals(VoicePhase.PAUSED, voice.state.value.phase)
        assertEquals(VoiceNotice.LONG_SILENCE, voice.state.value.notice)
    }

    @Test
    fun `switching the language goes on in the same dump`() = scope.runTest {
        settings.setLanguage(SpeechLanguage.ENGLISH)
        voice.start()
        runCurrent()
        engine.send(SpeechEvent.Ready, SpeechEvent.Guess("buy bread"))
        voice.setLanguage(SpeechLanguage.ARABIC)
        runCurrent()
        assertEquals(SpeechLanguage.ARABIC, engine.requests.last().language)
        engine.send(SpeechEvent.Ready, SpeechEvent.Settled("وحليب"))
        advanceTimeBy(1_000)

        assertEquals("buy bread وحليب", onlyDump().transcript)
        // Neither language alone describes it.
        assertNull(onlyDump().languageTag)
        assertEquals(SpeechLanguage.ARABIC, SpeechSettings(context).language.value)
    }

    @Test
    fun `discarding leaves nothing behind`() = scope.runTest {
        engine.recognizers = emptyList()
        voice.start()
        advanceTimeBy(1_000)
        val file = recorder.file!!
        assertNotNull(onlyDump().audioFile)

        voice.discard()
        advanceTimeBy(1_000)

        assertEquals(VoicePhase.IDLE, voice.state.value.phase)
        assertTrue(dumps().isEmpty())
        assertFalse(file.exists())
    }

    @Test
    fun `a dump without words is not kept`() = scope.runTest {
        voice.start()
        runCurrent()
        engine.send(SpeechEvent.Ready)
        voice.finish()
        advanceTimeBy(3_000)

        assertEquals(VoicePhase.FINISHED, voice.state.value.phase)
        assertNull(voice.state.value.dumpId)
        assertTrue(dumps().isEmpty())
    }

    @Test
    fun `transcribed words join the dump and get sorted`() = scope.runTest {
        engine.recognizers = emptyList()
        voice.start()
        advanceTimeBy(1_000)
        voice.finish()
        runCurrent()
        val dump = onlyDump()

        repository.addTranscribedWords(dump.id, "I need to buy milk", recordings.markTranscribed(dump.audioFile!!))
        runCurrent()

        val saved = dumps().single()
        assertEquals("I need to buy milk", saved.dump.transcript)
        assertTrue(Recordings.isTranscribed(saved.dump.audioFile!!))
        assertEquals("Buy milk", saved.items.single().text)
    }
}

private data class FakeRecognizer(override val offline: Boolean) : Recognizer

private class FakeEngine : SpeechEngine {
    var recognizers: List<Recognizer> = listOf(FakeRecognizer(offline = false))
    val requests = mutableListOf<SpeechRequest>()
    var listener: ((SpeechEvent) -> Unit)? = null
    var finishing = false
    var prepared = false

    fun send(vararg events: SpeechEvent) = events.forEach { listener?.invoke(it) }

    override suspend fun recognizers() = recognizers

    override suspend fun prepare() {
        prepared = true
    }

    override fun listen(request: SpeechRequest, onEvent: (SpeechEvent) -> Unit) {
        requests += request
        listener = onEvent
    }

    override fun finish() {
        finishing = true
    }

    override fun release() {
        listener = null
    }
}

private class FakeRecorder : VoiceRecorder {
    var file: File? = null
    var running = false

    override fun start(file: File, onLevel: (Float) -> Unit): Boolean {
        file.appendText("sound")
        this.file = file
        running = true
        return true
    }

    override fun stop() {
        running = false
    }
}
