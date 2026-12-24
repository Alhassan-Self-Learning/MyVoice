package com.myvoice.app.domain.organize

import com.myvoice.app.domain.ItemKind

/**
 * Sorts a dump with word cues only, in English and Arabic. It needs no network and no key,
 * so it is also the fallback whenever an AI provider is missing or fails.
 */
class OnDeviceOrganizer : Organizer {
    override val id = "on-device"

    override suspend fun organize(request: OrganizeRequest): OrganizedDump {
        val items = split(request.transcript).map(::classify)
        return OrganizedDump(title = titleFor(request.transcript), items = items)
    }

    private fun split(transcript: String): List<String> =
        transcript
            .split(SENTENCE_END)
            .flatMap { it.split(BEFORE_CUE) }
            .map { it.trim(' ', ',', '،', '-') }
            .filter { part -> part.any(Char::isLetterOrDigit) }

    private fun classify(part: String): OrganizedItem {
        TASK_LEAD.find(part)?.let { lead ->
            val rest = part.substring(lead.range.last + 1).trim()
            // "I need to" alone says nothing, so keep the words as they were.
            return OrganizedItem(ItemKind.TASK, rest.ifEmpty { part }.capitalized())
        }
        val kind = when {
            IDEA.containsMatchIn(part) -> ItemKind.IDEA
            JOURNAL.containsMatchIn(part) -> ItemKind.JOURNAL
            else -> ItemKind.NOTE
        }
        return OrganizedItem(kind, part.capitalized())
    }

    private fun titleFor(transcript: String): String {
        val words = transcript.trim().split(WHITESPACE)
        val title = words.take(TITLE_WORDS).joinToString(" ").trimEnd('.', ',', '،', '!', '?', '؟')
        return (if (words.size > TITLE_WORDS) "$title…" else title).capitalized()
    }

    private fun String.capitalized() = replaceFirstChar(Char::titlecase)

    private companion object {
        const val TITLE_WORDS = 6

        val WHITESPACE = Regex("""\s+""")

        // A period inside a number or a web address does not end a sentence.
        val SENTENCE_END = Regex("""[\n!?؟;؛]+|\.+(?=\s|$)""")

        const val TASK_CUES =
            """i (?:really )?(?:need|have|want) to|i(?:['’]ve)? (?:got to|gotta)|i (?:should|must)|""" +
                """remind me to|remember to|do(?:n['’]t| not) forget to|to[- ]?do:?|""" +
                """لازم|يجب أن|يجب ان|ذكرني|ذكّرني|لا تنس(?:ى)?|أحتاج أن|احتاج ان|أحتاج|علي أن|عليّ أن"""

        const val IDEA_CUES =
            """i have an idea|(?:new |another )?idea:?|what if|maybe (?:i|we) (?:could|can)|it would be (?:cool|nice|great)|""" +
                """عندي فكرة|لدي فكرة|فكرة:?|ماذا لو"""

        const val JOURNAL_CUES =
            """i(?:['’]m| am| was)? (?:feel|felt|feeling|happy|sad|tired|stressed|grateful|proud|worried|excited)|""" +
                """today (?:was|i)|أشعر|اشعر|شعرت|أنا سعيد|أنا حزين|أنا متعب|اليوم كان"""

        // Letter lookarounds instead of \b, which treats Arabic differently on the JVM and Android.
        const val START = """(?<!\p{L})"""
        const val END = """(?!\p{L})"""

        const val JOINER = """(?:(?:and|also|then|so|oh|ثم|وأيضا|وأيضًا)[\s,،]+)*"""

        val OPTIONS = setOf(RegexOption.IGNORE_CASE)

        val TASK_LEAD = Regex("""^$JOINER(?:$TASK_CUES)$END[\s,،:]*""", OPTIONS)
        val IDEA = Regex("""$START(?:$IDEA_CUES)$END""", OPTIONS)
        val JOURNAL = Regex("""$START(?:$JOURNAL_CUES)$END""", OPTIONS)

        // Speech often arrives without punctuation, so a cue phrase also starts a new item.
        val BEFORE_CUE = Regex(
            """[\s,،]+(?=(?:(?:and|also|then|so|ثم)[\s,،]+)?(?:$TASK_CUES|i have an idea|عندي فكرة|لدي فكرة)$END)""",
            OPTIONS,
        )
    }
}
