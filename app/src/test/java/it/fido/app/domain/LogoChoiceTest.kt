package it.fido.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogoChoiceTest {

    @Test
    fun automaticIsStoredAsNullAndNoLogoAsDash() {
        assertNull(LogoChoice.Automatic.toStored())
        assertEquals("-", LogoChoice.None.toStored())
        assertEquals("esselunga", LogoChoice.Chain("esselunga").toStored())
    }

    @Test
    fun storedTextGivesBackTheSameChoice() {
        assertEquals(LogoChoice.Automatic, LogoChoice.fromStored(null))
        assertEquals(LogoChoice.None, LogoChoice.fromStored("-"))
        assertEquals(LogoChoice.Chain("coop"), LogoChoice.fromStored("coop"))
        listOf(LogoChoice.Automatic, LogoChoice.None, LogoChoice.Chain("lidl")).forEach { choice ->
            assertEquals(choice, LogoChoice.fromStored(choice.toStored()))
        }
    }

    @Test
    fun unknownKeyMeansAutomatic() {
        assertEquals(LogoChoice.Automatic, LogoChoice.fromStored("chiave_inventata"))
        assertEquals(LogoChoice.Automatic, LogoChoice.fromStored(""))
    }
}
