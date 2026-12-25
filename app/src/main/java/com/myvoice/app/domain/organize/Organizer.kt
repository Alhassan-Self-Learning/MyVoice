package com.myvoice.app.domain.organize

import com.myvoice.app.domain.ItemKind
import java.time.ZoneId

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
    val zone: ZoneId = ZoneId.systemDefault(),
    /** Items from an earlier sorting that stay as they are, so they must not come back twice. */
    val kept: List<String> = emptyList(),
    /** The names of the owner's own sections, which items can be put in. */
    val sections: List<String> = emptyList(),
)

data class OrganizedDump(
    val title: String,
    val summary: String? = null,
    val items: List<OrganizedItem>,
    /** Set when another [Organizer] than the one asked did the work. */
    val organizedBy: String? = null,
)

data class OrganizedItem(
    val kind: ItemKind,
    val text: String,
    val dueAt: Long? = null,
    val tags: List<String> = emptyList(),
    /** One of [OrganizeRequest.sections], when it fits. */
    val section: String? = null,
)
