package com.myvoice.app.voice

/**
 * Puts the pieces a speech recognizer returns back together into one text.
 *
 * A recognizer first guesses ([hear]), then settles on a final wording ([settle]). It may also stop
 * without ever settling, so callers use [settleGuess] whenever a recognizer goes away.
 */
class Transcript {
    private val settledPieces = mutableListOf<String>()

    /** Index in [settledPieces] of the first piece from the running recognizer. */
    private var sessionStart = 0

    /** True when a piece of this session was kept from a guess, so a final wording may repeat it. */
    private var keptGuess = false

    var guess = ""
        private set

    val settled get() = settledPieces.joinToString(" ")

    val text get() = listOf(settled, guess).filter { it.isNotEmpty() }.joinToString(" ")

    fun hear(words: String) {
        val next = words.trim()
        if (next.isEmpty()) return
        // Some recognizers start the guess over after a pause and drop what they had.
        if (startsOver(guess, next)) {
            settledPieces += guess
            keptGuess = true
        }
        guess = next
    }

    fun settle(words: String) {
        val final = words.trim()
        if (final.isEmpty()) {
            settleGuess()
            return
        }
        if (keptGuess && sessionStart < settledPieces.size && sameBeginning(settledPieces[sessionStart], final)) {
            // The final wording covers the whole session, including the guesses kept above.
            while (settledPieces.size > sessionStart) settledPieces.removeAt(settledPieces.lastIndex)
        }
        // A recognizer may repeat its last segment as the closing result.
        val repeated = guess.isEmpty() && settledPieces.size > sessionStart && settledPieces.last() == final
        if (!repeated) settledPieces += final
        guess = ""
        keptGuess = false
    }

    fun settleGuess() {
        if (guess.isNotEmpty()) settledPieces += guess
        guess = ""
    }

    /** A new recognizer is about to run. Its results never replace earlier words. */
    fun startSession() {
        settleGuess()
        sessionStart = settledPieces.size
        keptGuess = false
    }

    private fun startsOver(old: String, new: String): Boolean {
        val oldWords = old.words()
        val newWords = new.words()
        return oldWords.size >= MIN_WORDS_TO_KEEP &&
            newWords.size <= oldWords.size / 2 &&
            !oldWords.take(newWords.size).sameAs(newWords)
    }

    private fun sameBeginning(a: String, b: String) = a.words().take(2).sameAs(b.words().take(2))

    private fun String.words() = split(' ').filter { it.isNotEmpty() }

    private fun List<String>.sameAs(other: List<String>) =
        size == other.size && zip(other).all { (a, b) -> a.equals(b, ignoreCase = true) }

    private companion object {
        const val MIN_WORDS_TO_KEEP = 4
    }
}
