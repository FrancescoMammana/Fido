package it.fido.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CodeRulesTest {

    // --- normalize ---

    @Test
    fun normalize_linearRemovesSpacesAndHyphensWhenOnlyDigitsRemain() {
        assertEquals("4006381333931", CodeRules.normalize(" 4006 381-333931 ", CodeFormat.EAN_13))
        assertEquals("4006381333931", CodeRules.normalize("4006-381333-931", null))
    }

    @Test
    fun normalize_linearKeepsTextWhenNotOnlyDigits() {
        assertEquals("AB-12", CodeRules.normalize("  AB-12  ", CodeFormat.CODE_128))
        assertEquals("AB-12", CodeRules.normalize("AB-12", null))
    }

    @Test
    fun normalize_layoutFormatsStripSeparators() {
        assertEquals("96385074", CodeRules.normalize("9638 5074", CodeFormat.EAN_8))
        assertEquals("036000291452", CodeRules.normalize("0360-0029 1452", CodeFormat.UPC_A))
        assertEquals("123456", CodeRules.normalize("12-34 56", CodeFormat.ITF))
    }

    @Test
    fun normalize_dataFormatsKeepSeparatorsInsideCode() {
        // Code 128, Code 39 e Codabar: spazi e trattini sono dati nelle barre, quindi restano.
        assertEquals("1234-5678", CodeRules.normalize("1234-5678", CodeFormat.CODE_128))
        assertEquals("12 34", CodeRules.normalize("12 34", CodeFormat.CODE_128))
        assertEquals("ABC-123", CodeRules.normalize("ABC-123", CodeFormat.CODE_39))
        assertEquals("1 2-3", CodeRules.normalize("1 2-3", CodeFormat.CODE_39))
        assertEquals("1234-5678", CodeRules.normalize("1234-5678", CodeFormat.CODABAR))
        assertEquals("A12 34B", CodeRules.normalize("A12 34B", CodeFormat.CODABAR))
    }

    @Test
    fun normalize_dataFormatsOnlyTrim() {
        assertEquals("1234-5678", CodeRules.normalize("  1234-5678  ", CodeFormat.CODE_128))
        assertEquals("1234-5678", CodeRules.normalize("\t1234-5678 ", CodeFormat.CODE_39))
        assertEquals("1234-5678", CodeRules.normalize("  1234-5678 ", CodeFormat.QR))
    }

    @Test
    fun normalize_automaticKeepsDigitsRuleOnlyForDigitOnlyInput() {
        assertEquals("12345678", CodeRules.normalize("1234-5678", null))
        assertEquals("1234-5678A", CodeRules.normalize("1234-5678A", null))
    }

    @Test
    fun normalize_emptyOrBlankBecomesEmpty() {
        assertEquals("", CodeRules.normalize("   ", null))
        assertEquals("", CodeRules.normalize("", CodeFormat.EAN_13))
        // Senza cifre dopo aver tolto spazi e trattini resta il testo originale senza spazi di contorno.
        assertEquals("-", CodeRules.normalize(" - ", null))
    }

    @Test
    fun normalize_qrOnlyTrims() {
        assertEquals("a - 1 2", CodeRules.normalize("  a - 1 2 ", CodeFormat.QR))
        assertEquals("1-2", CodeRules.normalize("1-2", CodeFormat.QR))
    }

    // --- detectLinear ---

    @Test
    fun detectLinear_thirteenDigitsWithValidChecksumIsEan13() {
        assertEquals(CodeFormat.EAN_13, CodeRules.detectLinear("4006381333931"))
    }

    @Test
    fun detectLinear_thirteenDigitsWithWrongChecksumIsCode128() {
        assertEquals(CodeFormat.CODE_128, CodeRules.detectLinear("4006381333932"))
    }

    @Test
    fun detectLinear_otherInputsAreCode128() {
        assertEquals(CodeFormat.CODE_128, CodeRules.detectLinear("400638133393"))
        assertEquals(CodeFormat.CODE_128, CodeRules.detectLinear("40063813339310"))
        assertEquals(CodeFormat.CODE_128, CodeRules.detectLinear("ABC123"))
        assertEquals(CodeFormat.CODE_128, CodeRules.detectLinear(""))
    }

    @Test
    fun detectLinear_twelveDigitsWithValidChecksumIsUpcA() {
        assertEquals(CodeFormat.UPC_A, CodeRules.detectLinear("036000291452"))
    }

    @Test
    fun detectLinear_twelveDigitsWithWrongChecksumIsCode128() {
        assertEquals(CodeFormat.CODE_128, CodeRules.detectLinear("036000291453"))
    }

    @Test
    fun detectLinear_eightDigitsWithValidChecksumIsEan8() {
        assertEquals(CodeFormat.EAN_8, CodeRules.detectLinear("55123457"))
    }

    @Test
    fun detectLinear_eightDigitsWithWrongChecksumIsCode128() {
        assertEquals(CodeFormat.CODE_128, CodeRules.detectLinear("55123458"))
    }

    @Test
    fun validate_upcAAndEan8ChecksumRightAndWrong() {
        assertNull(CodeRules.validate("036000291452", CodeFormat.UPC_A))
        assertEquals(CodeError.WRONG_CHECKSUM, CodeRules.validate("036000291453", CodeFormat.UPC_A))
        assertNull(CodeRules.validate("55123457", CodeFormat.EAN_8))
        assertEquals(CodeError.WRONG_CHECKSUM, CodeRules.validate("55123458", CodeFormat.EAN_8))
    }

    // --- validate: EMPTY per tutti i formati ---

    @Test
    fun validate_emptyIsEmptyForEveryFormat() {
        CodeFormat.values().forEach { format ->
            assertEquals("formato $format", CodeError.EMPTY, CodeRules.validate("", format))
        }
    }

    // --- EAN-13 ---

    @Test
    fun ean13_validAndErrors() {
        assertNull(CodeRules.validate("4006381333931", CodeFormat.EAN_13))
        assertEquals(CodeError.WRONG_LENGTH, CodeRules.validate("400638133393", CodeFormat.EAN_13))
        assertEquals(CodeError.WRONG_LENGTH, CodeRules.validate("40063813339310", CodeFormat.EAN_13))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("40063813339A1", CodeFormat.EAN_13))
        assertEquals(CodeError.WRONG_CHECKSUM, CodeRules.validate("4006381333932", CodeFormat.EAN_13))
    }

    // --- EAN-8 ---

    @Test
    fun ean8_validAndErrors() {
        assertNull(CodeRules.validate("96385074", CodeFormat.EAN_8))
        assertEquals(CodeError.WRONG_LENGTH, CodeRules.validate("9638507", CodeFormat.EAN_8))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("9638507X", CodeFormat.EAN_8))
        assertEquals(CodeError.WRONG_CHECKSUM, CodeRules.validate("96385075", CodeFormat.EAN_8))
    }

    // --- UPC-A ---

    @Test
    fun upcA_validAndErrors() {
        assertNull(CodeRules.validate("036000291452", CodeFormat.UPC_A))
        assertEquals(CodeError.WRONG_LENGTH, CodeRules.validate("03600029145", CodeFormat.UPC_A))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("03600029145X", CodeFormat.UPC_A))
        assertEquals(CodeError.WRONG_CHECKSUM, CodeRules.validate("036000291453", CodeFormat.UPC_A))
    }

    @Test
    fun validate_spacesAreNotAcceptedForFixedDigitFormats() {
        // La validazione è rigorosa: gli spazi si tolgono prima con normalize.
        assertEquals(CodeError.WRONG_LENGTH, CodeRules.validate("4006 381333931", CodeFormat.EAN_13))
    }

    // --- Code 128 ---

    @Test
    fun code128_validAndErrors() {
        assertNull(CodeRules.validate("ABC-123 xyz~", CodeFormat.CODE_128))
        assertNull(CodeRules.validate("12345678", CodeFormat.CODE_128))
        assertNull(CodeRules.validate(" ", CodeFormat.CODE_128))
        assertNull(CodeRules.validate("a".repeat(48), CodeFormat.CODE_128))
        assertEquals(CodeError.TOO_LONG, CodeRules.validate("a".repeat(49), CodeFormat.CODE_128))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("abc\u0001", CodeFormat.CODE_128))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("caffè", CodeFormat.CODE_128))
    }

    // --- Code 39 ---

    @Test
    fun code39_validAndErrors() {
        assertNull(CodeRules.validate("ABC-123 \$/+%.", CodeFormat.CODE_39))
        assertNull(CodeRules.validate("A".repeat(48), CodeFormat.CODE_39))
        assertEquals(CodeError.TOO_LONG, CodeRules.validate("A".repeat(49), CodeFormat.CODE_39))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("abc", CodeFormat.CODE_39))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("A*B", CodeFormat.CODE_39))
    }

    // --- ITF ---

    @Test
    fun itf_validAndErrors() {
        assertNull(CodeRules.validate("1234", CodeFormat.ITF))
        assertNull(CodeRules.validate("0".repeat(48), CodeFormat.ITF))
        assertEquals(CodeError.WRONG_LENGTH, CodeRules.validate("123", CodeFormat.ITF))
        assertEquals(CodeError.TOO_LONG, CodeRules.validate("0".repeat(50), CodeFormat.ITF))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("12a4", CodeFormat.ITF))
    }

    // --- Codabar ---

    @Test
    fun codabar_validWithOrWithoutStartStop() {
        assertNull(CodeRules.validate("A123-45B", CodeFormat.CODABAR))
        assertNull(CodeRules.validate("1234", CodeFormat.CODABAR))
        assertNull(CodeRules.validate("123\$:/.+", CodeFormat.CODABAR))
        assertNull(CodeRules.validate("D12D", CodeFormat.CODABAR))
    }

    @Test
    fun codabar_errors() {
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("A1234", CodeFormat.CODABAR))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("1234B", CodeFormat.CODABAR))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("A12X4A", CodeFormat.CODABAR))
        assertEquals(CodeError.INVALID_CHARACTERS, CodeRules.validate("A", CodeFormat.CODABAR))
        assertEquals(CodeError.WRONG_LENGTH, CodeRules.validate("AB", CodeFormat.CODABAR))
        assertEquals(CodeError.TOO_LONG, CodeRules.validate("1".repeat(49), CodeFormat.CODABAR))
    }

    // --- QR ---

    @Test
    fun qr_validAndErrors() {
        assertNull(CodeRules.validate("https://example.com/?x=1", CodeFormat.QR))
        assertNull(CodeRules.validate("a".repeat(1000), CodeFormat.QR))
        assertEquals(CodeError.TOO_LONG, CodeRules.validate("a".repeat(1001), CodeFormat.QR))
    }

    @Test
    fun qr_limitsUtf8BytesToo() {
        // Ogni simbolo dell'euro occupa 3 byte: 766 simboli stanno nel limite, 767 no.
        assertNull(CodeRules.validate("€".repeat(766), CodeFormat.QR))
        assertEquals(CodeError.TOO_LONG, CodeRules.validate("€".repeat(767), CodeFormat.QR))
    }
}
