package com.myvoice.app.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.ItemKind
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

    /** Stores a sorting result in one step, so a dump never shows half of its items. */
    @Transaction
    suspend fun saveOrganized(dumpId: Long, organized: OrganizedDump, organizedBy: String, now: Long) {
        organized.items.forEachIndexed { index, item ->
            val itemId = insertItem(
                ItemEntity(
                    dumpId = dumpId,
                    kind = item.kind,
                    text = item.text,
                    position = index,
                    dueAt = item.dueAt,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            insertTags(item.tags.distinct().map { ItemTagEntity(itemId, it) })
        }
        updateOrganized(dumpId, organized.title, organized.summary, DumpStatus.ORGANIZED, organizedBy, now)
    }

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

    /**
     * Finds items whose text contains [escapedQuery]. A plain substring match is used because
     * Arabic joins words like "the" and "and" to the next word, which word indexes miss.
     */
    @Query(
        """
        SELECT * FROM items
        WHERE (:kind IS NULL OR kind = :kind) AND text LIKE '%' || :escapedQuery || '%' ESCAPE '\'
        ORDER BY pinned DESC, createdAt DESC, dumpId DESC, position
        """,
    )
    fun observeItems(kind: ItemKind?, escapedQuery: String): Flow<List<ItemEntity>>

    @Query("UPDATE items SET completedAt = :completedAt, updatedAt = :now WHERE id = :id")
    suspend fun setCompleted(id: Long, completedAt: Long?, now: Long)

    @Query("DELETE FROM dumps WHERE id = :id")
    suspend fun deleteDump(id: Long)
}
