package com.myvoice.app.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object Today : NavKey

@Serializable
data object Library : NavKey

@Serializable
data object Settings : NavKey

/** Theme, colours and text size. */
@Serializable
data object Look : NavKey

/** A new dump. It opens already listening. */
@Serializable
data object Capture : NavKey

/** How to start speaking with the power button. */
@Serializable
data object Shortcut : NavKey

/** The end of the day: what is left to do. */
@Serializable
data object Review : NavKey

/** @property itemId the note to open, when the dump has more than one. */
@Serializable
data class DumpDetail(val dumpId: Long, val itemId: Long? = null) : NavKey

fun MutableList<NavKey>.goBack() {
    if (size > 1) removeAt(lastIndex)
}
