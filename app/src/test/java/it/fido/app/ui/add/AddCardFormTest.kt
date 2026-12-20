package it.fido.app.ui.add

import it.fido.app.domain.CodeError
import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddCardFormTest {

    @Test
    fun validEanWithSpacesIsNormalizedAndDetected() {
        val check = AddCardForm.check(AddCardInput(name = "Esselunga", code = "4006 381-333931"))

        assertEquals("4006381333931", check.normalizedCode)
        assertEquals(CodeFormat.EAN_13, check.resolvedFormat)
        assertTrue(check.isValid)
        assertFalse(check.checksumWarning)
    }

    @Test
    fun automaticThirteenDigitsWithWrongChecksumBecomesCode128WithWarning() {
        val check = AddCardForm.check(AddCardInput(name = "Esselunga", code = "4006381333932"))

        assertEquals(CodeFormat.CODE_128, check.resolvedFormat)
        assertNull(check.codeError)
        assertTrue(check.checksumWarning)
        assertTrue(check.isValid)
    }

    @Test
    fun explicitEanWithWrongChecksumIsAnErrorWithoutWarning() {
        val check = AddCardForm.check(AddCardInput(name = "Esselunga", code = "4006381333932", format = CodeFormat.EAN_13))

        assertEquals(CodeError.WRONG_CHECKSUM, check.codeError)
        assertFalse(check.checksumWarning)
        assertEquals(AddCardField.CODE, check.firstInvalid)
    }

    @Test
    fun blankNameIsTheFirstInvalidField() {
        val check = AddCardForm.check(AddCardInput(name = "   ", code = "", format = CodeFormat.EAN_13))

        assertTrue(check.nameError)
        assertEquals(CodeError.EMPTY, check.codeError)
        assertEquals(AddCardField.NAME, check.firstInvalid)
    }

    @Test
    fun qrKeepsInnerSpacesAndOnlyTrimsEdges() {
        val check = AddCardForm.check(AddCardInput(name = "Negozio", code = "  A B-1  ", format = CodeFormat.QR))

        assertEquals("A B-1", check.normalizedCode)
        assertTrue(check.isValid)
    }

    @Test
    fun pastedLineBreaksAreRemovedFromTheCode() {
        assertEquals("4006381333931", AddCardForm.cleanCodeInput("4006\n381333931\r"))
    }

    @Test
    fun defaultChoicesAreTheFourStandardFormats() {
        assertEquals(listOf(null, CodeFormat.EAN_13, CodeFormat.CODE_128, CodeFormat.QR), AddCardForm.formatChoices(null))
        assertEquals(listOf(null, CodeFormat.EAN_13, CodeFormat.CODE_128, CodeFormat.QR), AddCardForm.formatChoices(CodeFormat.QR))
    }

    @Test
    fun initialFormatOutsideStandardChoicesIsAddedAtTheEnd() {
        assertEquals(
            listOf(null, CodeFormat.EAN_13, CodeFormat.CODE_128, CodeFormat.QR, CodeFormat.CODE_39),
            AddCardForm.formatChoices(CodeFormat.CODE_39),
        )
    }
}
