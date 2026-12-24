package com.myvoice.app.ui

import com.myvoice.app.data.local.DumpEntity
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.detail.toShareText
import org.junit.Assert.assertEquals
import org.junit.Test

class DumpTextTest {
    private val dump = DumpEntity(
        transcript = "raw words",
        source = CaptureSource.TYPED,
        status = DumpStatus.ORGANIZED,
        createdAt = 0,
        updatedAt = 0,
    )

    private fun item(kind: ItemKind, text: String, position: Int, completedAt: Long? = null, dueAt: Long? = null) = ItemEntity(
        dumpId = 0,
        kind = kind,
        text = text,
        position = position,
        completedAt = completedAt,
        dueAt = dueAt,
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun `groups items under their kind`() {
        val text = DumpWithItems(
            dump,
            listOf(
                item(ItemKind.NOTE, "Door is green", position = 1),
                item(ItemKind.TASK, "Pay rent", position = 2, completedAt = 5, dueAt = 7),
                item(ItemKind.TASK, "Buy milk", position = 0),
            ),
        ).toShareText({ "at $it" }) { it.name }

        assertEquals("TASK\n- [ ] Buy milk\n- [x] Pay rent (at 7)\n\nNOTE\n- Door is green", text)
    }

    @Test
    fun `falls back to the raw words`() {
        assertEquals("raw words", DumpWithItems(dump, emptyList()).toShareText({ "at $it" }) { it.name })
    }
}
