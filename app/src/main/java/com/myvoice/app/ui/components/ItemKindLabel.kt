package com.myvoice.app.ui.components

import com.myvoice.app.R
import com.myvoice.app.domain.ItemKind

val ItemKind.label: Int
    get() = when (this) {
        ItemKind.TASK -> R.string.kind_task
        ItemKind.IDEA -> R.string.kind_idea
        ItemKind.NOTE -> R.string.kind_note
        ItemKind.JOURNAL -> R.string.kind_journal
    }
