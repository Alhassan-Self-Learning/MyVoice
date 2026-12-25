package com.myvoice.app.domain.organize

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SectionNamesTest {
    private val sections = SectionNames(listOf("Work", "Work trips", "الجامعة", "بيت", "C++ ideas"))

    @Test
    fun `a name counts only as a whole word, and the longest one wins`() {
        assertEquals("Work", sections.mentionedIn("Finish the slides for work."))
        assertEquals("Work trips", sections.mentionedIn("Two work  trips in May"))
        assertEquals("C++ ideas", sections.mentionedIn("Add to c++ ideas, a parser"))
        assertNull(sections.mentionedIn("The network is down"))
    }

    @Test
    fun `Arabic names are found with joined letters and loose spelling`() {
        assertEquals("الجامعة", sections.mentionedIn("اضافه مشروع للجامعه"))
        assertEquals("الجامعة", sections.mentionedIn("عندي محاضرة في الجامعة"))
        assertEquals("الجامعة", sections.mentionedIn("وبالجامعة قابلت سالم"))
        assertEquals("بيت", sections.mentionedIn("أشياء ناقصة في البيت"))
        assertNull(sections.mentionedIn("بيتزا على العشاء"))
    }

    @Test
    fun `no sections, no match`() = assertNull(SectionNames(emptyList()).mentionedIn("anything"))
}
