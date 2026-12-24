package com.myvoice.app.ai

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.organize.OnDeviceOrganizer
import com.myvoice.app.domain.organize.OrganizeRequest
import com.myvoice.app.domain.organize.OrganizedDump
import com.myvoice.app.domain.organize.OrganizedItem
import com.myvoice.app.domain.organize.Organizer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AiFirstOrganizerTest {
    private class FakeAi(var problem: AiProblem? = null) : Organizer {
        var calls = 0
        override val id = "fake-ai"
        override suspend fun organize(request: OrganizeRequest): OrganizedDump {
            calls++
            problem?.let { throw AiException(it) }
            return OrganizedDump("By AI", items = listOf(OrganizedItem(ItemKind.NOTE, "By AI")))
        }
    }

    private val settings = fakeAiSettings()
    private val ai = FakeAi()
    private val organizer = AiFirstOrganizer(settings, ai, OnDeviceOrganizer())
    private val request = OrganizeRequest("I need to buy milk", capturedAt = 0)

    @Test
    fun `nothing is sent without a key`() = runBlocking {
        assertEquals("on-device", organizer.organize(request).organizedBy)
        assertEquals(0, ai.calls)
    }

    @Test
    fun `nothing is sent when the owner switched the AI off`() = runBlocking {
        settings.saveKey("key")
        settings.setEnabled(false)

        assertEquals("on-device", organizer.organize(request).organizedBy)
        assertEquals(0, ai.calls)
    }

    @Test
    fun `the AI sorts when it is on`() = runBlocking {
        settings.saveKey("key")

        assertEquals("fake-ai", organizer.organize(request).organizedBy)
    }

    @Test
    fun `the phone sorts when the AI fails, and the reason clears once it works`() = runBlocking {
        settings.saveKey("key")
        ai.problem = AiProblem.OFFLINE

        val organized = organizer.organize(request)
        assertEquals("on-device", organized.organizedBy)
        assertEquals("Buy milk", organized.items.single().text)
        assertEquals(AiProblem.OFFLINE, settings.state.value.problem)

        ai.problem = null
        organizer.organize(request)
        assertNull(settings.state.value.problem)
    }

    @Test
    fun `asking for the AI by name does not fall back`() {
        settings.saveKey("key")
        ai.problem = AiProblem.LIMIT_REACHED

        val e = assertThrows(AiException::class.java) { runBlocking { organizer.organizeWithAi(request) } }
        assertEquals(AiProblem.LIMIT_REACHED, e.problem)
    }
}
