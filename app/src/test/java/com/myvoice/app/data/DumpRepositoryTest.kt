package com.myvoice.app.data

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.data.local.DumpEntity
import com.myvoice.app.data.local.MyVoiceDatabase
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.NoteColor
import com.myvoice.app.domain.organize.OnDeviceOrganizer
import com.myvoice.app.domain.organize.OrganizeRequest
import com.myvoice.app.domain.organize.OrganizedDump
import com.myvoice.app.domain.organize.OrganizedItem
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

    private suspend fun DumpRepository.awaitSorting() = sorting.first { it.isEmpty() }

    private suspend fun DumpRepository.captureSorted(words: String, source: CaptureSource = CaptureSource.TYPED) =
        capture(words, source).also { awaitSorting() }

    private suspend fun DumpRepository.items(dumpId: Long) =
        observeDump(dumpId).first()!!.items.sortedBy { it.position }

    /** Answers with whatever [items] holds at the time. */
    private class FakeOrganizer(vararg items: OrganizedItem) : Organizer {
        var items = items.toList()
        val requests = mutableListOf<OrganizeRequest>()
        override val id = "fake"
        override suspend fun organize(request: OrganizeRequest): OrganizedDump {
            requests += request
            return OrganizedDump("title", items = items)
        }
    }

    private fun task(text: String, dueAt: Long? = null, tags: List<String> = emptyList()) =
        OrganizedItem(ItemKind.TASK, text, dueAt, tags)

    @Test
    fun `capture stores the words and the sorted items`() = runBlocking {
        val id = repository().captureSorted("  I need to buy milk. The door is green ")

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

        val id = repository(failing).captureSorted("Precious thought", CaptureSource.VOICE)

        val saved = repository().observeDump(id).first()!!
        assertEquals("Precious thought", saved.dump.transcript)
        assertEquals(DumpStatus.FAILED, saved.dump.status)
        assertTrue(saved.items.isEmpty())
    }

    @Test
    fun `search filters by kind and treats wildcards as text`() = runBlocking {
        val repository = repository()
        repository.captureSorted("I need to get 100% cotton. Cotton is soft")

        assertEquals(2, repository.observeItems(kind = null, query = "cotton").first().size)
        assertEquals(1, repository.observeItems(ItemKind.TASK, "cotton").first().size)
        assertEquals(1, repository.observeItems(kind = null, query = "%").first().size)
    }

    @Test
    fun `done tasks leave the open list and can come back`() = runBlocking {
        val repository = repository()
        repository.captureSorted("I need to buy milk")
        val task = repository.observeOpenTasks().first().single()

        repository.setDone(task.id, true)
        assertTrue(repository.observeOpenTasks().first().isEmpty())

        repository.setDone(task.id, false)
        assertNotNull(repository.observeOpenTasks().first().single())
    }

    @Test
    fun `deleting a dump deletes its items`() = runBlocking {
        val repository = repository()
        val id = repository.captureSorted("I need to buy milk")

        repository.deleteDump(id)

        assertNull(repository.observeDump(id).first())
        assertTrue(repository.observeItems(kind = null, query = "").first().isEmpty())
    }

    @Test
    fun `sorting again replaces items but keeps the ones the owner touched`() = runBlocking {
        val organizer = FakeOrganizer(task("Buy milk"), task("Call Sara"), task("Pay rent"))
        val repository = repository(organizer)
        val id = repository.captureSorted("words")
        val (milk, sara) = repository.items(id)
        repository.setDone(milk.id, true)
        repository.setText(sara.id, " Call Sarah ")
        repository.setDue(sara.id, 5)

        organizer.items = listOf(task("buy milk"), task("Pay the rent"))
        repository.organizeAgain(id, organizer::organize)

        assertEquals(listOf("Buy milk", "Call Sarah", "Pay the rent"), repository.items(id).map { it.text })
        assertNotNull(repository.items(id)[0].completedAt)
        assertEquals(5L, repository.items(id)[1].dueAt)
        assertEquals(listOf("Buy milk", "Call Sarah"), organizer.requests.last().kept)
    }

    @Test
    fun `opening a note without changing it does not count as an edit`() = runBlocking {
        val organizer = FakeOrganizer(task("Buy milk"))
        val repository = repository(organizer)
        val id = repository.captureSorted("words")
        val milk = repository.items(id).single()

        repository.setText(milk.id, "Buy milk")
        repository.setText(milk.id, "  ")

        assertEquals(milk, repository.items(id).single())
    }

    @Test
    fun `a color is kept when the dump is sorted again`() = runBlocking {
        val organizer = FakeOrganizer(task("Buy milk"), task("Call Sara"))
        val repository = repository(organizer)
        val id = repository.captureSorted("words")
        repository.setColor(repository.items(id).first().id, NoteColor.GREEN)

        repository.organizeAgain(id, organizer::organize)

        assertEquals(listOf(NoteColor.GREEN, null), repository.items(id).map { it.color })
    }

    @Test
    fun `the words of a dump without items can become its one note`() = runBlocking {
        val repository = repository(FakeOrganizer(task("Buy milk")))
        val id = repository.captureSorted("the words")
        repository.deleteItem(repository.items(id).single().id)

        repeat(2) { repository.keepAsNote(id) }

        val note = repository.items(id).single()
        assertEquals("the words", note.text)
        assertEquals(ItemKind.NOTE, note.kind)
    }

    @Test
    fun `a failed second sorting changes nothing`() = runBlocking {
        val repository = repository(FakeOrganizer(task("Buy milk")))
        val id = repository.captureSorted("words")

        val failure = runCatching { repository.organizeAgain(id) { error("no network") } }

        assertTrue(failure.isFailure)
        assertEquals("Buy milk", repository.items(id).single().text)
        assertEquals(DumpStatus.ORGANIZED, repository.observeDump(id).first()!!.dump.status)
    }

    @Test
    fun `a dump without words waits until it has some`() = runBlocking {
        val organizer = FakeOrganizer(task("Buy milk"))
        val repository = repository(organizer)
        val id = repository.captureSorted("  ", CaptureSource.VOICE)

        assertEquals(DumpStatus.CAPTURED, repository.observeDump(id).first()!!.dump.status)
        assertTrue(organizer.requests.isEmpty())
    }

    @Test
    fun `dumps left unsorted by a crash are sorted at the next start`() = runBlocking {
        fun dump(words: String, status: DumpStatus) = DumpEntity(
            transcript = words,
            source = CaptureSource.VOICE,
            status = status,
            createdAt = 1,
            updatedAt = 1,
        )
        val left = database.dumpDao().insertDump(dump("I need to buy milk", DumpStatus.CAPTURED))
        val blank = database.dumpDao().insertDump(dump("", DumpStatus.CAPTURED))
        val repository = repository()

        repository.organizeLeftovers()

        val sorted = repository.observeDump(left).first { it!!.dump.status == DumpStatus.ORGANIZED }!!
        assertEquals("Buy milk", sorted.items.single().text)
        assertEquals(DumpStatus.CAPTURED, repository.observeDump(blank).first()!!.dump.status)
    }

    @Test
    fun `tags are kept with their item and can be searched`() = runBlocking {
        val repository = repository(FakeOrganizer(task("Buy milk", tags = listOf("home", "food")), task("Pay rent")))
        val id = repository.captureSorted("words")

        val saved = repository.observeDump(id).first()!!
        val (milk, rent) = repository.items(id)
        assertEquals(listOf("food", "home"), saved.tagsOf(milk).sorted())
        assertTrue(saved.tagsOf(rent).isEmpty())
        assertEquals("Buy milk", repository.observeItems(kind = null, query = "foo").first().single().text)
    }

    @Test
    fun `only tasks keep a due time and items can be deleted`() = runBlocking {
        val repository = repository(FakeOrganizer(task("Buy milk", dueAt = 5)))
        val id = repository.captureSorted("words")
        val item = repository.items(id).single()

        repository.setKind(item.id, ItemKind.NOTE, dueAt = 5)
        assertNull(repository.items(id).single().dueAt)

        repository.deleteItem(item.id)
        assertTrue(repository.items(id).isEmpty())
    }

    @Test
    fun `sorting puts items in the owner's sections, and only in those`() = runBlocking {
        val organizer = FakeOrganizer(task("Exam").copy(section = "university"), task("Milk").copy(section = "Gone"))
        val repository = repository(organizer)
        val university = repository.addSection(" University ")

        val id = repository.captureSorted("words")

        assertEquals(listOf("University"), organizer.requests.single().sections)
        assertEquals(listOf(university, null), repository.items(id).map { it.sectionId })
        assertEquals("Exam", repository.observeSectionItems(university).first().single().text)
        assertEquals("Exam", repository.observeItems(kind = null, query = "univ").first().single().text)
    }

    @Test
    fun `what the owner put in a section stays there when a dump is sorted again`() = runBlocking {
        val organizer = FakeOrganizer(task("Exam"), task("Milk"))
        val repository = repository(organizer)
        val id = repository.captureSorted("words")
        val university = repository.addSection("University")
        repository.setSection(repository.items(id).first().id, university)

        repository.organizeAgain(id, organizer::organize)

        assertEquals(listOf("Exam" to university, "Milk" to null), repository.items(id).map { it.text to it.sectionId })
    }

    @Test
    fun `sections have one name each and can be renamed, moved and deleted without losing anything`() = runBlocking {
        val repository = repository(FakeOrganizer(task("Exam")))
        val work = repository.addSection("Work")
        val home = repository.addSection("Home")
        assertEquals(work, repository.addSection("work"))

        repository.renameSection(home, "Work")
        assertEquals(listOf("Work", "Home"), repository.allSections().map { it.name })
        repository.renameSection(home, "البيت")
        repository.moveSectionToFront(home)
        assertEquals(listOf("البيت", "Work"), repository.allSections().map { it.name })

        val id = repository.captureSorted("words")
        repository.setSection(repository.items(id).single().id, home)
        repository.deleteSection(home)
        assertEquals("Exam", repository.items(id).single().text)
        assertNull(repository.items(id).single().sectionId)
    }
}
