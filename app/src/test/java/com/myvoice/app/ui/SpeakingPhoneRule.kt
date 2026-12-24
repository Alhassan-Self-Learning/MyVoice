package com.myvoice.app.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import androidx.test.core.app.ApplicationProvider
import org.junit.rules.ExternalResource
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities
import org.robolectric.shadows.ShadowSpeechRecognizer

/** A phone with a connection, the microphone allowed, and Google's speech recognition, driven by the test. */
class SpeakingPhoneRule : ExternalResource() {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    val recognizer: ShadowSpeechRecognizer get() = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())

    val isListening get() = ShadowSpeechRecognizer.getLatestSpeechRecognizer() != null && !recognizer.isDestroyed

    override fun before() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)

        val service = ComponentName("com.google.android.googlequicksearchbox", "GoogleRecognitionService")
        val packages = shadowOf(app.packageManager)
        packages.addServiceIfNotPresent(service).exported = true
        packages.addIntentFilterForService(service, IntentFilter(RecognitionService.SERVICE_INTERFACE))

        val connectivity = app.getSystemService(ConnectivityManager::class.java)
        val online = ShadowNetworkCapabilities.newInstance()
        shadowOf(online).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(online).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        shadowOf(connectivity).setNetworkCapabilities(connectivity.activeNetwork, online)
    }

    fun words(text: String) =
        Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text)) }
}
