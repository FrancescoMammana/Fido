package it.fido.app.ui.add

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddCardFormColorTest {

    private val photo = 0xFF2E6A55.toInt()
    private val other = 0xFFD7322C.toInt()

    @Test
    fun photoColorWithKnownChainBecomesAutomaticUntilTheUserChooses() {
        assertNull(AddCardForm.colorToSave("Esselunga", photo, photo, chosen = false))
        assertNull(AddCardForm.colorToSave("Carta Fidaty Esselunga", photo, photo, chosen = false))
    }

    @Test
    fun photoColorWithUnknownNameIsKept() {
        assertEquals(photo, AddCardForm.colorToSave("Palestra Sole", photo, photo, chosen = false))
    }

    @Test
    fun colorChosenByTheUserIsAlwaysKept() {
        assertEquals(photo, AddCardForm.colorToSave("Esselunga", photo, photo, chosen = true))
        assertEquals(other, AddCardForm.colorToSave("Esselunga", other, photo, chosen = true))
    }

    @Test
    fun automaticColorStaysAutomatic() {
        assertNull(AddCardForm.colorToSave("Esselunga", null, null, chosen = false))
        assertNull(AddCardForm.colorToSave("Palestra Sole", null, photo, chosen = true))
    }
}
