package com.myvoice.app.shortcut

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.service.voice.VoiceInteractionService
import android.speech.RecognitionService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A mistake here makes MyVoice vanish from the phone's list of assistants without any error. */
@RunWith(AndroidJUnit4::class)
class AssistantServiceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun services(action: String): List<ServiceInfo> = context.packageManager
        .queryIntentServices(Intent(action).setPackage(context.packageName), PackageManager.GET_META_DATA)
        .map { it.serviceInfo }

    private fun assistActivities() = context.packageManager
        .queryIntentActivities(Intent(Intent.ACTION_ASSIST).setPackage(context.packageName), 0)
        .map { it.activityInfo.name }

    @Test
    fun `Android accepts the assistant service`() {
        val service = services(VoiceInteractionService.SERVICE_INTERFACE).single()

        // Android's own, hidden check of the service and its description.
        val type = Class.forName("android.service.voice.VoiceInteractionServiceInfo")
        val info = type.getConstructor(PackageManager::class.java, ServiceInfo::class.java)
            .newInstance(context.packageManager, service)
        fun read(getter: String) = type.getMethod(getter).invoke(info)

        assertNull(read("getParseError"))
        assertEquals(true, read("getSupportsAssist"))
        assertEquals(true, read("getSupportsLaunchFromKeyguard"))
        assertEquals(AssistantSessionService::class.java.name, read("getSessionService"))
        assertEquals(NoRecognitionService::class.java.name, read("getRecognitionService"))
    }

    @Test
    fun `other apps are never offered the empty recognizer`() {
        assertTrue(services(RecognitionService.SERVICE_INTERFACE).isEmpty())
    }

    @Test
    @Config(sdk = [30])
    fun `Android 11 opens the listening screen directly`() {
        assertTrue(services(VoiceInteractionService.SERVICE_INTERFACE).isEmpty())
        assertEquals(listOf(ListenActivity::class.java.name), assistActivities())
    }
}
