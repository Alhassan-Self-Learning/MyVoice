package com.myvoice.app.domain.organize

import com.myvoice.app.domain.ItemKind
import java.time.Instant

/**
 * Sorts a dump with word cues only, in English and Arabic. It needs no network and no key,
 * so it is also the fallback whenever an AI provider is missing or fails.
 */
class OnDeviceOrganizer : Organizer {
    override val id = ID

    override suspend fun organize(request: OrganizeRequest): OrganizedDump {
        val sections = SectionNames(request.sections)
        val items = split(request.transcript).map { classify(it, request).copy(section = sections.mentionedIn(it)) }
        return OrganizedDump(title = titleFor(request.transcript), items = items)
    }

    private fun split(transcript: String): List<String> =
        transcript
            .split(SENTENCE_END)
            .flatMap { it.split(BEFORE_CUE) }
            .map { it.trim(' ', ',', '،', '-') }
            .filter { part -> part.any(Char::isLetterOrDigit) }

    private fun classify(part: String, request: OrganizeRequest): OrganizedItem {
        val spokenAt = Instant.ofEpochMilli(request.capturedAt).atZone(request.zone).toLocalDateTime()
        val due = DuePhrases.find(part, spokenAt)
        val dueAt = due?.at?.atZone(request.zone)?.toInstant()?.toEpochMilli()
        TASK_LEAD.find(part)?.let { lead ->
            val rest = part.substring(lead.range.last + 1).trim()
            // "I need to" alone says nothing, so keep the words as they were.
            return OrganizedItem(ItemKind.TASK, rest.ifEmpty { part }.capitalized(), dueAt)
        }
        val kind = when {
            IDEA.containsMatchIn(part) -> ItemKind.IDEA
            JOURNAL.containsMatchIn(part) -> ItemKind.JOURNAL
            // "Dentist tomorrow at 4" has no task word, but it is an appointment.
            due?.planned == true -> return OrganizedItem(ItemKind.TASK, part.capitalized(), dueAt)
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

    companion object {
        const val ID = "on-device"

        private const val TITLE_WORDS = 6

        private val WHITESPACE = Regex("""\s+""")

        // A period inside a number or a web address does not end a sentence.
        private val SENTENCE_END = Regex("""[\n!?؟;؛]+|\.+(?=\s|$)""")

        private const val TASK_CUES =
            """i (?:really )?(?:need|have|want) to|i(?:['’]ve)? (?:got to|gotta)|i (?:should|must)|""" +
                """remind me to|remember to|do(?:n['’]t| not) forget to|to[- ]do:|todo:?|""" +
                """لازم|يجب أن|يجب ان|ذكرني|ذكّرني|لا تنسى?|أحتاج أن|احتاج ان|أحتاج|علي أن|عليّ أن"""

        private const val IDEA_CUES =
            """i have an idea|(?:new |another )?idea:?|what if|maybe (?:i|we) (?:could|can)|it would be (?:cool|nice|great)|""" +
                """عندي فكرة|لدي فكرة|فكرة:?|ماذا لو"""

        private const val JOURNAL_CUES =
            """i(?:['’]m| am| was)? (?:feel|felt|feeling|happy|sad|tired|stressed|grateful|proud|worried|excited)|""" +
                """today (?:was|i)|أشعر|اشعر|شعرت|أنا سعيد|أنا حزين|أنا متعب|اليوم كان"""

        // Letter lookarounds instead of \b, which treats Arabic differently on the JVM and Android.
        private const val START = """(?<!\p{L})"""
        private const val END = """(?!\p{L})"""

        // "And" in Arabic is a single letter attached to the next word.
        private const val JOINER = """(?:(?:and|also|then|so|oh|ثم|وأيضا|وأيضًا)[\s,،]+)"""
        private const val ATTACHED_AND = "و"

        private val OPTIONS = setOf(RegexOption.IGNORE_CASE)

        private val TASK_LEAD = Regex("""^$JOINER*$ATTACHED_AND?(?:$TASK_CUES)$END[\s,،:]*""", OPTIONS)
        private val IDEA = Regex("""$START(?:$IDEA_CUES)$END""", OPTIONS)
        private val JOURNAL = Regex("""$START(?:$JOURNAL_CUES)$END""", OPTIONS)

        /** Phrases that start something new even when nothing joins them to the words before. */
        private const val STRONG_CUES =
            """remind me to|do(?:n['’]t| not) forget to|i have an idea|ذكرني|ذكّرني|لا تنسى?|عندي فكرة|لدي فكرة"""

        // Speech often arrives without punctuation, so some cues also start a new item. The weaker
        // ones need a joining word, or "the things I need to do" would be cut in half.
        private val BEFORE_CUE = Regex(
            """[\s,،]+(?:(?:$JOINER+$ATTACHED_AND?|$ATTACHED_AND)(?=(?:$TASK_CUES|$IDEA_CUES)$END)|(?=(?:$STRONG_CUES)$END))""",
            OPTIONS,
        )
    }
}
