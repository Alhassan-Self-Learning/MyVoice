package com.myvoice.app.domain.organize

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** @property planned true when the words can only be about something still to come. */
data class SpokenDue(val at: LocalDateTime, val planned: Boolean)

/**
 * Finds a time such as "tomorrow at 5" or «بكرة الساعة خمسة» without any AI, so that reminders also
 * work without a key or a connection. It knows common phrases only and prefers finding nothing to guessing.
 * The hours it gives to "morning" and the like match the instructions in `GeminiOrganizer`.
 */
object DuePhrases {
    private val DAY_START: LocalTime = LocalTime.of(9, 0)
    private val EVENING: LocalTime = LocalTime.of(19, 0)

    /** Nobody means an hour before this unless they say so. */
    private const val EARLIEST_LIKELY_HOUR = 7

    fun find(text: String, spokenAt: LocalDateTime): SpokenDue? {
        val words = text.simplified()
        after(words, spokenAt)?.let { return SpokenDue(it, planned = true) }

        val day = dayIn(words, spokenAt.toLocalDate())
        val part = PARTS.entries.find { it.key.containsMatchIn(words) }?.value
        val clock = clockIn(words, part)
        if (day == null && clock == null && !THIS_PART.containsMatchIn(words)) return null

        val date = day?.date ?: spokenAt.toLocalDate()
        // Twelve at night belongs to the evening before it.
        val nightEnds = if (NIGHT.containsMatchIn(words)) 1L else 0L
        val at = when {
            clock != null -> {
                val today = clock
                    .map { if (it == LocalTime.MIDNIGHT) date.plusDays(nightEnds).atTime(it) else date.atTime(it) }
                    .firstOrNull { it > spokenAt }
                // A clock time without a day is the next time the clock shows it.
                today ?: if (day == null) date.plusDays(1).atTime(clock.first()) else return null
            }
            part != null -> date.atTime(part)
            date == spokenAt.toLocalDate() -> date.atTime(EVENING)
            else -> date.atTime(DAY_START)
        }
        return SpokenDue(at, planned = day?.ahead == true && clock != null)
            .takeIf { it.at > spokenAt }
    }

    /** "In two hours", «بعد ساعتين». */
    private fun after(words: String, spokenAt: LocalDateTime): LocalDateTime? {
        HALF_HOUR.find(words)?.let { return spokenAt.plusMinutes(30) }
        QUARTER_HOUR.find(words)?.let { return spokenAt.plusMinutes(15) }
        PAIR.find(words)?.let { return spokenAt.plusUnits(2, it.groupValues[1]) }
        val match = AFTER.find(words) ?: return null
        val amount = match.groupValues[1].let { if (it.isBlank()) 1 else it.toNumber() ?: return null }
        return spokenAt.plusUnits(amount, match.groupValues[2])
    }

    private fun LocalDateTime.plusUnits(amount: Int, unit: String): LocalDateTime = when {
        unit.startsWith("min") || unit.startsWith("دق") -> plusMinutes(amount.toLong())
        unit.startsWith("hour") || unit.startsWith("ساع") -> plusHours(amount.toLong())
        // Days and weeks are counted in whole days.
        unit.startsWith("week") || unit.startsWith("اسب") -> toLocalDate().plusWeeks(amount.toLong()).atTime(DAY_START)
        else -> toLocalDate().plusDays(amount.toLong()).atTime(DAY_START)
    }.truncatedTo(ChronoUnit.MINUTES)

    private class Day(val date: LocalDate, val ahead: Boolean)

    private fun dayIn(words: String, today: LocalDate): Day? = when {
        DAY_AFTER_TOMORROW.containsMatchIn(words) -> Day(today.plusDays(2), ahead = true)
        TOMORROW.containsMatchIn(words) -> Day(today.plusDays(1), ahead = true)
        TODAY.containsMatchIn(words) -> Day(today, ahead = false)
        else -> WEEKDAYS.entries.find { it.key.containsMatchIn(words) }
            ?.let { Day(today.with(TemporalAdjusters.next(it.value)), ahead = false) }
    }

    /** The times a spoken hour can mean, the likelier one first. */
    private fun clockIn(words: String, part: LocalTime?): List<LocalTime>? {
        if (NOON.containsMatchIn(words)) return listOf(LocalTime.NOON)
        val match = CLOCKS.firstNotNullOfOrNull { it.find(words) } ?: return null
        val hour = match.groupValues[1].toNumber()?.takeIf { it in 0..23 } ?: return null
        val extra = match.groupValues[3]
        val minute = match.groupValues[2].toIntOrNull()?.takeIf { it < 60 } ?: when {
            "نص" in extra -> 30
            "ربع" in extra && "الا" in extra -> -15
            "ربع" in extra -> 15
            "ثلث" in extra -> 20
            else -> 0
        }
        val half = match.groupValues[4]
        val morning = half.startsWith("a") || (half.isEmpty() && MORNING.containsMatchIn(words))
        val later = half.startsWith("p") || (half.isEmpty() && part != null && !morning)
        val hours = when {
            hour > 12 || hour == 0 -> listOf(hour)
            hour == 12 -> listOf(if (morning || (half.isEmpty() && NIGHT.containsMatchIn(words))) 0 else 12)
            morning -> listOf(hour)
            later -> listOf(hour + 12)
            else -> listOf(hour, hour + 12).filter { it >= EARLIEST_LIKELY_HOUR }
        }
        return hours.map { LocalTime.of(it, 0).plusMinutes(minute.toLong()) }
    }

    /** One spelling for letters that people and recognizers write in several ways. */
    private fun String.simplified(): String = buildString {
        for (c in this@simplified.lowercase()) {
            when (c) {
                in '\u064B'..'\u0652', '\u0640' -> Unit
                'أ', 'إ', 'آ' -> append('ا')
                'ى' -> append('ي')
                'ة' -> append('ه')
                in '٠'..'٩' -> append('0' + (c - '٠'))
                else -> append(c)
            }
        }
    }

    private fun String.toNumber(): Int? = trim().let { it.toIntOrNull() ?: NUMBERS[it] }

    private val NUMBERS = buildMap {
        put("a", 1)
        put("an", 1)
        listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")
            .forEachIndexed { index, word -> put(word, index + 1) }
        listOf(
            "واحده|الواحده|وحده", "ثنتين|اثنين|الثانيه|تنتين", "ثلاث|ثلاثه|الثالثه|تلاته", "اربع|اربعه|الرابعه",
            "خمس|خمسه|الخامسه", "ست|سته|السادسه", "سبع|سبعه|السابعه", "ثمان|ثمانيه|الثامنه|تمانيه",
            "تسع|تسعه|التاسعه", "عشر|عشره|العاشره", "احدعش|احدي عشر|الحاديه عشره|حداشر", "اثنا عشر|اثنعش|الثانيه عشره|اتناشر",
        ).forEachIndexed { index, forms -> forms.split('|').forEach { put(it, index + 1) } }
    }

    private const val START = """(?<!\p{L})"""
    private const val END = """(?!\p{L})"""

    /** "And", "in" and "for" are single letters attached to an Arabic word. */
    private const val ATTACHED = "[وبلف]?"

    private fun word(pattern: String) = Regex("$START$ATTACHED(?:$pattern)$END")

    private val NUMBER = """\d{1,3}|""" + NUMBERS.keys.sortedByDescending(String::length).joinToString("|")

    private val HALF_HOUR = word("(?:in )?half an hour|بعد (?:نص|نصف) ساعه")
    private val QUARTER_HOUR = word("بعد ربع ساعه")
    private val PAIR = word("بعد (دقيقتين|ساعتين|يومين|اسبوعين)")
    private val AFTER = word("(?:in|بعد)( (?:$NUMBER))? (minutes?|mins?|hours?|days?|weeks?|دقيقه|دقايق|دقائق|ساعه|ساعات|يوم|ايام|اسبوع|اسابيع)")

    private val DAY_AFTER_TOMORROW = word("day after tomorrow|بعد (?:بكره|بكرا|باكر|غد|الغد)")
    private val TOMORROW = word("tomorrow|بكره|بكرا|باكر|غدا|غد|الغد")
    private val TODAY = word("today|tonight|this (?:morning|afternoon|evening)|اليوم|الليله")
    private val WEEKDAYS = mapOf(
        "monday|الاثنين|الاتنين" to DayOfWeek.MONDAY,
        "tuesday|الثلاثاء|الثلاثا|التلات" to DayOfWeek.TUESDAY,
        "wednesday|الاربعاء|الاربعا" to DayOfWeek.WEDNESDAY,
        "thursday|الخميس" to DayOfWeek.THURSDAY,
        "friday|الجمعه" to DayOfWeek.FRIDAY,
        "saturday|السبت" to DayOfWeek.SATURDAY,
        "sunday|الاحد" to DayOfWeek.SUNDAY,
    ).mapKeys { word(it.key) }

    private val THIS_PART = word("tonight|this (?:morning|afternoon|evening)|الليله")
    private val MORNING = word("morning|صباحا|الصباح|الصبح|الفجر")
    private val NIGHT = word("night|tonight|ليلا|الليل|الليله")
    private val PARTS = linkedMapOf(
        MORNING to DAY_START,
        word("afternoon|العصر|عصرا") to LocalTime.of(15, 0),
        word("evening|مساء|المساء|المسا|المغرب|العشا") to EVENING,
        NIGHT to LocalTime.of(21, 0),
        word("الظهر|ظهرا") to LocalTime.NOON,
    )
    private val NOON = word("(?:at )?noon")

    private const val MINUTES = """(?:[:.](\d{2}))?"""
    private const val HALF_OF_DAY = """(?: ?(am|pm|a\.m|p\.m))"""
    private const val ARABIC_EXTRA = """( ?و ?(?:نصف|نص|ربع|ثلث)| الا ربع)?"""

    /** Groups: hour, minutes, a spoken fraction, am or pm. */
    private val CLOCKS = listOf(
        Regex("""$START(\d{1,2})$MINUTES()$HALF_OF_DAY$END"""),
        Regex("""${START}at ($NUMBER)$MINUTES()$HALF_OF_DAY?(?![\p{L}\d]|[.:]\d| ?%| (?:percent|people|dollars|dirhams))"""),
        Regex("""$START${ATTACHED}الساعه ($NUMBER)$MINUTES$ARABIC_EXTRA()$END"""),
    )
}
