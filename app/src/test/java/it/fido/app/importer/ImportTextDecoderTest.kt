package it.fido.app.importer

import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class ImportTextDecoderTest {

    private fun bytes(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun utf8WithBomLosesTheBom() {
        val content = "Carta è pronta".toByteArray(StandardCharsets.UTF_8)
        val input = bytes(0xEF, 0xBB, 0xBF) + content

        assertEquals("Carta è pronta", decodeImportText(input))
    }

    @Test
    fun utf16LittleEndianWithBom() {
        val content = "ciao è".toByteArray(StandardCharsets.UTF_16LE)
        val input = bytes(0xFF, 0xFE) + content

        assertEquals("ciao è", decodeImportText(input))
    }

    @Test
    fun utf16BigEndianWithBom() {
        val content = "ciao è".toByteArray(StandardCharsets.UTF_16BE)
        val input = bytes(0xFE, 0xFF) + content

        assertEquals("ciao è", decodeImportText(input))
    }

    @Test
    fun utf8WithoutBomIsKept() {
        val input = "Bennet è».".toByteArray(StandardCharsets.UTF_8)

        assertEquals("Bennet è».", decodeImportText(input))
    }

    @Test
    fun invalidUtf8WithoutBomFallsBackToWindows1252() {
        // 0xE8 è «è» in Windows-1252, ma da solo non è UTF-8 valido.
        val input = "caff".toByteArray(StandardCharsets.US_ASCII) + bytes(0xE8)

        assertEquals("caffè", decodeImportText(input))
    }

    @Test
    fun emptyFileGivesEmptyText() {
        assertEquals("", decodeImportText(ByteArray(0)))
    }

    @Test
    fun readAtMostKeepsFileWithinLimit() {
        val result = readAtMost(ByteArrayInputStream(ByteArray(10) { it.toByte() }), maxBytes = 10)

        assertNotNull(result)
        assertArrayEquals(ByteArray(10) { it.toByte() }, result!!)
    }

    @Test
    fun readAtMostRejectsOneByteOverLimit() {
        assertNull(readAtMost(ByteArrayInputStream(ByteArray(11)), maxBytes = 10))
    }

    @Test
    fun readAtMostCountsTheBytesReadNotTheDeclaredSize() {
        // Un flusso lungo più del limite viene rifiutato anche se non dichiara la propria dimensione.
        val big = ByteArray(64 * 1024)
        assertNull(readAtMost(ByteArrayInputStream(big), maxBytes = 1024))
    }
}
