package com.myvoice.app.domain.organize

import com.myvoice.app.domain.ItemKind.IDEA
import com.myvoice.app.domain.ItemKind.JOURNAL
import com.myvoice.app.domain.ItemKind.NOTE
import com.myvoice.app.domain.ItemKind.TASK
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class OnDeviceOrganizerTest {
    private val organizer = OnDeviceOrganizer()

    private suspend fun sort(text: String) =
        organizer.organize(OrganizeRequest(text, capturedAt = 0)).items.map { it.kind to it.text }

    @Test
    fun `sorts sentences by kind`() = runTest {
        assertEquals(
            listOf(
                TASK to "Buy milk",
                IDEA to "What if the app could sing",
                JOURNAL to "I feel great",
                NOTE to "The wifi code is 1234",
            ),
            sort("I need to buy milk. What if the app could sing? I feel great! The wifi code is 1234"),
        )
    }

    @Test
    fun `splits speech that has no punctuation`() = runTest {
        assertEquals(
            listOf(TASK to "Call Sara", TASK to "Pay the rent", TASK to "Water the plants"),
            sort("I have to call Sara and I need to pay the rent also don’t forget to water the plants"),
        )
    }

    @Test
    fun `sorts Arabic`() = runTest {
        assertEquals(
            listOf(TASK to "أشتري الحليب", IDEA to "عندي فكرة لتطبيق جديد", JOURNAL to "أشعر بالتعب"),
            sort("لازم أشتري الحليب. عندي فكرة لتطبيق جديد. أشعر بالتعب"),
        )
    }

    @Test
    fun `splits Arabic joined with and`() = runTest {
        assertEquals(
            listOf(TASK to "أشتري الحليب", TASK to "أتصل بأمي", IDEA to "عندي فكرة"),
            sort("لازم أشتري الحليب ولازم أتصل بأمي وعندي فكرة"),
        )
    }

    @Test
    fun `sorts a dump that mixes both languages`() = runTest {
        assertEquals(
            listOf(TASK to "Finish the report", TASK to "أتصل بأمي"),
            sort("I need to finish the report ولازم أتصل بأمي"),
        )
    }

    @Test
    fun `does not cut a sentence in half`() = runTest {
        assertEquals(listOf(NOTE to "The list of things I need to do is long"), sort("The list of things I need to do is long"))
        assertEquals(listOf(TASK to "Do the laundry"), sort("I need to do the laundry"))
    }

    @Test
    fun `keeps numbers and web addresses whole`() = runTest {
        assertEquals(listOf(NOTE to "It costs 3.50 on example.com"), sort("It costs 3.50 on example.com."))
    }

    @Test
    fun `does not match cues inside other words`() = runTest {
        assertEquals(listOf(NOTE to "The ideal length is ten"), sort("the ideal length is ten"))
    }

    @Test
    fun `keeps a bare cue rather than an empty task`() = runTest {
        assertEquals(listOf(TASK to "I need to"), sort("I need to"))
    }

    @Test
    fun `makes a short title`() = runTest {
        val dump = organizer.organize(OrganizeRequest("one two three four five six seven", capturedAt = 0))
        assertEquals("One two three four five six…", dump.title)
    }
}
