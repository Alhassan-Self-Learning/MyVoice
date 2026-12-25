package com.myvoice.app.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.Junction
import androidx.room3.PrimaryKey
import androidx.room3.Relation
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.NoteColor

/** One brain dump: the raw words exactly as captured. Times are epoch milliseconds. */
@Entity(tableName = "dumps", indices = [Index("createdAt")])
data class DumpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transcript: String,
    val title: String? = null,
    val summary: String? = null,
    val source: CaptureSource,
    val status: DumpStatus,
    /** The [com.myvoice.app.domain.organize.Organizer.id] that sorted this dump. */
    val organizedBy: String? = null,
    val languageTag: String? = null,
    /** File name of the recording in app storage, when there is one. */
    val audioFile: String? = null,
    val durationMs: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

/** A place the owner made for items, shown as a tab on the first screen. */
@Entity(tableName = "sections", indices = [Index("name", unique = true)])
data class SectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    /** Order of the tabs. */
    val position: Int,
)

/** One sorted piece of a dump. */
@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = DumpEntity::class,
            parentColumns = ["id"],
            childColumns = ["dumpId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sectionId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("dumpId"), Index("kind", "completedAt"), Index("dueAt"), Index("sectionId")],
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dumpId: Long,
    val kind: ItemKind,
    val text: String,
    /** Order within the dump. */
    val position: Int,
    val dueAt: Long? = null,
    val pinned: Boolean = false,
    /** Null while a task is open. */
    val completedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    /** The owner's own section this is in, if any. */
    val sectionId: Long? = null,
    /** The colour the owner gave it, if any. */
    val color: NoteColor? = null,
)

@Entity(
    tableName = "item_tags",
    primaryKeys = ["itemId", "tag"],
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("tag")],
)
data class ItemTagEntity(val itemId: Long, val tag: String)

data class DumpWithItems(
    @Embedded val dump: DumpEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["dumpId"]) val items: List<ItemEntity>,
    @Relation(
        parentColumns = ["id"],
        entityColumns = ["itemId"],
        associateBy = Junction(ItemEntity::class, parentColumns = ["dumpId"], entityColumns = ["id"]),
    )
    val tags: List<ItemTagEntity> = emptyList(),
) {
    fun tagsOf(item: ItemEntity): List<String> = tags.filter { it.itemId == item.id }.map { it.tag }
}

data class DumpRecording(val id: Long, val audioFile: String)
