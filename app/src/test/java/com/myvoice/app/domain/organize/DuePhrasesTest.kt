package com.myvoice.app.domain.organize

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuePhrasesTest {
    /** A Thursday. */
    private val spokenAt = LocalDateTime.of(2026, 12, 24, 14, 30)

    private fun check(expected: String?, vararg phrases: String) = phrases.forEach {
        assertEquals(it, expected?.let(LocalDateTime::parse), DuePhrases.find(it, spokenAt)?.at)
    }

    @Test
    fun `days, with and without a time`() {
        check("2026-12-25T17:00", "call mum tomorrow at 5", "Call mum tomorrow at 5 PM", "tomorrow 5pm", "tomorrow at five")
        check("2026-12-25T17:00", "أكلم أمي بكرة الساعة ٥", "غداً الساعة خمسة", "بكرا الساعة الخامسة مساءً", "باكر الساعة 5 العصر")
        check("2026-12-25T09:00", "buy milk tomorrow", "أشتري حليب بكرة", "tomorrow morning", "بكرة الصبح")
        check("2026-12-25T19:00", "tomorrow evening", "غدا المغرب")
        check("2026-12-26T09:00", "the day after tomorrow", "بعد بكرة", "بعد غد")
        check("2026-12-27T09:00", "submit it on Sunday", "أسلمه يوم الأحد")
        check("2026-12-31T10:30", "next Thursday at 10:30", "الخميس الساعة عشرة ونص")
    }

    @Test
    fun `today and times without a day`() {
        check("2026-12-24T19:00", "call him today", "أتصل فيه اليوم")
        check("2026-12-24T21:00", "tonight", "الليلة", "at 9 tonight", "الساعة تسعة الليلة")
        check("2026-12-24T17:00", "leave at 5", "أطلع الساعة خمسة")
        check("2026-12-24T16:45", "الساعة خمسة إلا ربع")
        check("2026-12-25T08:00", "wake up at 8 am", "at 8 in the morning", "الساعة ثمانية الصبح")
        check("2026-12-25T12:00", "at noon")
        check("2026-12-24T18:15", "at 18:15")
        check("2026-12-25T00:00", "الساعة 12 الليلة", "at 12 tonight")
    }

    @Test
    fun `an amount of time from now`() {
        check("2026-12-24T14:50", "in 20 minutes", "بعد ٢٠ دقيقة")
        check("2026-12-24T16:30", "in two hours", "بعد ساعتين")
        check("2026-12-24T15:30", "in an hour", "بعد ساعة")
        check("2026-12-24T15:00", "in half an hour", "بعد نص ساعة")
        check("2026-12-27T09:00", "in 3 days", "بعد ثلاث أيام")
        check("2026-12-31T09:00", "in a week", "بعد أسبوع")
    }

    @Test
    fun `a minute is a whole minute`() {
        val at = spokenAt.plusSeconds(45)
        assertEquals(at.plusMinutes(1), DuePhrases.find("in 1 minute", at)?.at)
    }

    @Test
    fun `words that name no time to come`() {
        check(null, "buy milk", "أشتري حليب", "look at 5 people", "look at 20 percent", "today at 9 am", "call in", "العشاء لذيذ")
        check(null, "at 5th avenue", "at 5.5", "اليومية", "every morning")
    }

    @Test
    fun `only a day to come together with a time is surely a plan`() {
        assertTrue(DuePhrases.find("Dentist tomorrow at 4", spokenAt)!!.planned)
        assertFalse(DuePhrases.find("Tomorrow is Friday", spokenAt)!!.planned)
        assertFalse(DuePhrases.find("I saw her Monday at 4", spokenAt)!!.planned)
    }
}
