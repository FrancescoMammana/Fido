package it.fido.app.ui.add

import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddCardPresentationTest {

    private fun state(
        name: String = "Esselunga",
        code: String = "4006381333932",
        format: CodeFormat? = CodeFormat.EAN_13,
        nameBlurred: Boolean = false,
        codeBlurred: Boolean = false,
        submitAttempted: Boolean = false,
        duplicateName: String? = null,
    ) = AddCardUiState(
        input = AddCardInput(name = name, code = code, format = format),
        formatChoices = AddCardForm.formatChoices(format),
        nameBlurred = nameBlurred,
        codeBlurred = codeBlurred,
        submitAttempted = submitAttempted,
        duplicateName = duplicateName,
    )

    @Test
    fun untouchedFieldsShowNoError() {
        val presentation = state(name = "", code = "123").presentation()

        assertNull(presentation.nameError)
        assertNull(presentation.codeError)
    }

    @Test
    fun codeErrorAppearsWhenTheFieldIsLeft() {
        val presentation = state(name = "", code = "123", codeBlurred = true).presentation()

        assertEquals("Un codice EAN-13 ha 13 cifre, qui sono 3", presentation.codeError)
        assertNull(presentation.nameError)
    }

    @Test
    fun nameErrorAppearsAfterAFailedSaveAttempt() {
        val presentation = state(name = " ", code = "4006381333931", submitAttempted = true).presentation()

        assertEquals("Inserisci il nome della carta", presentation.nameError)
        assertNull(presentation.codeError)
    }

    @Test
    fun duplicateTakesPlaceOfTheCodeError() {
        val presentation = state(code = "4006381333931", duplicateName = "Coop").presentation()

        assertEquals("Questo codice è già salvato come «Coop»", presentation.codeError)
    }

    @Test
    fun checksumWarningIsShownWithoutAnError() {
        val presentation = state(format = null, code = "4006381333932", name = "Esselunga").presentation()

        assertNull(presentation.codeError)
        assertEquals("Sembra un EAN-13 con una cifra sbagliata: controlla il numero", presentation.codeWarning)
    }
}
