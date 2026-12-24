package com.myvoice.app.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptTest {
    private val transcript = Transcript()

    @Test
    fun `a guess is replaced by the final wording`() {
        transcript.hear("by milk")
        transcript.hear("buy milk")
        assertEquals("buy milk", transcript.text)

        transcript.settle("Buy milk.")
        transcript.hear("and")
        assertEquals("Buy milk.", transcript.settled)
        assertEquals("Buy milk. and", transcript.text)
    }

    @Test
    fun `a guess survives a recognizer that stops without a result`() {
        transcript.hear("call the dentist")
        transcript.startSession()
        transcript.hear("tomorrow")
        assertEquals("call the dentist tomorrow", transcript.text)
    }

    @Test
    fun `words are kept when the recognizer starts its guess over`() {
        transcript.hear("I parked in row fourteen")
        transcript.hear("remind")
        transcript.hear("remind me")
        assertEquals("I parked in row fourteen remind me", transcript.text)

        transcript.settle("remind me later")
        assertEquals("I parked in row fourteen remind me later", transcript.text)
    }

    @Test
    fun `a final wording for the whole session does not repeat kept words`() {
        transcript.settle("Earlier words.")
        transcript.startSession()
        transcript.hear("I parked in row fourteen")
        transcript.hear("remind me")
        transcript.settle("I parked in row 14. Remind me.")
        assertEquals("Earlier words. I parked in row 14. Remind me.", transcript.text)
    }

    @Test
    fun `a last segment sent again as the result counts once, but the owner may repeat themselves`() {
        transcript.hear("yes")
        transcript.settle("yes")
        transcript.settle("yes")
        assertEquals("yes", transcript.text)

        transcript.hear("yes")
        transcript.settle("yes")
        assertEquals("yes yes", transcript.text)
    }

    @Test
    fun `Arabic words join in order`() {
        transcript.settle("لازم أتصل بطبيب الأسنان")
        transcript.hear("بكرة")
        assertEquals("لازم أتصل بطبيب الأسنان بكرة", transcript.text)
    }
}
