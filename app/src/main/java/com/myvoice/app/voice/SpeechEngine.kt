package com.myvoice.app.voice

import android.os.ParcelFileDescriptor

/**
 * Turns speech into words. One [listen] call is one short session: recognizers stop by themselves at
 * pauses, and [VoiceCapture] starts the next one. All calls and events are on the main thread.
 */
interface SpeechEngine {
    /** The recognizers worth trying now, best first. Empty when the phone has none. */
    suspend fun recognizers(): List<Recognizer>

    /** Looks up the phone's offline language packs. Call it before the first offline session. */
    suspend fun prepare()

    fun listen(request: SpeechRequest, onEvent: (SpeechEvent) -> Unit)

    /** Asks for the final words of the running session. They arrive as events. */
    fun finish()

    /** Ends the running session at once. No more events arrive. */
    fun release()
}

/** One speech recognizer on the phone. */
interface Recognizer {
    /** True when it works without a connection. */
    val offline: Boolean
}

data class SpeechRequest(
    val recognizer: Recognizer,
    val language: SpeechLanguage,
    /** Leaves out the newer options, for recognizers that fail on them. */
    val plain: Boolean = false,
    /** 16 kHz mono 16-bit audio to use in place of the microphone. */
    val audio: ParcelFileDescriptor? = null,
)

sealed interface SpeechEvent {
    /** The recognizer is listening. */
    data object Ready : SpeechEvent

    /** Loudness from 0 to 1. */
    data class Level(val value: Float) : SpeechEvent

    data class Guess(val words: String) : SpeechEvent

    data class Settled(val words: String) : SpeechEvent

    /** The session ended normally. */
    data object Ended : SpeechEvent

    data class Failed(val problem: SpeechProblem) : SpeechEvent
}

enum class SpeechProblem {
    /** Nobody spoke. */
    SILENCE,

    /** The recognizer is busy or crashed. Trying again may help. */
    TROUBLE,

    /** It needs a connection and has none. */
    OFFLINE,

    /** This recognizer can't do what was asked, for example the language. */
    UNUSABLE,

    /** Something else has the microphone. */
    MICROPHONE,
}
