package it.fido.app.barcode

import com.google.zxing.BarcodeFormat
import com.google.zxing.NotFoundException
import com.google.zxing.common.BitMatrix
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeEncoderTest {

    private data class Sample(val code: String, val format: CodeFormat)

    private val samples = listOf(
        Sample("5901234123457", CodeFormat.EAN_13),
        Sample("96385074", CodeFormat.EAN_8),
        Sample("036000291452", CodeFormat.UPC_A),
        Sample("Esselunga-123 ABC~", CodeFormat.CODE_128),
        Sample("12345678", CodeFormat.CODE_128),
        Sample("a".repeat(48), CodeFormat.CODE_128),
        Sample("ABC-123 \$/+%.", CodeFormat.CODE_39),
        Sample("1234567890", CodeFormat.ITF),
        Sample("001234", CodeFormat.ITF),
        Sample("A123456-7B", CodeFormat.CODABAR),
        Sample("1234567890", CodeFormat.CODABAR),
        Sample("A\$12:/.+A", CodeFormat.CODABAR),
        Sample("https://example.com/card?id=42", CodeFormat.QR),
        Sample("Caffè 123 ✓ €", CodeFormat.QR),
        Sample("a".repeat(1000), CodeFormat.QR),
        Sample("€".repeat(766), CodeFormat.QR),
    )

    private fun expectedZxing(format: CodeFormat): BarcodeFormat = when (format) {
        CodeFormat.EAN_13 -> BarcodeFormat.EAN_13
        CodeFormat.EAN_8 -> BarcodeFormat.EAN_8
        CodeFormat.UPC_A -> BarcodeFormat.UPC_A
        CodeFormat.CODE_128 -> BarcodeFormat.CODE_128
        CodeFormat.CODE_39 -> BarcodeFormat.CODE_39
        CodeFormat.ITF -> BarcodeFormat.ITF
        CodeFormat.CODABAR -> BarcodeFormat.CODABAR
        CodeFormat.QR -> BarcodeFormat.QR_CODE
    }

    @Test
    fun everySampleIsReadBackWithSameTextAndFormat() {
        samples.forEach { (code, format) ->
            assertEquals("validazione di $code", null, CodeRules.validate(code, format))
            val matrix = CodeEncoder.encode(code, format)
            val result = try {
                ZxingTestReader.read(
                    matrix,
                    expectedZxing(format),
                    itfLength = if (format == CodeFormat.ITF) code.length else null,
                )
            } catch (e: NotFoundException) {
                throw AssertionError("ZXing non riesce a leggere $format '$code'", e)
            }
            // Il reader Codabar toglie i caratteri di inizio e fine A–D.
            val expectedText = if (format == CodeFormat.CODABAR) CodeRules.codabarBody(code) else code
            assertEquals("testo per $format", expectedText, result.text)
            assertEquals("formato per $format", expectedZxing(format), result.barcodeFormat)
        }
    }

    @Test
    fun linearMatricesHaveAtLeastElevenWhiteModulesOnBothSides() {
        samples.filterNot { it.format.isQr }.forEach { (code, format) ->
            val matrix = CodeEncoder.encode(code, format)
            val left = leadingWhiteColumns(matrix)
            val right = trailingWhiteColumns(matrix)
            assertTrue("quiet zone sinistra $left moduli per $format '$code'", left >= 11)
            assertTrue("quiet zone destra $right moduli per $format '$code'", right >= 11)
        }
    }

    /** Colonne bianche consecutive dall'inizio: per un lineare, moduli bianchi a sinistra. */
    private fun leadingWhiteColumns(matrix: BitMatrix): Int {
        var count = 0
        while (count < matrix.width && (0 until matrix.height).none { matrix.get(count, it) }) count++
        return count
    }

    /** Colonne bianche consecutive dalla fine: moduli bianchi a destra. */
    private fun trailingWhiteColumns(matrix: BitMatrix): Int {
        var count = 0
        while (count < matrix.width &&
            (0 until matrix.height).none { matrix.get(matrix.width - 1 - count, it) }
        ) count++
        return count
    }

    @Test
    fun qrMatrixHasQuietZoneOnAllSides() {
        val matrix = CodeEncoder.encode("https://example.com", CodeFormat.QR)
        assertEquals(matrix.width, matrix.height)
        for (i in 0 until matrix.width) {
            assertFalse(matrix.get(i, 0))
            assertFalse(matrix.get(i, matrix.height - 1))
            assertFalse(matrix.get(0, i))
            assertFalse(matrix.get(matrix.width - 1, i))
        }
    }

    @Test
    fun everyCodeAcceptedByValidateCanBeEncoded() {
        val candidates = listOf(
            "", " ", "-", "0", "00", "A", "AB", "AA", "ABCD", "A1A", "A-A", "A\$A", "1234567890123",
            "12345678", "4006381333931", "400638133393", "\u0000", "\u007f", "~", "é", "€",
            "a".repeat(48), "a".repeat(49), "1".repeat(48), "1".repeat(50), "A".repeat(48), "A".repeat(49),
            "€".repeat(766), "€".repeat(767), "a".repeat(1000), "a".repeat(1001),
        )
        var accepted = 0
        CodeFormat.values().forEach { format ->
            candidates.forEach { candidate ->
                if (CodeRules.validate(candidate, format) == null) {
                    accepted++
                    try {
                        CodeEncoder.encode(candidate, format)
                    } catch (e: Exception) {
                        throw AssertionError("validate accetta $format '$candidate' ma encode lancia ${e.javaClass.simpleName}", e)
                    }
                }
            }
        }
        assertTrue("nessun candidato accettato: il test non serve a nulla", accepted > 0)
    }

    @Test
    fun invalidCodeIsRejectedBeforeEncoding() {
        assertThrows(IllegalArgumentException::class.java) {
            CodeEncoder.encode("4006381333932", CodeFormat.EAN_13)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CodeEncoder.encode("", CodeFormat.QR)
        }
    }
}
