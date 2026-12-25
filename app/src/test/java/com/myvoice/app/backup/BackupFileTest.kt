package com.myvoice.app.backup

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.MyVoiceDatabase
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.NoteColor
import com.myvoice.app.domain.organize.OrganizeRequest
import com.myvoice.app.domain.organize.OrganizedDump
import com.myvoice.app.domain.organize.OrganizedItem
import com.myvoice.app.domain.organize.Organizer
import com.myvoice.app.voice.Recordings
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupFileTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** One phone with its own database and recordings. */
    private inner class Phone(name: String) {
        val files: File = folder.newFolder(name)
        val recordings = Recordings(File(files, "recordings"))
        val database = Room
            .inMemoryDatabaseBuilder<MyVoiceDatabase>(ApplicationProvider.getApplicationContext<Context>())
            .setDriver(AndroidSQLiteDriver())
            .build()
        val repository = DumpRepository(
            database.dumpDao(),
            object : Organizer {
                override val id = "fake"
                override suspend fun organize(request: OrganizeRequest) = OrganizedDump(
                    title = "title",
                    summary = "summary",
                    items = listOf(
                        OrganizedItem(ItemKind.TASK, "حليب", dueAt = 5_000, tags = listOf("home", "صحة")),
                        OrganizedItem(ItemKind.IDEA, "a boat"),
                    ),
                )
            },
            deleteRecording = recordings::delete,
        )
        val backup = BackupFile(recordings)

        suspend fun save() = ByteArrayOutputStream().also {
            val content = BackupContent(repository.allDumps(), repository.allSections())
            backup.write(content, "text", it)
        }.toByteArray()

        suspend fun restore(file: ByteArray) =
            backup.read(ByteArrayInputStream(file)).let { repository.restore(it.dumps, it.sections) }
    }

    private suspend fun filledPhone() = Phone("old").apply {
        val dump = repository.capture("حليب and a boat", CaptureSource.TYPED)
        repository.sorting.first { it.isEmpty() }
        val task = repository.observeDump(dump).first()!!.items.first { it.kind == ItemKind.TASK }
        repository.setDone(task.id, true)
        repository.setPinned(task.id, true)
        repository.setColor(task.id, NoteColor.TEAL)
        repository.addSection("Empty")
        repository.setSection(task.id, repository.addSection("Home"))
        recordings.newFile(77).writeBytes(SOUND)
        repository.saveVoice(null, "", CaptureSource.VOICE, "ar", "voice-77.wav", 1_000, startedAt = 77)
    }

    /** Everything about the dumps except the database ids. */
    private suspend fun Phone.content() = repository.allDumps().map { saved: DumpWithItems ->
        listOf(saved.dump.copy(id = 0)) +
            saved.items.sortedBy { it.position }.map { item ->
                val section = repository.allSections().find { it.id == item.sectionId }?.name
                Triple(item.copy(id = 0, dumpId = 0, sectionId = null), saved.tagsOf(item).sorted(), section)
            }
    }

    @Test
    fun `a new phone gets back everything, and only once`() = runBlocking {
        val old = filledPhone()
        // One of the sections is here already, under another id.
        val new = Phone("new").apply { repository.addSection("Home") }

        assertEquals(2, new.restore(old.save()))
        assertEquals(old.content(), new.content())
        assertEquals(listOf("Home", "Empty"), new.repository.allSections().map { it.name })
        assertArrayEquals(SOUND, new.recordings.file("voice-77.wav").readBytes())

        assertEquals(0, new.restore(old.save()))
        assertEquals(old.content(), new.content())
    }

    @Test
    fun `a file that was cut off still gives back the words`() = runBlocking {
        val old = filledPhone()
        // The recording is the last thing in the file.
        val file = old.save()

        val new = Phone("new")
        assertEquals(1, new.restore(file.copyOf(file.size - SOUND.size / 2)))
        assertEquals("حليب and a boat", new.repository.allDumps().single().dump.transcript)
        assertEquals(emptyList<String>(), new.recordings.file("").list().orEmpty().toList())
    }

    @Test
    fun `other files are refused`() {
        val phone = Phone("phone")
        assertThrows(NotABackupException::class.java) { phone.backup.read(ByteArrayInputStream("hello".toByteArray())) }
        assertThrows(NotABackupException::class.java) {
            phone.backup.read(ByteArrayInputStream(zip("myvoice.json" to "{\"version\":2,\"dumps\":[]}")))
        }
        assertThrows(NotABackupException::class.java) {
            phone.backup.read(ByteArrayInputStream(zip("myvoice.json" to "not json")))
        }
    }

    @Test
    fun `a file name can't lead out of the recordings folder`() {
        val phone = Phone("phone")
        phone.backup.read(
            ByteArrayInputStream(
                zip("recordings/../evil.wav" to "x", "recordings/voice-1.wav/../../evil.wav" to "x", "myvoice.json" to "{\"version\":1,\"dumps\":[]}"),
            ),
        )
        assertFalse(phone.files.walk().any { it.name.startsWith("evil") })
    }

    @Test
    fun `recordings that became text can be deleted without touching the words`() = runBlocking {
        val phone = Phone("phone")
        phone.recordings.newFile(1).writeBytes(SOUND)
        phone.recordings.newFile(2).writeBytes(SOUND)
        val done = phone.recordings.markTranscribed("voice-1.wav")
        phone.repository.saveVoice(null, "words", CaptureSource.VOICE, "en", done, 1_000, startedAt = 1)
        phone.repository.saveVoice(null, "", CaptureSource.VOICE, "en", "voice-2.wav", 1_000, startedAt = 2)
        assertEquals(SOUND.size.toLong(), phone.recordings.sizeOfTranscribed())

        phone.repository.deleteTranscribedRecordings()

        assertEquals(0, phone.recordings.sizeOfTranscribed())
        assertTrue(phone.recordings.exists("voice-2.wav"))
        assertEquals(listOf(null, "voice-2.wav"), phone.repository.allDumps().map { it.dump.audioFile })
        assertEquals("words", phone.repository.allDumps().first().dump.transcript)
    }

    private fun zip(vararg entries: Pair<String, String>) = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
            }
        }
    }.toByteArray()

    private companion object {
        /** Not compressible, so that cutting the file cuts the sound. */
        val SOUND = kotlin.random.Random(1).nextBytes(20_000)
    }
}
