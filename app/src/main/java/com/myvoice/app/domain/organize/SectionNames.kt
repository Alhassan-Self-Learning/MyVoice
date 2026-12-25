package com.myvoice.app.domain.organize

import java.util.Locale

/** Finds out without AI which of the owner's sections some words belong to: the one they mention by name. */
class SectionNames(names: List<String>) {
    // The longest name first, so that "Work trips" wins over "Work".
    private val patterns = names.sortedByDescending { it.length }.mapNotNull { name ->
        val words = plain(name).split(WHITESPACE).filter { it.isNotEmpty() }
        if (words.isEmpty()) return@mapNotNull null
        val first = words.first()
        val start = if (first.first() in ARABIC) ATTACHED + Regex.escape(first.withoutArticle()) else Regex.escape(first)
        val rest = words.drop(1).joinToString("") { """\s+""" + Regex.escape(it) }
        name to Regex("""(?<![\p{L}\p{N}])$start$rest(?![\p{L}\p{N}])""")
    }

    fun mentionedIn(words: String): String? {
        val text = plain(words)
        return patterns.firstOrNull { (_, pattern) -> pattern.containsMatchIn(text) }?.first
    }

    /** Speech recognition often leaves out hamzas and marks, and writes ه for ة. */
    private fun plain(text: String) = text.lowercase(Locale.ROOT)
        .replace(MARKS, "")
        .replace(ALEFS, "ا")
        .replace('ة', 'ه')
        .replace('ى', 'ي')

    private fun String.withoutArticle() = removePrefix("ال").takeIf { it.length >= 2 } ?: this

    private companion object {
        val WHITESPACE = Regex("""\s+""")
        val ARABIC = '\u0600'..'\u06FF'

        /** Vowel marks and the stretching line. */
        val MARKS = Regex("[\u064B-\u065F\u0670\u0640]")
        val ALEFS = Regex("[أإآٱ]")

        /** "And", "in", "to", "like" and "the" are joined to the next word in Arabic. */
        const val ATTACHED = "[وف]?(?:[بك]?ال|لل|[بلك])?"
    }
}
