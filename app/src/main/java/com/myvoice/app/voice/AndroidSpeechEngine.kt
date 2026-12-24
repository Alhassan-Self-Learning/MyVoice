package com.myvoice.app.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.annotation.RequiresApi
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Speech recognition by the services on the phone, such as Google's or Samsung's. */
class AndroidSpeechEngine(private val context: Context) : SpeechEngine {
    private data class Service(
        /** Null for Android's own on-device recognizer. */
        val component: ComponentName?,
        override val offline: Boolean,
    ) : Recognizer

    private var running: SpeechRecognizer? = null

    /** The language packs of each offline service. Null until [prepare] has asked. */
    private var packs: Map<Service, List<String>>? = null

    override suspend fun recognizers(): List<Recognizer> =
        (if (isOnline()) listOfNotNull(mainService()) else emptyList()) + offlineServices()

    override suspend fun prepare() {
        if (packs != null) return
        packs = offlineServices().associateWith { service ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                support(service)?.installedOnDeviceLanguages.orEmpty()
            } else {
                emptyList()
            }
        }
    }

    override fun listen(request: SpeechRequest, onEvent: (SpeechEvent) -> Unit) {
        release()
        val service = request.recognizer as Service
        try {
            val recognizer = create(service)
            running = recognizer
            recognizer.setRecognitionListener(Listener { event -> if (running === recognizer) onEvent(event) })
            recognizer.startListening(intent(service, request))
        } catch (e: RuntimeException) {
            // Phone makers' services fail in ways the documentation doesn't list.
            Log.w(TAG, "Could not start listening: ${e.javaClass.simpleName}")
            release()
            onEvent(SpeechEvent.Failed(SpeechProblem.UNUSABLE))
        }
    }

    override fun finish() {
        running?.stopListening()
    }

    override fun release() {
        val recognizer = running ?: return
        running = null
        recognizer.destroy()
    }

    /** Whether each language works without a connection. Null when the phone can't tell. */
    suspend fun offlineLanguages(): Map<SpeechLanguage, OfflineLanguage>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val supports = offlineServices().mapNotNull { support(it) }
        if (supports.isEmpty()) return null
        return SpeechLanguage.entries.associateWith { language ->
            when {
                supports.any { it.installedOnDeviceLanguages.any(language::matches) } -> OfflineLanguage.READY
                supports.any { it.pendingOnDeviceLanguages.any(language::matches) } -> OfflineLanguage.DOWNLOADING
                supports.any { it.supportedOnDeviceLanguages.any(language::matches) } -> OfflineLanguage.AVAILABLE
                else -> OfflineLanguage.UNSUPPORTED
            }
        }
    }

    /** Asks the phone to download the pack for [language]. The phone may ask the owner first. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    suspend fun download(language: SpeechLanguage) {
        val (service, support) = offlineServices().firstNotNullOfOrNull { service ->
            support(service)
                ?.takeIf { it.supportedOnDeviceLanguages.any(language::matches) }
                ?.let { service to it }
        } ?: return
        val tag = bestTag(language, support.supportedOnDeviceLanguages) ?: return
        packs = null
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
        val recognizer = create(service)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            suspendCancellableCoroutine { waiting ->
                fun done() {
                    if (waiting.isActive) waiting.resume(Unit)
                }
                recognizer.triggerModelDownload(
                    intent,
                    context.mainExecutor,
                    object : ModelDownloadListener {
                        override fun onProgress(completedPercent: Int) = Unit
                        override fun onSuccess() = done()
                        override fun onScheduled() = done()
                        override fun onError(error: Int) = done()
                    },
                )
                waiting.invokeOnCancellation { context.mainExecutor.execute { recognizer.destroy() } }
            }
            recognizer.destroy()
        } else {
            recognizer.triggerModelDownload(intent)
            // Destroying the recognizer at once could drop the request.
            Handler(Looper.getMainLooper()).postDelayed({ recognizer.destroy() }, SUPPORT_TIMEOUT)
        }
    }

    private fun isOnline(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun installedServices(): List<ComponentName> =
        context.packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
            .mapNotNull { it.serviceInfo }
            // An assistant app must declare a recognizer too. This app's own one does nothing.
            .filter { it.exported && it.packageName != context.packageName }
            .map { ComponentName(it.packageName, it.name) }

    /**
     * The phone's default service, unless that is a phone maker's own while Google's is there:
     * those often know no Arabic.
     */
    private fun mainService(): Service? {
        val services = installedServices()
        val default = Settings.Secure.getString(context.contentResolver, "voice_recognition_service")
            ?.let(ComponentName::unflattenFromString)
            ?.takeIf { it in services }
        val google = services.firstOrNull { it.packageName == GOOGLE_APP }
        val best = default?.takeIf { it.packageName.startsWith("com.google.") } ?: google ?: default
        return (best ?: services.firstOrNull())?.let { Service(it, offline = false) }
    }

    private fun offlineServices(): List<Service> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            add(Service(component = null, offline = true))
        }
        installedServices().firstOrNull { it.packageName == GOOGLE_SPEECH }?.let {
            add(Service(it, offline = true))
        }
        mainService()?.let { add(it.copy(offline = true)) }
    }.distinct()

    private fun create(service: Service): SpeechRecognizer =
        if (service.component != null) {
            // Never the phone's default: becoming the assistant app can make this app's empty recognizer the default.
            SpeechRecognizer.createSpeechRecognizer(context, service.component)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            error("No on-device recognizer before Android 12")
        }

    private suspend fun support(service: Service): RecognitionSupport? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val recognizer = try {
            create(service)
        } catch (_: RuntimeException) {
            return null
        }
        return try {
            withTimeoutOrNull(SUPPORT_TIMEOUT) {
                suspendCancellableCoroutine { waiting ->
                    recognizer.checkRecognitionSupport(
                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH),
                        context.mainExecutor,
                        object : RecognitionSupportCallback {
                            override fun onSupportResult(support: RecognitionSupport) {
                                if (waiting.isActive) waiting.resume(support)
                            }

                            override fun onError(error: Int) {
                                if (waiting.isActive) waiting.resume(null)
                            }
                        },
                    )
                }
            }
        } finally {
            recognizer.destroy()
        }
    }

    private fun bestTag(language: SpeechLanguage, tags: List<String>): String? {
        val wanted = language.tag(phoneLocales())
        return tags.firstOrNull { it.equals(wanted, ignoreCase = true) } ?: tags.firstOrNull(language::matches)
    }

    private fun intent(service: Service, request: SpeechRequest): Intent {
        val installed = packs?.get(service).orEmpty()
        val tag = bestTag(request.language, installed) ?: request.language.tag(phoneLocales())
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, service.offline)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The app promises to keep every word.
            intent.putExtra(RecognizerIntent.EXTRA_MASK_OFFENSIVE_WORDS, false)
            if (!request.plain) {
                // Full stops and question marks help the sorting.
                intent.putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_LATENCY)
            }
            if (request.audio != null) {
                intent
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, request.audio)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, SAMPLE_RATE)
                if (!request.plain) {
                    intent.putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
                }
            } else if (!request.plain) {
                // One long session with many results, where the recognizer can do it.
                intent
                    .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, SEGMENT_SILENCE)
                    .putExtra(
                        RecognizerIntent.EXTRA_SEGMENTED_SESSION,
                        RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                    )
            }
        }
        // Switching to a language whose pack is missing is reported as an error, so only offer it with both.
        val switchable = SpeechLanguage.entries.mapNotNull { bestTag(it, installed) }
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            !request.plain && switchable.size == SpeechLanguage.entries.size
        ) {
            intent
                .putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_BALANCED)
                .putStringArrayListExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES,
                    ArrayList(switchable),
                )
        }
        return intent
    }

    private class Listener(private val send: (SpeechEvent) -> Unit) : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = send(SpeechEvent.Ready)

        override fun onBeginningOfSpeech() = Unit

        // Google's recognizer reports about -2 to 10 dB.
        override fun onRmsChanged(rmsdB: Float) = send(SpeechEvent.Level(((rmsdB + 2) / 12).coerceIn(0f, 1f)))

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() = Unit

        override fun onPartialResults(partialResults: Bundle?) {
            partialResults.words()?.let { send(SpeechEvent.Guess(it)) }
        }

        override fun onResults(results: Bundle?) {
            results.words()?.let { send(SpeechEvent.Settled(it)) }
            send(SpeechEvent.Ended)
        }

        override fun onSegmentResults(segmentResults: Bundle) {
            segmentResults.words()?.let { send(SpeechEvent.Settled(it)) }
        }

        override fun onEndOfSegmentedSession() = send(SpeechEvent.Ended)

        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onError(error: Int) = send(SpeechEvent.Failed(problem(error)))

        private fun Bundle?.words() =
            this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }
    }

    internal companion object {
        const val TAG = "Speech"
        const val GOOGLE_APP = "com.google.android.googlequicksearchbox"
        const val GOOGLE_SPEECH = "com.google.android.tts"
        const val SEGMENT_SILENCE = 10_000
        const val SUPPORT_TIMEOUT = 1_500L

        fun problem(error: Int) = when (error) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechProblem.SILENCE
            SpeechRecognizer.ERROR_AUDIO -> SpeechProblem.MICROPHONE
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER,
            -> SpeechProblem.OFFLINE
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
            -> SpeechProblem.UNUSABLE
            else -> SpeechProblem.TROUBLE
        }
    }
}

/** Whether a language can be recognized without a connection. */
enum class OfflineLanguage { READY, DOWNLOADING, AVAILABLE, UNSUPPORTED }
