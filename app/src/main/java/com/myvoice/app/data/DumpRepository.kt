package com.myvoice.app.data

import android.util.Log
import com.myvoice.app.data.local.DumpDao
import com.myvoice.app.data.local.DumpEntity
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.data.local.SectionEntity
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.NoteColor
import com.myvoice.app.domain.organize.OrganizeRequest
import com.myvoice.app.domain.organize.OrganizedDump
import com.myvoice.app.domain.organize.Organizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DumpRepository(
    private val dao: DumpDao,
    private val organizer: Organizer,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Sorting runs here, so it goes on when the screen that asked for it is closed. */
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    /** Deletes a voice recording by file name. */
    private val deleteRecording: (String) -> Unit = {},
) {
    private val sortingJobs = HashMap<Long, Deferred<Unit>>()
    private val _sorting = MutableStateFlow<Set<Long>>(emptySet())

    /** The ids of the dumps being sorted right now. */
    val sorting = _sorting.asStateFlow()

    /** Saves the words and returns the id of the new dump. Sorting goes on in the background. */
    suspend fun capture(transcript: String, source: CaptureSource, languageTag: String? = null): Long {
        val now = clock()
        val id = dao.insertDump(
            DumpEntity(
                transcript = transcript.trim(),
                source = source,
                status = DumpStatus.CAPTURED,
                languageTag = languageTag,
                createdAt = now,
                updatedAt = now,
            ),
        )
        requestOrganize(id)
        return id
    }

    /**
     * Sorts a saved dump in the background. Calling it again, after words were added, starts over.
     * Items the owner has touched are kept. A dump without words is left alone.
     */
    fun requestOrganize(dumpId: Long) {
        startSorting(dumpId) {
            try {
                organize(dumpId, organizer::organize)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Log the type only: messages could carry the owner's words.
                Log.w("DumpRepository", "Sorting failed: ${e.javaClass.simpleName}")
                dao.updateStatus(dumpId, DumpStatus.FAILED, clock())
            }
        }
    }

    /**
     * Sorts a dump again with [sort] and waits for it. When [sort] throws, the earlier result
     * stays and the exception is passed on.
     */
    suspend fun organizeAgain(dumpId: Long, sort: suspend (OrganizeRequest) -> OrganizedDump) =
        startSorting(dumpId) { organize(dumpId, sort) }.await()

    /** Sorts what was saved but not sorted when the app last stopped. Call once, before anything is captured. */
    fun organizeLeftovers() {
        val before = clock()
        scope.launch { dao.findUnsorted(before).forEach(::requestOrganize) }
    }

    private suspend fun organize(dumpId: Long, sort: suspend (OrganizeRequest) -> OrganizedDump) {
        val dump = dao.findDump(dumpId) ?: return
        if (dump.transcript.isBlank()) return
        val organized = sort(
            OrganizeRequest(
                transcript = dump.transcript,
                capturedAt = dump.createdAt,
                languageTag = dump.languageTag,
                kept = dao.touchedItems(dumpId).map { it.text },
                sections = dao.allSections().map { it.name },
            ),
        )
        dao.saveOrganized(dumpId, organized, organized.organizedBy ?: organizer.id, clock())
    }

    /** Runs one sorting per dump at a time. A newer one replaces the older one. */
    private fun startSorting(dumpId: Long, block: suspend () -> Unit): Deferred<Unit> = synchronized(sortingJobs) {
        sortingJobs[dumpId]?.cancel()
        val job = scope.async(start = CoroutineStart.LAZY) { block() }
        sortingJobs[dumpId] = job
        _sorting.update { it + dumpId }
        job.invokeOnCompletion {
            synchronized(sortingJobs) {
                if (sortingJobs[dumpId] === job) {
                    sortingJobs.remove(dumpId)
                    _sorting.update { it - dumpId }
                }
            }
        }
        job.start()
        job
    }

    fun observeDump(id: Long): Flow<DumpWithItems?> = dao.observeDump(id)

    fun observeRecentDumps(limit: Int = 20): Flow<List<DumpWithItems>> = dao.observeRecentDumps(limit)

    fun observeOpenTasks(): Flow<List<ItemEntity>> = dao.observeOpenTasks()

    fun observeItems(kind: ItemKind?, query: String): Flow<List<ItemEntity>> =
        dao.observeItems(kind, query.trim().replace(LIKE_SPECIAL) { "\\${it.value}" })

    suspend fun setDone(itemId: Long, done: Boolean) {
        val now = clock()
        dao.setCompleted(itemId, if (done) now else null, now)
    }

    /** An item can't be without words, so a blank [text] leaves the last ones. */
    suspend fun setText(itemId: Long, text: String) {
        if (text.isNotBlank()) dao.setText(itemId, text.trim(), clock())
    }

    /** Only tasks have a due time, so it is dropped for the other kinds. */
    suspend fun setKind(itemId: Long, kind: ItemKind, dueAt: Long?) =
        dao.setKind(itemId, kind, dueAt.takeIf { kind == ItemKind.TASK }, clock())

    suspend fun setColor(itemId: Long, color: NoteColor?) = dao.setColor(itemId, color, clock())

    /** Makes one note of the words of a dump that could not be sorted, so that they can be changed. */
    suspend fun keepAsNote(dumpId: Long) = dao.keepAsNote(dumpId, clock())

    /** Puts an item in a section, or takes it out of its section when [sectionId] is null. */
    suspend fun setSection(itemId: Long, sectionId: Long?) = dao.setSection(itemId, sectionId, clock())

    fun observeSections(): Flow<List<SectionEntity>> = dao.observeSections()

    fun observeSectionItems(sectionId: Long): Flow<List<ItemEntity>> = dao.observeSectionItems(sectionId)

    /** Returns the id of the new section, or of the one that has this name already. */
    suspend fun addSection(name: String): Long = dao.addSection(name.trim())

    suspend fun renameSection(id: Long, name: String) = dao.renameSection(id, name.trim())

    suspend fun moveSectionToFront(id: Long) = dao.moveSectionToFront(id)

    /** Deletes only the section. Everything in it stays. */
    suspend fun deleteSection(id: Long) = dao.deleteSection(id)

    suspend fun allSections(): List<SectionEntity> = dao.allSections()

    suspend fun setDue(itemId: Long, dueAt: Long?) = dao.setDue(itemId, dueAt, clock())

    suspend fun setPinned(itemId: Long, pinned: Boolean) = dao.setPinned(itemId, pinned, clock())

    fun observeCaughtSince(start: Long): Flow<List<ItemEntity>> = dao.observeCaughtSince(start)

    fun observeDoneSince(start: Long): Flow<Int> = dao.observeDoneSince(start)

    suspend fun allDumps(): List<DumpWithItems> = dao.allDumps()

    /** Adds the dumps that are not here yet and returns how many there were. */
    suspend fun restore(dumps: List<DumpWithItems>, sections: List<SectionEntity>): Int = dao.restore(dumps, sections)

    /** Deletes the recordings whose words are already in their dump. */
    suspend fun deleteTranscribedRecordings() = dao.transcribedRecordings().forEach {
        dao.forgetRecording(it.id, it.audioFile)
        deleteRecording(it.audioFile)
    }

    suspend fun deleteItem(itemId: Long) = dao.deleteItem(itemId)

    suspend fun deleteDump(id: Long) {
        val audioFile = dao.findDump(id)?.audioFile
        dao.deleteDump(id)
        audioFile?.let(deleteRecording)
    }

    /**
     * Saves a voice dump while it is being spoken. The first call passes no [id] and creates the dump;
     * later calls replace its words. Nothing is sorted until [requestOrganize].
     */
    suspend fun saveVoice(
        id: Long?,
        words: String,
        source: CaptureSource,
        languageTag: String?,
        audioFile: String?,
        durationMs: Long,
        startedAt: Long,
    ): Long {
        val now = clock()
        if (id != null) {
            dao.updateVoice(id, words, languageTag, audioFile, durationMs, now)
            return id
        }
        return dao.insertDump(
            DumpEntity(
                transcript = words,
                source = source,
                status = DumpStatus.CAPTURED,
                languageTag = languageTag,
                audioFile = audioFile,
                durationMs = durationMs,
                createdAt = startedAt,
                updatedAt = now,
            ),
        )
    }

    /** Adds the words of a dump's recording after the words it already has, and sorts it again. */
    suspend fun addTranscribedWords(id: Long, words: String, audioFile: String) {
        dao.addTranscribedWords(id, words, audioFile, clock())
        requestOrganize(id)
    }

    private companion object {
        val LIKE_SPECIAL = Regex("""[\\%_]""")
    }
}
