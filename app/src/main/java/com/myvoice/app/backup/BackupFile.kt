package com.myvoice.app.backup

import com.myvoice.app.data.local.DumpEntity
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.data.local.ItemTagEntity
import com.myvoice.app.data.local.SectionEntity
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.NoteColor
import com.myvoice.app.voice.Recordings
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The chosen file is not a backup, or was made by a newer version of the app. */
class NotABackupException : IOException()

/** The items point to [sections] by id. The ids mean nothing outside of this. */
data class BackupContent(val dumps: List<DumpWithItems>, val sections: List<SectionEntity>)

/**
 * One zip file with everything the app has caught: a text to read, the data to restore, and the recordings.
 * The Gemini key is never part of it.
 */
class BackupFile(private val recordings: Recordings) {

    fun write(content: BackupContent, readableText: String, out: OutputStream) = ZipOutputStream(out).use { zip ->
        zip.putNextEntry(ZipEntry(TEXT))
        zip.write(readableText.toByteArray())
        zip.putNextEntry(ZipEntry(DATA))
        zip.write(json.encodeToString(save(content)).toByteArray())
        content.dumps.mapNotNull { it.dump.audioFile }.filter(recordings::exists).forEach { name ->
            zip.putNextEntry(ZipEntry(RECORDINGS + name))
            recordings.file(name).inputStream().use { it.copyTo(zip) }
        }
    }

    /** Puts the recordings back in place and returns the rest, which still has to be stored. */
    fun read(input: InputStream): BackupContent {
        var data: SavedData? = null
        try {
            ZipInputStream(input).use { zip ->
                generateSequence(zip::getNextEntry).forEach { entry ->
                    val recording = entry.name.removePrefix(RECORDINGS)
                    when {
                        entry.name == DATA -> data = json.decodeFromString<SavedData>(zip.readBytes().decodeToString())
                        entry.name != recording && Recordings.isRecordingName(recording) -> restoreRecording(recording, zip)
                    }
                }
            }
        } catch (_: SerializationException) {
            throw NotABackupException()
        } catch (e: IOException) {
            // The end of the file is missing. The words come first in it, so they can still be saved.
            if (data == null) throw e
        }
        val saved = data?.takeIf { it.version <= VERSION } ?: throw NotABackupException()
        val sections = saved.sections.mapIndexed { index, name -> SectionEntity(index + 1L, name, index) }
        return BackupContent(
            dumps = saved.dumps
                .map { restore(it, sections) }
                .filter { it.dump.audioFile != null || it.dump.transcript.isNotEmpty() },
            sections = sections,
        )
    }

    private fun restoreRecording(name: String, sound: InputStream) {
        val file = recordings.file(name)
        if (file.exists()) return
        file.parentFile?.mkdirs()
        val part = File(file.path + ".part")
        try {
            part.outputStream().use { sound.copyTo(it) }
            part.renameTo(file)
        } finally {
            part.delete()
        }
    }

    private fun save(content: BackupContent): SavedData {
        val names = content.sections.associate { it.id to it.name }
        return SavedData(VERSION, content.dumps.map { save(it, names) }, content.sections.map { it.name })
    }

    private fun save(saved: DumpWithItems, sectionNames: Map<Long, String>) = with(saved.dump) {
        SavedDump(
            transcript, title, summary, source, status, organizedBy, languageTag, audioFile, durationMs, createdAt, updatedAt,
            items = saved.items.sortedBy { it.position }.map { item ->
                with(item) {
                    SavedItem(
                        kind, text, dueAt, pinned, completedAt, createdAt, updatedAt, saved.tagsOf(item), sectionNames[sectionId], color,
                    )
                }
            },
        )
    }

    private fun restore(saved: SavedDump, sections: List<SectionEntity>): DumpWithItems {
        // The ids only tie tags to items here. The database gives out its own.
        val items = saved.items.mapIndexed { index, item ->
            with(item) {
                val sectionId = sections.find { it.name == section }?.id
                ItemEntity(
                    index + 1L, 0, kind, text, index, dueAt, pinned, completedAt, createdAt, updatedAt, sectionId, color,
                )
            }
        }
        return DumpWithItems(
            dump = with(saved) {
                val audio = audioFile?.takeIf { Recordings.isRecordingName(it) && recordings.exists(it) }
                DumpEntity(
                    0, transcript, title, summary, source, status, organizedBy, languageTag, audio, durationMs, createdAt, updatedAt,
                )
            },
            items = items,
            tags = saved.items.flatMapIndexed { index, item -> item.tags.distinct().map { ItemTagEntity(index + 1L, it) } },
        )
    }

    private companion object {
        /** Raise this only when an older app could not read the file correctly. */
        const val VERSION = 1
        const val TEXT = "MyVoice.md"
        const val DATA = "myvoice.json"
        const val RECORDINGS = "recordings/"
        val json = Json {
            ignoreUnknownKeys = true
            // A colour from a newer version becomes none.
            coerceInputValues = true
        }
    }
}

@Serializable
private data class SavedData(val version: Int, val dumps: List<SavedDump>, val sections: List<String> = emptyList())

@Serializable
private data class SavedDump(
    val transcript: String,
    val title: String? = null,
    val summary: String? = null,
    val source: CaptureSource,
    val status: DumpStatus,
    val organizedBy: String? = null,
    val languageTag: String? = null,
    val audioFile: String? = null,
    val durationMs: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val items: List<SavedItem> = emptyList(),
)

@Serializable
private data class SavedItem(
    val kind: ItemKind,
    val text: String,
    val dueAt: Long? = null,
    val pinned: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val tags: List<String> = emptyList(),
    val section: String? = null,
    val color: NoteColor? = null,
)
