package com.myvoice.app.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.NoteColor
import com.myvoice.app.domain.organize.OrganizedDump
import kotlinx.coroutines.flow.Flow

@Dao
interface DumpDao {
    @Insert
    suspend fun insertDump(dump: DumpEntity): Long

    @Insert
    suspend fun insertItem(item: ItemEntity): Long

    @Insert
    suspend fun insertTags(tags: List<ItemTagEntity>)

    @Query(
        """
        UPDATE dumps SET title = :title, summary = :summary, status = :status,
            organizedBy = :organizedBy, updatedAt = :now
        WHERE id = :id
        """,
    )
    suspend fun updateOrganized(
        id: Long,
        title: String,
        summary: String?,
        status: DumpStatus,
        organizedBy: String,
        now: Long,
    )

    @Query("UPDATE dumps SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun updateStatus(id: Long, status: DumpStatus, now: Long)

    /** The items the owner has edited, finished or pinned, which sorting again must not touch. */
    @Query("SELECT * FROM items WHERE dumpId = :dumpId AND updatedAt > createdAt ORDER BY position")
    suspend fun touchedItems(dumpId: Long): List<ItemEntity>

    @Query("DELETE FROM items WHERE dumpId = :dumpId AND updatedAt <= createdAt")
    suspend fun deleteUntouchedItems(dumpId: Long)

    /**
     * Stores a sorting result in one step, so a dump never shows half of its items. The result
     * replaces an earlier one, except for the items the owner has touched.
     */
    @Transaction
    suspend fun saveOrganized(dumpId: Long, organized: OrganizedDump, organizedBy: String, now: Long) {
        deleteUntouchedItems(dumpId)
        val kept = touchedItems(dumpId)
        val keptTexts = kept.mapTo(HashSet()) { it.text.lowercase() }
        val firstPosition = kept.maxOfOrNull { it.position + 1 } ?: 0
        organized.items.filterNot { it.text.lowercase() in keptTexts }.forEachIndexed { index, item ->
            val itemId = insertItem(
                ItemEntity(
                    dumpId = dumpId,
                    kind = item.kind,
                    text = item.text,
                    position = firstPosition + index,
                    dueAt = item.dueAt,
                    createdAt = now,
                    updatedAt = now,
                    // Looked up now, because the owner may have deleted it while the sorting went on.
                    sectionId = item.section?.let { findSection(it) }?.id,
                ),
            )
            insertTags(item.tags.distinct().map { ItemTagEntity(itemId, it) })
        }
        updateOrganized(dumpId, organized.title, organized.summary, DumpStatus.ORGANIZED, organizedBy, now)
    }

    /** Makes one note of all the words of a dump that has no items. It counts as touched. */
    @Transaction
    suspend fun keepAsNote(dumpId: Long, now: Long) {
        val dump = findDump(dumpId) ?: return
        if (dump.transcript.isBlank() || countItems(dumpId) > 0) return
        insertItem(
            ItemEntity(
                dumpId = dumpId, kind = ItemKind.NOTE, text = dump.transcript, position = 0, createdAt = now, updatedAt = now + 1,
            ),
        )
        updateStatus(dumpId, DumpStatus.ORGANIZED, now)
    }

    @Query("SELECT COUNT(*) FROM items WHERE dumpId = :dumpId")
    suspend fun countItems(dumpId: Long): Int

    @Transaction
    @Query("SELECT * FROM dumps WHERE id = :id")
    fun observeDump(id: Long): Flow<DumpWithItems?>

    @Transaction
    @Query("SELECT * FROM dumps ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeRecentDumps(limit: Int): Flow<List<DumpWithItems>>

    @Query(
        """
        SELECT * FROM items WHERE kind = 'TASK' AND completedAt IS NULL
        ORDER BY pinned DESC, dueAt IS NULL, dueAt, createdAt DESC, position
        """,
    )
    fun observeOpenTasks(): Flow<List<ItemEntity>>

    @Query(
        """
        SELECT * FROM items WHERE sectionId = :sectionId
        ORDER BY completedAt IS NOT NULL, pinned DESC, createdAt DESC, dumpId DESC, position
        """,
    )
    fun observeSectionItems(sectionId: Long): Flow<List<ItemEntity>>

    @Query("SELECT * FROM sections ORDER BY position, id")
    fun observeSections(): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections ORDER BY position, id")
    suspend fun allSections(): List<SectionEntity>

    @Query("SELECT * FROM sections WHERE name = :name")
    suspend fun findSection(name: String): SectionEntity?

    @Insert
    suspend fun insertSection(section: SectionEntity): Long

    /** Adds a section after the others, unless there is one with this name. Returns its id either way. */
    @Transaction
    suspend fun addSection(name: String): Long =
        findSection(name)?.id
            ?: insertSection(SectionEntity(name = name, position = (allSections().maxOfOrNull { it.position } ?: 0) + 1))

    /** Does nothing when another section has the name already. */
    @Query("UPDATE OR IGNORE sections SET name = :name WHERE id = :id")
    suspend fun renameSection(id: Long, name: String)

    @Query("UPDATE sections SET position = (SELECT MIN(position) FROM sections) - 1 WHERE id = :id")
    suspend fun moveSectionToFront(id: Long)

    /** Its items stay, without a section. */
    @Query("DELETE FROM sections WHERE id = :id")
    suspend fun deleteSection(id: Long)

    /**
     * Finds items whose text, tags or section contain [escapedQuery]. A plain substring match is used because
     * Arabic joins words like "the" and "and" to the next word, which word indexes miss.
     */
    @Query(
        """
        SELECT * FROM items
        WHERE (:kind IS NULL OR kind = :kind) AND (
            text LIKE '%' || :escapedQuery || '%' ESCAPE '\'
            OR id IN (SELECT itemId FROM item_tags WHERE tag LIKE '%' || :escapedQuery || '%' ESCAPE '\')
            OR sectionId IN (SELECT id FROM sections WHERE name LIKE '%' || :escapedQuery || '%' ESCAPE '\')
        )
        ORDER BY pinned DESC, createdAt DESC, dumpId DESC, position
        """,
    )
    fun observeItems(kind: ItemKind?, escapedQuery: String): Flow<List<ItemEntity>>

    // updatedAt always moves past createdAt, because that is what marks an item as touched.
    @Query("UPDATE items SET completedAt = :completedAt, updatedAt = MAX(:now, createdAt + 1) WHERE id = :id")
    suspend fun setCompleted(id: Long, completedAt: Long?, now: Long)

    /** The same text again is not a change, so it does not mark the item as touched. */
    @Query("UPDATE items SET text = :text, updatedAt = MAX(:now, createdAt + 1) WHERE id = :id AND text != :text")
    suspend fun setText(id: Long, text: String, now: Long)

    @Query("UPDATE items SET kind = :kind, dueAt = :dueAt, updatedAt = MAX(:now, createdAt + 1) WHERE id = :id")
    suspend fun setKind(id: Long, kind: ItemKind, dueAt: Long?, now: Long)

    @Query("UPDATE items SET color = :color, updatedAt = MAX(:now, createdAt + 1) WHERE id = :id")
    suspend fun setColor(id: Long, color: NoteColor?, now: Long)

    @Query("UPDATE items SET sectionId = :sectionId, updatedAt = MAX(:now, createdAt + 1) WHERE id = :id")
    suspend fun setSection(id: Long, sectionId: Long?, now: Long)

    @Query("UPDATE items SET dueAt = :dueAt, updatedAt = MAX(:now, createdAt + 1) WHERE id = :id")
    suspend fun setDue(id: Long, dueAt: Long?, now: Long)

    @Query("UPDATE items SET pinned = :pinned, updatedAt = MAX(:now, createdAt + 1) WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, now: Long)

    /** Everything from the dumps made since [start], in the order it was said. */
    @Query(
        """
        SELECT items.* FROM items JOIN dumps ON dumps.id = items.dumpId
        WHERE dumps.createdAt >= :start ORDER BY dumps.createdAt, dumps.id, items.position
        """,
    )
    fun observeCaughtSince(start: Long): Flow<List<ItemEntity>>

    @Query("SELECT COUNT(*) FROM items WHERE completedAt >= :start")
    fun observeDoneSince(start: Long): Flow<Int>

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("SELECT * FROM dumps WHERE id = :id")
    suspend fun findDump(id: Long): DumpEntity?

    /** Dumps with words that were saved before [before] and never sorted, because the app was stopped. */
    @Query("SELECT id FROM dumps WHERE status = 'CAPTURED' AND createdAt < :before AND TRIM(transcript) != ''")
    suspend fun findUnsorted(before: Long): List<Long>

    @Query("DELETE FROM dumps WHERE id = :id")
    suspend fun deleteDump(id: Long)

    @Query(
        """
        UPDATE dumps SET transcript = :transcript, languageTag = :languageTag, audioFile = :audioFile,
            durationMs = :durationMs, updatedAt = :now
        WHERE id = :id
        """,
    )
    suspend fun updateVoice(
        id: Long,
        transcript: String,
        languageTag: String?,
        audioFile: String?,
        durationMs: Long,
        now: Long,
    )

    @Query(
        """
        UPDATE dumps SET transcript = TRIM(transcript || ' ' || :words), audioFile = :audioFile,
            status = 'CAPTURED', updatedAt = :now
        WHERE id = :id
        """,
    )
    suspend fun addTranscribedWords(id: Long, words: String, audioFile: String, now: Long)

    @Transaction
    @Query("SELECT * FROM dumps ORDER BY createdAt, id")
    suspend fun allDumps(): List<DumpWithItems>

    @Query("SELECT EXISTS (SELECT 1 FROM dumps WHERE createdAt = :createdAt AND source = :source)")
    suspend fun hasDump(createdAt: Long, source: CaptureSource): Boolean

    /**
     * Adds dumps from a backup, all or none. The ones already here stay as they are. Returns how many were new.
     * Items point to [sections] by the ids they have there. A section that is here already is used as it is.
     */
    @Transaction
    suspend fun restore(dumps: List<DumpWithItems>, sections: List<SectionEntity>): Int {
        val sectionIds = sections.associate { it.id to addSection(it.name) }
        return dumps.count { saved ->
            if (hasDump(saved.dump.createdAt, saved.dump.source)) return@count false
            val dumpId = insertDump(saved.dump.copy(id = 0))
            saved.items.forEach { item ->
                val itemId = insertItem(item.copy(id = 0, dumpId = dumpId, sectionId = sectionIds[item.sectionId]))
                insertTags(saved.tagsOf(item).map { ItemTagEntity(itemId, it) })
            }
            true
        }
    }

    /** The recordings whose words are in their dump. The pattern is the ending in `Recordings`. */
    @Query("SELECT id, audioFile FROM dumps WHERE audioFile LIKE '%-text.wav'")
    suspend fun transcribedRecordings(): List<DumpRecording>

    @Query("UPDATE dumps SET audioFile = NULL WHERE id = :id AND audioFile = :audioFile")
    suspend fun forgetRecording(id: Long, audioFile: String)
}
