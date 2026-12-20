package it.fido.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetTextTest {

    @Test
    fun shortNameIsKeptAsItIs() {
        assertEquals("Esselunga", shortenForWidget("Esselunga"))
    }

    @Test
    fun surroundingSpacesAreRemoved() {
        assertEquals("Decathlon", shortenForWidget("  Decathlon  "))
    }

    @Test
    fun nameOfExactlyTheLimitIsNotCut() {
        val name = "a".repeat(WIDGET_NAME_MAX_CHARS)
        assertEquals(name, shortenForWidget(name))
    }

    @Test
    fun longNameEndsWithEllipsisAndFitsTheLimit() {
        val name = "Supermercati Nazionali Gruppo Commerciale"
        val short = shortenForWidget(name)
        assertTrue(short.endsWith("…"))
        assertEquals(WIDGET_NAME_MAX_CHARS, short.codePointCount(0, short.length))
        assertTrue(name.startsWith(short.dropLast(1)))
    }

    @Test
    fun cutDoesNotLeaveTrailingSpaceBeforeEllipsis() {
        val short = shortenForWidget("abcdefghijklmnopqrs tuvwxyz", maxChars = 10)
        assertEquals("abcdefghi…", short)
    }

    @Test
    fun emojiCountsAsOneCharacterAndIsNotSplit() {
        // Un punto di codice fuori dal BMP occupa due char in Kotlin: non deve essere spezzato.
        val name = "😀".repeat(30)
        val short = shortenForWidget(name, maxChars = 5)
        assertEquals("😀😀😀😀…", short)
    }

    @Test
    fun limitBelowTwoIsRejected() {
        var failed = false
        try {
            shortenForWidget("abc", maxChars = 1)
        } catch (e: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }
}
