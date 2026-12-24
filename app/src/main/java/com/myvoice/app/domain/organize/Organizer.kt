package com.myvoice.app.domain.organize

import com.myvoice.app.domain.ItemKind

/**
 * Turns the raw words of a dump into sorted items.
 *
 * This is the seam between the app and any AI provider. Implementations may throw;
 * the caller keeps the raw words either way.
 */
interface Organizer {
    /** Stable name stored with each dump, such as "on-device". */
    val id: String

    suspend fun organize(request: OrganizeRequest): OrganizedDump
}

data class OrganizeRequest(
    val transcript: String,
    /** When the words were said, so that "tomorrow" can be worked out. */
    val capturedAt: Long,
    /** BCP 47 tag such as "en" or "ar", when known. */
    val languageTag: String? = null,
)

data class OrganizedDump(
    val title: String,
    val summary: String? = null,
    val items: List<OrganizedItem>,
)

data class OrganizedItem(
    val kind: ItemKind,
    val text: String,
    val dueAt: Long? = null,
    val tags: List<String> = emptyList(),
)
