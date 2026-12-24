package com.myvoice.app.ui.detail

import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.domain.ItemKind

/** Formats a sorted dump as plain text that pastes well anywhere. */
fun DumpWithItems.toShareText(kindName: (ItemKind) -> String): String {
    if (items.isEmpty()) return dump.transcript
    val groups = items.sortedBy { it.position }.groupBy { it.kind }
    return ItemKind.entries
        .mapNotNull { kind -> groups[kind]?.let { kind to it } }
        .joinToString("\n\n") { (kind, items) ->
            val lines = items.joinToString("\n") { item ->
                when {
                    kind != ItemKind.TASK -> "- ${item.text}"
                    item.completedAt != null -> "- [x] ${item.text}"
                    else -> "- [ ] ${item.text}"
                }
            }
            "${kindName(kind)}\n$lines"
        }
}
