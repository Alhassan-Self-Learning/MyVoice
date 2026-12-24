package com.myvoice.app.ui.components

import com.myvoice.app.R
import com.myvoice.app.domain.ItemKind

/** The name of the whole group, for filters and headings. */
val ItemKind.label: Int
    get() = when (this) {
        ItemKind.TASK -> R.string.kind_task
        ItemKind.IDEA -> R.string.kind_idea
        ItemKind.NOTE -> R.string.kind_note
        ItemKind.JOURNAL -> R.string.kind_journal
    }

/** The name of a single item. */
val ItemKind.itemLabel: Int
    get() = when (this) {
        ItemKind.TASK -> R.string.item_task
        ItemKind.IDEA -> R.string.item_idea
        ItemKind.NOTE -> R.string.item_note
        ItemKind.JOURNAL -> R.string.item_journal
    }
