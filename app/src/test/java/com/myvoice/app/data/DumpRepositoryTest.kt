package com.myvoice.app.data

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.data.local.MyVoiceDatabase
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.organize.OnDeviceOrganizer
import com.myvoice.app.domain.organize.OrganizeRequest
import com.myvoice.app.domain.organize.OrganizedDump
import com.myvoice.app.domain.organize.Organizer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DumpRepositoryTest {
    private val database = Room
        .inMemoryDatabaseBuilder<MyVoiceDatabase>(ApplicationProvider.getApplicationContext<Context>())
        .setDriver(AndroidSQLiteDriver())
        .build()

    private fun repository(organizer: Organizer = OnDeviceOrganizer()) = DumpRepository(database.dumpDao(), organizer)

    @After
    fun close() = database.close()

    @Test
    fun `capture stores the words and the sorted items`() = runBlocking {
        val id = repository().capture("  I need to buy milk. The door is green ", CaptureSource.TYPED)

        val saved = repository().observeDump(id).first()!!
        assertEquals("I need to buy milk. The door is green", saved.dump.transcript)
        assertEquals(DumpStatus.ORGANIZED, saved.dump.status)
        assertEquals("on-device", saved.dump.organizedBy)
        assertEquals(listOf("Buy milk", "The door is green"), saved.items.sortedBy { it.position }.map { it.text })
    }

    @Test
    fun `words survive when sorting fails`() = runBlocking {
        val failing = object : Organizer {
            override val id = "failing"
            override suspend fun organize(request: OrganizeRequest): OrganizedDump = error("no network")
        }

        val id = repository(failing).capture("Precious thought", CaptureSource.VOICE)

        val saved = repository().observeDump(id).first()!!
        assertEquals("Precious thought", saved.dump.transcript)
        assertEquals(DumpStatus.FAILED, saved.dump.status)
        assertTrue(saved.items.isEmpty())
    }

    @Test
    fun `search filters by kind and treats wildcards as text`() = runBlocking {
        val repository = repository()
        repository.capture("I need to get 100% cotton. Cotton is soft", CaptureSource.TYPED)

        assertEquals(2, repository.observeItems(kind = null, query = "cotton").first().size)
        assertEquals(1, repository.observeItems(ItemKind.TASK, "cotton").first().size)
        assertEquals(1, repository.observeItems(kind = null, query = "%").first().size)
    }

    @Test
    fun `done tasks leave the open list and can come back`() = runBlocking {
        val repository = repository()
        repository.capture("I need to buy milk", CaptureSource.TYPED)
        val task = repository.observeOpenTasks().first().single()

        repository.setDone(task.id, true)
        assertTrue(repository.observeOpenTasks().first().isEmpty())

        repository.setDone(task.id, false)
        assertNotNull(repository.observeOpenTasks().first().single())
    }

    @Test
    fun `deleting a dump deletes its items`() = runBlocking {
        val repository = repository()
        val id = repository.capture("I need to buy milk", CaptureSource.TYPED)

        repository.deleteDump(id)

        assertNull(repository.observeDump(id).first())
        assertTrue(repository.observeItems(kind = null, query = "").first().isEmpty())
    }
}
