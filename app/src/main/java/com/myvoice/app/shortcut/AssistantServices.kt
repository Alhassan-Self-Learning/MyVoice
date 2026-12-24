package com.myvoice.app.shortcut

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * Makes MyVoice selectable as the phone's digital assistant app, which is what the power button opens.
 *
 * Only used from Android 12. Before that, choosing an assistant also made its [RecognitionService]
 * the phone's speech recognizer, and [NoRecognitionService] would have broken dictation everywhere.
 * Older versions open [ListenActivity] through `ACTION_ASSIST` instead.
 */
class AssistantService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
        // Assistants are handed the text and a picture of the screen. MyVoice has no use for either.
        setDisabledShowContext(
            VoiceInteractionSession.SHOW_WITH_ASSIST or VoiceInteractionSession.SHOW_WITH_SCREENSHOT,
        )
    }

    override fun onLaunchVoiceAssistFromKeyguard() = showSession(Bundle(), 0)
}

class AssistantSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = AssistantSession(this)
}

/** Has no window of its own: it opens [ListenActivity], which every other shortcut opens too. */
private class AssistantSession(service: AssistantSessionService) : VoiceInteractionSession(service) {
    override fun onPrepareShow(args: Bundle?, showFlags: Int) = setUiEnabled(false)

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        startAssistantActivity(ListenActivity.intent(context, Intent.ACTION_ASSIST))
    }
}

/** Android requires an assistant to name a recognizer. MyVoice uses the phone's, so this one only declines. */
class NoRecognitionService : RecognitionService() {
    override fun onStartListening(intent: Intent?, callback: Callback) =
        callback.error(SpeechRecognizer.ERROR_CLIENT)

    override fun onStopListening(callback: Callback) = Unit

    override fun onCancel(callback: Callback) = Unit
}
