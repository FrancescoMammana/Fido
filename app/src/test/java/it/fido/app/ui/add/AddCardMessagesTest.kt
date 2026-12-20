package it.fido.app.ui.add

import it.fido.app.domain.CodeError
import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddCardMessagesTest {

    @Test
    fun ean13WrongLengthSaysHowManyDigitsThereAre() {
        assertEquals(
            "Un codice EAN-13 ha 13 cifre, qui sono 12",
            AddCardMessages.codeError(CodeError.WRONG_LENGTH, CodeFormat.EAN_13, "400638133393"),
        )
    }

    @Test
    fun wrongChecksumAsksToCheckTheNumber() {
        assertEquals(
            "L'ultima cifra non torna: controlla il numero",
            AddCardMessages.codeError(CodeError.WRONG_CHECKSUM, CodeFormat.EAN_13, "4006381333932"),
        )
    }

    @Test
    fun digitOnlyFormatsRejectLettersInItalian() {
        assertEquals(
            "Per EAN-13 sono ammesse solo cifre",
            AddCardMessages.codeError(CodeError.INVALID_CHARACTERS, CodeFormat.EAN_13, "40A6381333931"),
        )
    }

    @Test
    fun code39ListsItsAllowedCharacters() {
        val text = AddCardMessages.codeError(CodeError.INVALID_CHARACTERS, CodeFormat.CODE_39, "ab")
        assertTrue(text.startsWith("Il Code 39 accetta solo lettere maiuscole"))
    }

    @Test
    fun tooLongTextDiffersForQrAndLinearCodes() {
        assertEquals(
            "Il codice è troppo lungo: massimo 48 caratteri",
            AddCardMessages.codeError(CodeError.TOO_LONG, CodeFormat.CODE_128, "X".repeat(60)),
        )
        assertTrue(AddCardMessages.codeError(CodeError.TOO_LONG, CodeFormat.QR, "X".repeat(1500)).contains("QR code"))
    }

    @Test
    fun duplicateNamesTheExistingCard() {
        assertEquals("Questo codice è già salvato come «Esselunga»", AddCardMessages.duplicate("Esselunga"))
    }

    @Test
    fun formatLabelsAreReadable() {
        assertEquals("Codice a barre (automatico)", AddCardMessages.formatLabel(null))
        assertEquals("EAN-13", AddCardMessages.formatLabel(CodeFormat.EAN_13))
        assertEquals("Code 128", AddCardMessages.formatLabel(CodeFormat.CODE_128))
        assertEquals("QR code", AddCardMessages.formatLabel(CodeFormat.QR))
        assertEquals("Code 39", AddCardMessages.formatLabel(CodeFormat.CODE_39))
    }
}
