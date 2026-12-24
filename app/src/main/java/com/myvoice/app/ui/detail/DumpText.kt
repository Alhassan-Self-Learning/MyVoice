package com.myvoice.app.ui.detail

import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.components.copyText

/** Formats a sorted dump as plain text that pastes well anywhere. */
fun DumpWithItems.toShareText(dueName: (Long) -> String, kindName: (ItemKind) -> String): String {
    if (items.isEmpty()) return dump.transcript
    return items.sortedBy { it.position }.toShareText(dueName, kindName)
}

/** Groups items by kind, in the order they come. */
fun List<ItemEntity>.toShareText(dueName: (Long) -> String, kindName: (ItemKind) -> String): String {
    val groups = groupBy { it.kind }
    return ItemKind.entries
        .mapNotNull { kind -> groups[kind]?.let { kind to it } }
        .joinToString("\n\n") { (kind, items) ->
            val lines = items.joinToString("\n") { item ->
                val text = item.copyText(dueName)
                when {
                    kind != ItemKind.TASK -> "- $text"
                    item.completedAt != null -> "- [x] $text"
                    else -> "- [ ] $text"
                }
            }
            "${kindName(kind)}\n$lines"
        }
}
