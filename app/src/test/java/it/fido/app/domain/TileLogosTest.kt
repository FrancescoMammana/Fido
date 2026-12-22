package it.fido.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TileLogosTest {

    @Test
    fun knownChainWithAutomaticColorShowsItsLogo() {
        assertEquals("esselunga", TileLogos.keyOf("Esselunga", null))
        assertEquals("esselunga", TileLogos.keyOf("Carta Fidaty Esselunga", null))
    }

    @Test
    fun newChainsShowTheirLogoWithAutomaticColor() {
        assertEquals("mediaworld", TileLogos.keyOf("MediaWorld", null))
        assertEquals("ip", TileLogos.keyOf("IP Plus", null))
    }

    @Test
    fun iperLaGrandeIIsIperNotIp() {
        // «Iper La grande i» è Iper, non IP: il nome più lungo vince.
        assertEquals("iper", TileLogos.keyOf("Iper La grande i", null))
    }

    @Test
    fun savedColorHidesTheLogo() {
        assertNull(TileLogos.keyOf("Esselunga", 0xFF123456.toInt()))
    }

    @Test
    fun chainsWithFreeLicenseLogosShowTheirLogoWithAutomaticColor() {
        assertEquals("conad", TileLogos.keyOf("Conad Carta Insieme", null))
        assertEquals("pam", TileLogos.keyOf("Pam Panorama", null))
        assertNull(TileLogos.keyOf("Conad Carta Insieme", 0xFF123456.toInt()))
        assertNull(TileLogos.keyOf("Pam Panorama", 0xFF123456.toInt()))
    }

    @Test
    fun chainsWithTheirLogoShowIt() {
        assertEquals("tigros", TileLogos.keyOf("Tigros", null))
        assertEquals("trony", TileLogos.keyOf("Trony", null))
        assertNull(TileLogos.keyOf("Tigros", 0xFF123456.toInt()))
        assertNull(TileLogos.keyOf("Trony", 0xFF123456.toInt()))
    }

    @Test
    fun chainWithoutLogoShowsNoLogo() {
        assertNull(TileLogos.keyOf("Palestra Sole", null))
    }

    @Test
    fun logosOfTheLatestChainsShowWithAutomaticColor() {
        assertEquals("trenitalia", TileLogos.keyOf("Trenitalia", null))
        assertEquals("tigota", TileLogos.keyOf("Tigotà", null))
        assertNull(TileLogos.keyOf("Trenitalia", 0xFF123456.toInt()))
    }

    @Test
    fun unknownNameShowsNoLogo() {
        assertNull(TileLogos.keyOf("Palestra Sole", null))
    }

    @Test
    fun cardOverloadUsesNameAndColor() {
        val card = Card(id = 1, name = "Esselunga", code = "4006381333931", format = CodeFormat.EAN_13)
        assertEquals("esselunga", TileLogos.keyOf(card))
        assertNull(TileLogos.keyOf(card.copy(color = 0xFF123456.toInt())))
    }

    @Test
    fun chosenLogoShowsWithAnyNameAndColor() {
        assertEquals("coop", TileLogos.keyOf("Palestra Sole", null, LogoChoice.Chain("coop")))
        assertEquals("coop", TileLogos.keyOf("Spesa mamma", 0xFF123456.toInt(), LogoChoice.Chain("coop")))
        assertEquals("coop", TileLogos.keyOf("Esselunga", null, LogoChoice.Chain("coop")))
    }

    @Test
    fun noLogoHidesTheLogoOfARecognisedChain() {
        assertNull(TileLogos.keyOf("Esselunga", null, LogoChoice.None))
        assertNull(TileLogos.keyOf("Esselunga", 0xFF123456.toInt(), LogoChoice.None))
    }

    @Test
    fun automaticChoiceKeepsTheOldRules() {
        assertEquals("esselunga", TileLogos.keyOf("Esselunga", null, LogoChoice.Automatic))
        assertNull(TileLogos.keyOf("Esselunga", 0xFF123456.toInt(), LogoChoice.Automatic))
    }

    @Test
    fun cardOverloadUsesTheChosenLogo() {
        val card = Card(id = 1, name = "Carta mia", code = "4006381333931", format = CodeFormat.EAN_13, logo = LogoChoice.Chain("esselunga"))
        assertEquals("esselunga", TileLogos.keyOf(card))
        assertNull(TileLogos.keyOf(card.copy(logo = LogoChoice.None)))
    }

    @Test
    fun automaticLogoHiddenByAColorIsDetected() {
        // «CHE 48» con colore salvato da una foto: il logo automatico c'è ma non si vede.
        assertTrue(TileLogos.hiddenByColor("CHE 48", 0xFF123456.toInt()))
        assertFalse(TileLogos.hiddenByColor("CHE 48", null))
        assertFalse(TileLogos.hiddenByColor("Palestra Sole", 0xFF123456.toInt()))
        assertFalse(TileLogos.hiddenByColor("CHE 48", 0xFF123456.toInt(), LogoChoice.Chain("che_48")))
        assertFalse(TileLogos.hiddenByColor("CHE 48", 0xFF123456.toInt(), LogoChoice.None))
    }

    @Test
    fun automaticBrandNameOnlyForChainsWithALogo() {
        assertEquals("CHE 48", TileLogos.automaticBrandName("CHE 48"))
        assertEquals("Esselunga", TileLogos.automaticBrandName("Carta Esselunga"))
        assertNull(TileLogos.automaticBrandName("Palestra Sole"))
    }
}
