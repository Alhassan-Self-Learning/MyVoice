package com.myvoice.app.data

import android.util.Log
import com.myvoice.app.data.local.DumpDao
import com.myvoice.app.data.local.DumpEntity
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.organize.OrganizeRequest
import com.myvoice.app.domain.organize.Organizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

class DumpRepository(
    private val dao: DumpDao,
    private val organizer: Organizer,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /**
     * Saves the words first and sorts them second, so a failure while sorting never loses them.
     * Returns the id of the new dump.
     */
    suspend fun capture(transcript: String, source: CaptureSource, languageTag: String? = null): Long {
        val now = clock()
        val dump = DumpEntity(
            transcript = transcript.trim(),
            source = source,
            status = DumpStatus.CAPTURED,
            languageTag = languageTag,
            createdAt = now,
            updatedAt = now,
        )
        val id = dao.insertDump(dump)
        try {
            val organized = organizer.organize(OrganizeRequest(dump.transcript, now, languageTag))
            dao.saveOrganized(id, organized, organizer.id, clock())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Log the type only: messages could carry the user's words.
            Log.w("DumpRepository", "Sorting failed: ${e.javaClass.simpleName}")
            dao.updateStatus(id, DumpStatus.FAILED, clock())
        }
        return id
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

    suspend fun deleteDump(id: Long) = dao.deleteDump(id)

    private companion object {
        val LIKE_SPECIAL = Regex("""[\\%_]""")
    }
}
